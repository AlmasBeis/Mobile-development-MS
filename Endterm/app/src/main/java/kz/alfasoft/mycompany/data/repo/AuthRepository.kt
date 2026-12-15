package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kz.alfasoft.mycompany.core.SessionStore
import kz.alfasoft.mycompany.data.local.AppDatabase
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.data.remote.AuthApi
import kz.alfasoft.mycompany.data.remote.MeApi
import kz.alfasoft.mycompany.data.remote.apiCall
import kz.alfasoft.mycompany.data.remote.dto.PasswordChangeRequest
import kz.alfasoft.mycompany.data.remote.dto.ProfileUpdateRequest
import kz.alfasoft.mycompany.data.remote.dto.AuthResponse
import kz.alfasoft.mycompany.data.remote.dto.LoginRequest
import kz.alfasoft.mycompany.data.remote.dto.SignupRequest
import kz.alfasoft.mycompany.data.toDomain
import kz.alfasoft.mycompany.data.toEntity
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.SessionEndReason
import kz.alfasoft.mycompany.domain.model.User

/** Что ещё надо сделать при входе и выходе (фоновые задачи, системные уведомления). */
interface SessionHooks {
    fun onSignedIn()
    fun onSignedOut()
}

/**
 * Вход, регистрация, выход и восстановление сессии после перезапуска.
 * Токен лежит в DataStore, профиль — в Room: при запуске пользователь сразу видит свои данные,
 * а сессия проверяется на сервере в фоне ([restore]).
 */
class AuthRepository(
    private val authApi: AuthApi,
    private val meApi: MeApi,
    private val store: SessionStore,
    private val db: AppDatabase,
    private val cache: CacheTimestamps,
    private val scope: CoroutineScope,
) {
    lateinit var hooks: SessionHooks

    private val _sessionEnded = MutableSharedFlow<SessionEndReason>(extraBufferCapacity = 1)
    /** Сессия закончилась не по воле пользователя: показать причину и экран входа. */
    val sessionEnded: SharedFlow<SessionEndReason> = _sessionEnded.asSharedFlow()

    private val mutex = Mutex()

    val authState: StateFlow<AuthState> = combine(
        store.token,
        store.onboarded,
        db.accountDao().observeProfile(),
    ) { token, onboarded, profile ->
        when {
            token != null && profile != null -> AuthState.Authenticated(profile.toDomain())
            token != null -> AuthState.Loading
            else -> AuthState.Guest(onboarded)
        }
    }.stateIn(scope, SharingStarted.Eagerly, AuthState.Loading)

    val currentUser: User? get() = (authState.value as? AuthState.Authenticated)?.user

    suspend fun login(login: String, password: String) {
        val response = apiCall { authApi.login(LoginRequest(login.trim(), password)) }
        startSession(response)
    }

    suspend fun signup(username: String, email: String, password: String) {
        val response = apiCall { authApi.signup(SignupRequest(username.trim(), email.trim(), password)) }
        startSession(response)
    }

    suspend fun continueAsGuest() = store.setOnboarded()

    private suspend fun startSession(response: AuthResponse) = mutex.withLock {
        db.accountDao().upsertProfile(response.user.toEntity())
        // Справочник, загруженный гостем, был без контактов: при следующем открытии загрузим заново.
        db.accountDao().clearSyncMeta()
        store.saveToken(response.token)
        hooks.onSignedIn()
    }

    /**
     * Продлевает сохранённую сессию и обновляет профиль. Без сети ничего не делает — пользователь
     * продолжает работать с кэшем. 401 обрабатывает AuthInterceptor (сессия завершается).
     */
    suspend fun restore() {
        if (store.cachedToken == null) return
        try {
            val response = apiCall { authApi.refresh() }
            mutex.withLock {
                if (store.cachedToken == null) return
                store.saveToken(response.token)
                db.accountDao().upsertProfile(response.user.toEntity())
            }
            cache.markSynced(CacheTimestamps.PROFILE)
            hooks.onSignedIn()
        } catch (e: ApiException) {
            if (!e.isConnectivity && e.kind != ApiException.Kind.UNAUTHORIZED) throw e
        }
    }

    suspend fun refreshProfile(force: Boolean) {
        if (store.cachedToken == null) return
        cache.refresh(CacheTimestamps.PROFILE, force) {
            db.accountDao().upsertProfile(apiCall { meApi.me() }.toEntity())
        }
    }

    suspend fun updateProfile(username: String, email: String) {
        val user = apiCall { meApi.updateProfile(ProfileUpdateRequest(username.trim(), email.trim())) }
        db.accountDao().upsertProfile(user.toEntity())
    }

    /** Сервер завершает остальные сессии пользователя, текущая остаётся. */
    suspend fun changePassword(current: String, new: String) {
        apiCall { meApi.changePassword(PasswordChangeRequest(current, new)) }
    }

    /** Выход по кнопке: отзываем сессию на сервере (если есть сеть) и чистим личные данные. */
    suspend fun logout() {
        runCatching { apiCall { authApi.logout() } }
        clearSession()
    }

    /** Вызывается из AuthInterceptor, когда сервер отверг токен. Старые токены (после refresh) игнорируются. */
    fun onTokenRejected(token: String, code: String?) {
        if (token != store.cachedToken) return
        scope.launch {
            mutex.withLock {
                if (token != store.cachedToken) return@launch
                clearSessionLocked()
            }
            _sessionEnded.emit(
                when (code) {
                    "SESSION_REVOKED" -> SessionEndReason.REVOKED
                    "ACCOUNT_BLOCKED" -> SessionEndReason.BLOCKED
                    else -> SessionEndReason.EXPIRED
                },
            )
        }
    }

    private suspend fun clearSession() = mutex.withLock { clearSessionLocked() }

    private suspend fun clearSessionLocked() {
        store.clearToken()
        hooks.onSignedOut()
        db.leaveDao().clear()
        db.leaveDao().clearBalance()
        db.leaveDao().clearLedger()
        db.courseDao().clearEnrollments()
        db.notificationDao().clear()
        db.accountDao().clearDashboard()
        db.accountDao().clearSyncMeta()
        db.orgDao().clearContacts()
        db.accountDao().clearProfile()
    }
}
