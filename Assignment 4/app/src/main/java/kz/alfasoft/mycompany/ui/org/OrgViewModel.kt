package kz.alfasoft.mycompany.ui.org

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.data.model.DepartmentGroup
import kz.alfasoft.mycompany.data.model.OrgDepartment
import kz.alfasoft.mycompany.data.model.StaffMember
import kz.alfasoft.mycompany.data.repo.OrgRepository
import kz.alfasoft.mycompany.domain.StaffDirectory
import kz.alfasoft.mycompany.ui.UiState

data class OrgData(
    val groups: List<DepartmentGroup>,
    val allEmployees: List<StaffMember>,
) {
    val foundCount: Int get() = groups.sumOf { it.employees.size }
}

data class OrgUiState(
    val departments: List<OrgDepartment> = emptyList(),
    val content: UiState<OrgData> = UiState.Loading,
    val isRefreshing: Boolean = false,
    val currentStaffId: Int? = null,
)

@OptIn(FlowPreview::class)
class OrgViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val repository: OrgRepository,
    currentUserEmail: Flow<String?> = flowOf(null),
) : ViewModel() {

    val query: StateFlow<String> = savedStateHandle.getStateFlow(KEY_QUERY, "")
    val departmentId: StateFlow<Int?> = savedStateHandle.getStateFlow<Int?>(KEY_DEPARTMENT, null)

    private val reloads = MutableStateFlow(0)
    private val loaded = MutableStateFlow(OrgUiState())

    val uiState: StateFlow<OrgUiState> = combine(loaded, currentUserEmail) { state, email ->
        val all = (state.content as? UiState.Success)?.data?.allEmployees.orEmpty()
        state.copy(currentStaffId = email?.let { e -> all.firstOrNull { it.email.equals(e, ignoreCase = true) }?.id })
    }.stateIn(viewModelScope, SharingStarted.Eagerly, OrgUiState())

    init {
        viewModelScope.launch {
            combine(
                query.map { it.trim() }.distinctUntilChanged().debounce(SEARCH_DEBOUNCE_MS),
                departmentId,
                reloads,
            ) { query, department, _ -> query to department }
                // Новый запрос отменяет незаконченный старый: на экран не попадёт устаревший ответ.
                .collectLatest { (query, department) -> load(query, department) }
        }
    }

    private suspend fun load(query: String, departmentId: Int?) {
        loaded.update {
            if (it.content is UiState.Success) it.copy(isRefreshing = true) else it.copy(content = UiState.Loading)
        }
        val filtered = query.isNotEmpty() || departmentId != null
        // Три независимых запроса идут параллельно; отфильтрованный список нужен только при поиске или фильтре.
        val (departments, all, found) = coroutineScope {
            val departments = async { repository.departments() }
            val all = async { repository.employees() }
            val found = if (filtered) async { repository.employees(query, departmentId) } else null
            Triple(departments.await(), all.await(), found?.await())
        }
        val error = listOfNotNull(departments, all, found).firstNotNullOfOrNull { it.exceptionOrNull() }
        loaded.update {
            if (error != null) {
                it.copy(content = UiState.Error(error.message ?: "Не удалось загрузить данные."), isRefreshing = false)
            } else {
                val deps = departments.getOrThrow()
                val allEmployees = all.getOrThrow()
                it.copy(
                    departments = deps.sortedBy { d -> d.name },
                    content = UiState.Success(
                        OrgData(
                            groups = StaffDirectory.groupByDepartment(deps, found?.getOrThrow() ?: allEmployees),
                            allEmployees = allEmployees,
                        ),
                    ),
                    isRefreshing = false,
                )
            }
        }
    }

    fun onQueryChange(value: String) {
        savedStateHandle[KEY_QUERY] = value
    }

    fun onDepartmentSelected(id: Int?) {
        savedStateHandle[KEY_DEPARTMENT] = id
    }

    fun refresh() {
        reloads.update { it + 1 }
    }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_DEPARTMENT = "department"
        const val SEARCH_DEBOUNCE_MS = 300L
    }
}
