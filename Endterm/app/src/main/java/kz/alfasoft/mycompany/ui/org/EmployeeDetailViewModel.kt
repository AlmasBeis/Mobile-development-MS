package kz.alfasoft.mycompany.ui.org

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.EmployeeProfile
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.navigation.EmployeeRoute
import kz.alfasoft.mycompany.ui.toLoadable
import java.time.LocalDate

data class EmployeeDetailState(
    val profile: Loadable<EmployeeProfile> = Loadable(),
    val isGuest: Boolean = true,
    val isMe: Boolean = false,
    val today: LocalDate = LocalDate.now(),
)

class EmployeeDetailViewModel(private val container: AppContainer, saved: SavedStateHandle) : ViewModel() {
    private val id = saved.toRoute<EmployeeRoute>().id
    private val refresher = Refresher(viewModelScope)

    val state: StateFlow<EmployeeDetailState> = combine(
        container.orgRepository.employeeProfile(id),
        container.authRepository.authState,
        refresher.status,
    ) { profile, auth, status ->
        val user = (auth as? AuthState.Authenticated)?.user
        EmployeeDetailState(
            profile = status.toLoadable(profile, isEmpty = profile == null),
            isGuest = user == null,
            isMe = user?.employeeId == id,
            today = container.clock.today(),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EmployeeDetailState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.orgRepository.refreshEmployee(id, force) }
}
