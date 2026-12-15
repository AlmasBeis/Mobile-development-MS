package kz.alfasoft.mycompany.ui.profile

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.ui.RefreshStatus
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.auth.AccountRules

data class ProfileState(
    val auth: AuthState = AuthState.Loading,
    val refresh: RefreshStatus = RefreshStatus(),
    val pendingSync: Int = 0,
    val unread: Int = 0,
    val online: Boolean = true,
    val loggingOut: Boolean = false,
)

/** Профиль: данные с сервера (GET /api/me) кэшируются в Room и обновляются при открытии. */
class ProfileViewModel(private val container: AppContainer) : ViewModel() {
    private val refresher = Refresher(viewModelScope)
    private val loggingOut = MutableStateFlow(false)

    val state: StateFlow<ProfileState> = combine(
        container.authRepository.authState,
        refresher.status,
        container.leaveRepository.pendingCount,
        combine(container.notificationRepository.unreadCount, container.connectivity.isOnline) { u, o -> u to o },
        loggingOut,
    ) { auth, status, pending, (unread, online), out ->
        ProfileState(auth, status, pending, unread, online, out)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProfileState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.authRepository.refreshProfile(force) }

    fun logout() {
        if (loggingOut.value) return
        viewModelScope.launch {
            loggingOut.value = true
            container.authRepository.logout()
            loggingOut.value = false
            container.messages.send("Вы вышли из аккаунта")
        }
    }
}

data class AccountFormState(
    val username: String = "",
    val email: String = "",
    val errors: Map<String, String> = emptyMap(),
    val formError: String? = null,
    val submitting: Boolean = false,
    val done: Boolean = false,
)

class EditAccountViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    private val user = container.authRepository.currentUser
    private val _state = MutableStateFlow(
        AccountFormState(
            username = saved[KEY_USERNAME] ?: user?.username.orEmpty(),
            email = saved[KEY_EMAIL] ?: user?.email.orEmpty(),
        ),
    )
    val state: StateFlow<AccountFormState> = _state.asStateFlow()

    fun onUsername(value: String) {
        saved[KEY_USERNAME] = value
        _state.update { it.copy(username = value, errors = it.errors - "username", formError = null) }
    }

    fun onEmail(value: String) {
        saved[KEY_EMAIL] = value
        _state.update { it.copy(email = value, errors = it.errors - "email", formError = null) }
    }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val errors = buildMap {
            AccountRules.username(s.username)?.let { put("username", it) }
            AccountRules.email(s.email)?.let { put("email", it) }
        }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true) }
            try {
                container.authRepository.updateProfile(s.username, s.email)
                container.messages.send("Профиль сохранён")
                _state.update { it.copy(submitting = false, done = true) }
            } catch (e: ApiException) {
                _state.update {
                    it.copy(submitting = false, errors = e.fieldErrors, formError = if (e.fieldErrors.isEmpty()) e.message else null)
                }
            }
        }
    }

    private companion object {
        const val KEY_USERNAME = "username"
        const val KEY_EMAIL = "email"
    }
}

data class PasswordFormState(
    val current: String = "",
    val new: String = "",
    val confirm: String = "",
    val errors: Map<String, String> = emptyMap(),
    val formError: String? = null,
    val submitting: Boolean = false,
    val done: Boolean = false,
)

/** Пароли не сохраняются в SavedStateHandle: им не место в Bundle. */
class ChangePasswordViewModel(private val container: AppContainer) : ViewModel() {
    private val _state = MutableStateFlow(PasswordFormState())
    val state: StateFlow<PasswordFormState> = _state.asStateFlow()

    fun onCurrent(v: String) = _state.update { it.copy(current = v, errors = it.errors - "currentPassword", formError = null) }
    fun onNew(v: String) = _state.update { it.copy(new = v, errors = it.errors - "newPassword", formError = null) }
    fun onConfirm(v: String) = _state.update { it.copy(confirm = v, errors = it.errors - "confirm", formError = null) }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val errors = buildMap {
            if (s.current.isEmpty()) put("currentPassword", "Укажите текущий пароль")
            AccountRules.password(s.new)?.let { put("newPassword", it) }
            if (s.new.isNotEmpty() && s.new == s.current) put("newPassword", "Новый пароль должен отличаться от текущего")
            if (s.confirm != s.new) put("confirm", "Пароли не совпадают")
        }
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        viewModelScope.launch {
            _state.update { it.copy(submitting = true) }
            try {
                container.authRepository.changePassword(s.current, s.new)
                container.messages.send("Пароль изменён. Другие устройства вышли из аккаунта")
                _state.update { PasswordFormState(done = true) }
            } catch (e: ApiException) {
                _state.update {
                    it.copy(submitting = false, errors = e.fieldErrors, formError = if (e.fieldErrors.isEmpty()) e.message else null)
                }
            }
        }
    }
}
