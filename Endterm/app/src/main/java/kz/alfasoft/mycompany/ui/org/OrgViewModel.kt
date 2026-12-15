package kz.alfasoft.mycompany.ui.org

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.DepartmentGroup
import kz.alfasoft.mycompany.domain.StaffDirectory
import kz.alfasoft.mycompany.domain.TreeRow
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.Department
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.toLoadable

enum class OrgMode { LIST, TREE }

data class OrgContent(
    val departments: List<Department>,
    val groups: List<DepartmentGroup>,
    val tree: List<TreeRow>,
    val total: Int,
    val found: Int,
)

data class OrgState(
    val query: String = "",
    val departmentId: Int? = null,
    val mode: OrgMode = OrgMode.LIST,
    val myEmployeeId: Int? = null,
    val isGuest: Boolean = true,
    val content: Loadable<OrgContent> = Loadable(),
)

/**
 * Оргструктура из кэша Room. Поиск и фильтр по отделу работают локально — без запроса на каждую
 * букву и без сети. С сервера справочник обновляется при открытии (если кэш устарел) и жестом вниз.
 */
class OrgViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    private val refresher = Refresher(viewModelScope)
    private val query = saved.getStateFlow(KEY_QUERY, "")
    private val departmentId = saved.getStateFlow<Int?>(KEY_DEPARTMENT, null)
    private val mode = saved.getStateFlow(KEY_MODE, OrgMode.LIST)
    private val expanded = MutableStateFlow<Set<Int>?>(null)

    private val filters = combine(query, departmentId, mode, expanded) { q, d, m, e -> Filters(q, d, m, e) }

    val state: StateFlow<OrgState> = combine(
        container.orgRepository.departments,
        container.orgRepository.employees,
        filters,
        container.authRepository.authState,
        refresher.status,
    ) { departments, employees, f, auth, status ->
        val me = (auth as? AuthState.Authenticated)?.user?.employeeId
        val filtered = employees.filter {
            (f.departmentId == null || it.departmentId == f.departmentId) && StaffDirectory.matches(it, f.query)
        }
        // Дерево открывается на пути к текущему пользователю (или на первом уровне).
        val open = f.expanded ?: (me?.let { StaffDirectory.ancestors(it, employees).toSet() } ?: emptySet())
        val content = OrgContent(
            departments = departments.filter { it.employeesCount > 0 },
            groups = StaffDirectory.groupByDepartment(departments, filtered),
            tree = if (f.query.isBlank()) StaffDirectory.flatten(employees, open) else emptyList(),
            total = employees.size,
            found = filtered.size,
        )
        OrgState(
            query = f.query,
            departmentId = f.departmentId,
            mode = f.mode,
            myEmployeeId = me,
            isGuest = auth !is AuthState.Authenticated,
            content = status.toLoadable(content, isEmpty = employees.isEmpty()),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), OrgState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.orgRepository.refresh(force) }

    fun onQuery(value: String) { saved[KEY_QUERY] = value }
    fun onDepartment(id: Int?) { saved[KEY_DEPARTMENT] = if (departmentId.value == id) null else id }
    fun onMode(value: OrgMode) { saved[KEY_MODE] = value }

    fun toggle(employeeId: Int) {
        val current = expanded.value ?: state.value.content.data?.tree?.filter { it.expanded }?.map { it.employee.id }?.toSet() ?: emptySet()
        expanded.update { if (employeeId in current) current - employeeId else current + employeeId }
    }

    private data class Filters(val query: String, val departmentId: Int?, val mode: OrgMode, val expanded: Set<Int>?)

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_DEPARTMENT = "department"
        const val KEY_MODE = "mode"
    }
}
