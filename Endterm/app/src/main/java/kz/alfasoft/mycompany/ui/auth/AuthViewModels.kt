package kz.alfasoft.mycompany.ui.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.data.repo.AuthRepository

data class LoginState(
    val login: String = "",
    val password: String = "",
    val loginError: String? = null,
    val passwordError: String? = null,
    val formError: String? = null,
    val submitting: Boolean = false,
    val done: Boolean = false,
)

class LoginViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(LoginState())
    val state: StateFlow<LoginState> = _state.asStateFlow()

    fun onLogin(value: String) = _state.update { it.copy(login = value, loginError = null, formError = null) }
    fun onPassword(value: String) = _state.update { it.copy(password = value, passwordError = null, formError = null) }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val loginError = if (s.login.isBlank()) "Введите username или email" else null
        val passwordError = if (s.password.isEmpty()) "Введите пароль" else null
        if (loginError != null || passwordError != null) {
            _state.update { it.copy(loginError = loginError, passwordError = passwordError) }
            return
        }
        _state.update { it.copy(submitting = true, formError = null) }
        viewModelScope.launch {
            try {
                auth.login(s.login, s.password)
                _state.update { it.copy(submitting = false, done = true, password = "") }
            } catch (e: ApiException) {
                _state.update {
                    it.copy(
                        submitting = false,
                        loginError = e.fieldErrors["login"],
                        passwordError = e.fieldErrors["password"],
                        formError = when (e.code) {
                            "INVALID_CREDENTIALS" -> "Неверный логин или пароль"
                            else -> e.message
                        },
                    )
                }
            }
        }
    }
}

data class SignUpState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirm: String = "",
    val errors: Map<String, String> = emptyMap(),
    val formError: String? = null,
    val submitting: Boolean = false,
    val done: Boolean = false,
)

class SignUpViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _state = MutableStateFlow(SignUpState())
    val state: StateFlow<SignUpState> = _state.asStateFlow()

    fun onUsername(v: String) = edit("username") { copy(username = v.trim()) }
    fun onEmail(v: String) = edit("email") { copy(email = v.trim()) }
    fun onPassword(v: String) = edit("password") { copy(password = v) }
    fun onConfirm(v: String) = edit("confirm") { copy(confirm = v) }

    private fun edit(field: String, change: SignUpState.() -> SignUpState) =
        _state.update { it.change().copy(errors = it.errors - field, formError = null) }

    fun submit() {
        val s = _state.value
        if (s.submitting) return
        val errors = validate(s)
        if (errors.isNotEmpty()) {
            _state.update { it.copy(errors = errors) }
            return
        }
        _state.update { it.copy(submitting = true, formError = null) }
        viewModelScope.launch {
            try {
                auth.signup(s.username, s.email, s.password)
                _state.update { it.copy(submitting = false, done = true, password = "", confirm = "") }
            } catch (e: ApiException) {
                _state.update {
                    it.copy(
                        submitting = false,
                        errors = e.fieldErrors,
                        formError = if (e.fieldErrors.isEmpty()) e.message else null,
                    )
                }
            }
        }
    }

    companion object {
        /** Те же правила, что на сервере: ошибка видна сразу, без запроса. */
        fun validate(s: SignUpState): Map<String, String> = buildMap {
            AccountRules.username(s.username)?.let { put("username", it) }
            AccountRules.email(s.email)?.let { put("email", it) }
            AccountRules.password(s.password)?.let { put("password", it) }
            if (s.confirm != s.password) put("confirm", "Пароли не совпадают")
        }
    }
}

/** Правила полей аккаунта — общие для регистрации, профиля и смены пароля. */
object AccountRules {
    private val USERNAME = Regex("^[A-Za-z0-9_.-]{3,30}$")
    private val EMAIL = Regex("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$")

    fun username(value: String) = if (USERNAME.matches(value.trim())) null else "3–30 символов: латиница, цифры, _ . -"
    fun email(value: String) = if (EMAIL.matches(value.trim())) null else "Некорректный email"
    fun password(value: String) = when {
        value.length !in 8..72 -> "Пароль: 8–72 символа"
        !(value.any { it.isLetter() } && value.any { it.isDigit() }) -> "Нужны и буквы, и цифры"
        else -> null
    }
}
