package kz.alfasoft.mycompany.ui.leave

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.LeaveBalance
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.User
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.toLoadable

data class LeaveContent(
    val balance: LeaveBalance?,
    val requests: List<LeaveRequest>,
)

data class LeaveState(
    val auth: AuthState = AuthState.Loading,
    val content: Loadable<LeaveContent> = Loadable(),
    val pendingSync: Int = 0,
    val teamPending: Int = 0,
) {
    val user: User? get() = (auth as? AuthState.Authenticated)?.user
}

/** Вкладка «Отпуск»: баланс, журнал и мои заявки из Room (доступны офлайн). */
class LeaveViewModel(private val container: AppContainer) : ViewModel() {
    private val refresher = Refresher(viewModelScope)

    val state: StateFlow<LeaveState> = combine(
        container.authRepository.authState,
        container.leaveRepository.myRequests,
        container.leaveRepository.balance,
        container.leaveRepository.teamRequests,
        refresher.status,
    ) { auth, mine, balance, team, status ->
        LeaveState(
            auth = auth,
            content = status.toLoadable(LeaveContent(balance, mine), isEmpty = balance == null && mine.isEmpty()),
            pendingSync = mine.count { it.syncState.isPending },
            teamPending = team.count { it.status == LeaveStatus.PENDING },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LeaveState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch {
        val user = container.authRepository.currentUser ?: return@launch
        if (user.employee == null) return@launch
        container.leaveRepository.refreshMine(force)
        if (user.canReview) container.leaveRepository.refreshTeam(force)
    }
}
