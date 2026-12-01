package kz.alfasoft.mycompany.ui.staff

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.core.AppClock
import kz.alfasoft.mycompany.data.model.StaffProfile
import kz.alfasoft.mycompany.data.repo.OrgRepository
import kz.alfasoft.mycompany.ui.UiState
import kz.alfasoft.mycompany.ui.components.formatTenure
import kz.alfasoft.mycompany.ui.navigation.Staff

data class StaffDetail(val profile: StaffProfile, val tenure: String)

/** Карточка сотрудника из API: id приходит из маршрута [Staff]. */
class StaffDetailViewModel(
    private val staffId: Int,
    private val repository: OrgRepository,
    private val clock: AppClock,
) : ViewModel() {

    constructor(savedStateHandle: SavedStateHandle, repository: OrgRepository, clock: AppClock) :
        this(savedStateHandle.toRoute<Staff>().id, repository, clock)

    private val _uiState = MutableStateFlow<UiState<StaffDetail>>(UiState.Loading)
    val uiState: StateFlow<UiState<StaffDetail>> = _uiState.asStateFlow()

    private var loading: Job? = null

    init {
        load()
    }

    fun load() {
        loading?.cancel()
        loading = viewModelScope.launch {
            _uiState.value = UiState.Loading
            _uiState.value = repository.profile(staffId).fold(
                onSuccess = { UiState.Success(StaffDetail(it, formatTenure(it.member.hireDate, clock.today()))) },
                onFailure = { UiState.Error(it.message ?: "Не удалось загрузить данные.") },
            )
        }
    }
}
