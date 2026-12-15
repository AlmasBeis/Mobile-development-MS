package kz.alfasoft.mycompany.ui.navigation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.SessionEndReason

data class ShellState(
    val auth: AuthState = AuthState.Loading,
    val online: Boolean = true,
    val unreadNotifications: Int = 0,
    val pendingSync: Int = 0,
    val notificationPermissionAsked: Boolean = true,
)

/** Состояние «оболочки» приложения: кто вошёл, есть ли сеть, бейджи на островке. */
class AppViewModel(private val container: AppContainer) : ViewModel() {
    val state: StateFlow<ShellState> = combine(
        container.authRepository.authState,
        container.connectivity.isOnline,
        container.notificationRepository.unreadCount,
        container.leaveRepository.pendingCount,
        container.sessionStore.notificationPermissionAsked,
    ) { auth, online, unread, pending, asked ->
        ShellState(auth, online, unread, pending, asked)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ShellState())

    val sessionEnded: SharedFlow<SessionEndReason> = container.authRepository.sessionEnded

    val messages: SharedFlow<String> = container.messages.messages

    fun onNotificationPermissionAsked() {
        viewModelScope.launch { container.sessionStore.setNotificationPermissionAsked() }
    }

    /** Выбор «Продолжить как гость» запоминается: при следующем запуске экрана приветствия не будет. */
    fun continueAsGuest() {
        viewModelScope.launch { container.authRepository.continueAsGuest() }
    }

    fun onLocalNetworkGranted() = container.onLocalNetworkGranted()

    /** Заявка из уведомления: находит или загружает её и возвращает локальный ключ. */
    suspend fun resolveLeave(serverId: Int): String? = runCatching {
        container.leaveRepository.loadByServerId(serverId, container.authRepository.currentUser?.employeeId)
    }.getOrNull()

    fun markNotificationRead(id: Int) {
        viewModelScope.launch { container.notificationRepository.markRead(id) }
    }
}
