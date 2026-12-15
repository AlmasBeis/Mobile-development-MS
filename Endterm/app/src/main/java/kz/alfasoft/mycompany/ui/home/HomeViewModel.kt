package kz.alfasoft.mycompany.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.Dashboard
import kz.alfasoft.mycompany.domain.model.User
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.toLoadable
import java.time.LocalDate
import java.time.LocalTime

data class HomeState(
    val user: User? = null,
    val today: LocalDate = LocalDate.now(),
    val hour: Int = LocalTime.now().hour,
    val dashboard: Loadable<Dashboard> = Loadable(),
    val unread: Int = 0,
    val pendingSync: Int = 0,
)

class HomeViewModel(private val container: AppContainer) : ViewModel() {
    private val refresher = Refresher(viewModelScope)

    val state: StateFlow<HomeState> = combine(
        container.authRepository.authState,
        container.orgRepository.dashboard,
        refresher.status,
        container.notificationRepository.unreadCount,
        container.leaveRepository.pendingCount,
    ) { auth, dashboard, status, unread, pending ->
        val user = (auth as? AuthState.Authenticated)?.user
        // Сводка гостя не содержит личных блоков: пока она в кэше после входа, ждём свежую.
        val usable = dashboard?.takeIf { user == null || it.me != null || user.employee == null }
        HomeState(
            user = user,
            today = container.clock.today(),
            dashboard = status.toLoadable(usable, isEmpty = usable == null),
            unread = unread,
            pendingSync = pending,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch {
        container.orgRepository.refreshDashboard(force)
        if (container.authRepository.currentUser != null) container.authRepository.refreshProfile(force)
    }
}
