package kz.alfasoft.mycompany

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.core.AppClock
import kz.alfasoft.mycompany.core.ConnectivityObserver
import kz.alfasoft.mycompany.core.SessionStore
import kz.alfasoft.mycompany.core.notifications.AppNotifier
import kz.alfasoft.mycompany.data.local.AppDatabase
import kz.alfasoft.mycompany.data.realtime.RealtimeClient
import kz.alfasoft.mycompany.data.realtime.RealtimeEvent
import kz.alfasoft.mycompany.data.remote.AuthApi
import kz.alfasoft.mycompany.data.remote.AuthInterceptor
import kz.alfasoft.mycompany.data.remote.CourseApi
import kz.alfasoft.mycompany.data.remote.LeaveApi
import kz.alfasoft.mycompany.data.remote.MeApi
import kz.alfasoft.mycompany.data.remote.NetworkModule
import kz.alfasoft.mycompany.data.remote.OrgApi
import kz.alfasoft.mycompany.data.repo.AuthRepository
import kz.alfasoft.mycompany.data.repo.CacheTimestamps
import kz.alfasoft.mycompany.data.repo.CourseRepository
import kz.alfasoft.mycompany.data.repo.LeaveRepository
import kz.alfasoft.mycompany.data.repo.NotificationRepository
import kz.alfasoft.mycompany.data.repo.OrgRepository
import kz.alfasoft.mycompany.data.repo.SessionHooks
import kz.alfasoft.mycompany.ui.UiMessages
import kz.alfasoft.mycompany.work.WorkScheduler
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val clock: AppClock = AppClock.System

    val sessionStore = SessionStore(context)
    val connectivity = ConnectivityObserver(context, scope)
    val notifier = AppNotifier(context)
    val workScheduler = WorkScheduler(context)
    val database = AppDatabase.build(context)
    val messages = UiMessages()

    private val _isForeground = MutableStateFlow(false)
    val isForeground: StateFlow<Boolean> = _isForeground.asStateFlow()
    fun setForeground(value: Boolean) { _isForeground.value = value }

    private val okHttp = NetworkModule.okHttp(
        auth = AuthInterceptor(
            currentToken = { sessionStore.cachedToken },
            onSessionRejected = { token, code -> authRepository.onTokenRejected(token, code) },
        ),
        logRequests = BuildConfig.DEBUG,
    )
    private val retrofit = NetworkModule.retrofit(BuildConfig.API_BASE_URL, okHttp)
    private val authApi = retrofit.create(AuthApi::class.java)
    private val meApi = retrofit.create(MeApi::class.java)
    private val orgApi = retrofit.create(OrgApi::class.java)
    private val courseApi = retrofit.create(CourseApi::class.java)
    private val leaveApi = retrofit.create(LeaveApi::class.java)

    private val cache = CacheTimestamps(database.accountDao(), clock)

    val authRepository: AuthRepository = AuthRepository(authApi, meApi, sessionStore, database, cache, scope).also {
        it.hooks = object : SessionHooks {
            override fun onSignedIn() {
                workScheduler.startPeriodicSync()
                scope.launch { if (leaveRepository.hasPending()) workScheduler.enqueueOutbox() }
            }

            override fun onSignedOut() {
                workScheduler.cancelSessionWork()
                notifier.cancelAll()
            }
        }
    }
    val orgRepository = OrgRepository(orgApi, database.orgDao(), database.accountDao(), cache)
    val courseRepository = CourseRepository(courseApi, meApi, database.courseDao(), sessionStore, cache)
    val leaveRepository = LeaveRepository(
        leaveApi, meApi, database.leaveDao(), connectivity, clock, cache,
        enqueueOutbox = workScheduler::enqueueOutbox,
    )
    val notificationRepository = NotificationRepository(meApi, database.notificationDao(), sessionStore, notifier, cache)

    private val token: StateFlow<String?> = sessionStore.token.stateIn(scope, SharingStarted.Eagerly, null)

    val realtime = RealtimeClient(
        client = okHttp,
        baseUrl = BuildConfig.API_BASE_URL,
        json = NetworkModule.json,
        scope = scope,
        onEvent = ::onRealtimeEvent,
        // Отказ при подключении: REST-запрос покажет, жива ли сессия (при 401 интерцептор её завершит).
        onUnauthorized = { runCatching { authRepository.refreshProfile(force = true) } },
    )

    fun start() {
        realtime.bind(token, isForeground, connectivity.isOnline)
        scope.launch { runCatching { authRepository.restore() } }
    }

    private suspend fun onRealtimeEvent(event: RealtimeEvent) {
        when (event) {
            is RealtimeEvent.NotificationCreated -> {
                notificationRepository.onRealtime(event.notification)
                runCatching { orgRepository.refreshDashboard(force = true) }
            }
            is RealtimeEvent.LeaveRequestUpdated ->
                leaveRepository.onRealtime(event.request, authRepository.currentUser?.employeeId)
        }
    }

    fun onLocalNetworkGranted() {
        scope.launch { runCatching { authRepository.restore() } }
    }
}
