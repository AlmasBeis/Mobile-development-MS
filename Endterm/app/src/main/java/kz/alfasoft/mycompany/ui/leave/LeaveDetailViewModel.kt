package kz.alfasoft.mycompany.ui.leave

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.data.repo.SaveOutcome
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.RefreshStatus
import kz.alfasoft.mycompany.ui.navigation.LeaveDetailRoute
import kz.alfasoft.mycompany.ui.toLoadable
import java.time.LocalDate

data class LeaveDetailState(
    val request: Loadable<LeaveRequest> = Loadable(),
    val isMine: Boolean = false,
    val canReview: Boolean = false,
    val online: Boolean = true,
    val busy: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val closed: Boolean = false,
)

/**
 * Карточка заявки. Открывается по локальному ключу (из списка) или по серверному id
 * (из уведомления): во втором случае заявка сначала загружается в Room.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LeaveDetailViewModel(private val container: AppContainer, saved: SavedStateHandle) : ViewModel() {
    private val route = saved.toRoute<LeaveDetailRoute>()
    private val repo = container.leaveRepository
    private val messages = container.messages
    private val localId = MutableStateFlow(route.localId)
    private val status = MutableStateFlow(RefreshStatus(attempted = route.localId != null))
    private val busy = MutableStateFlow(false)
    private val closed = MutableStateFlow(false)

    val state: StateFlow<LeaveDetailState> = combine(
        localId.filterNotNull().flatMapLatest { repo.request(it) },
        status,
        container.authRepository.authState,
        container.connectivity.isOnline,
        combine(busy, closed) { b, c -> b to c },
    ) { request, st, auth, online, (isBusy, isClosed) ->
        val user = (auth as? AuthState.Authenticated)?.user
        val mine = request != null && request.employeeId == user?.employeeId
        LeaveDetailState(
            request = st.toLoadable(request, isEmpty = request == null),
            isMine = mine,
            canReview = !mine && user?.canReview == true && request?.status == LeaveStatus.PENDING && request.serverId != null,
            online = online,
            busy = isBusy,
            today = container.clock.today(),
            closed = isClosed,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LeaveDetailState())

    init {
        load()
    }

    fun load() {
        val serverId = route.serverId
        val known = localId.value
        viewModelScope.launch {
            status.value = status.value.copy(refreshing = true, error = null)
            try {
                val me = container.authRepository.currentUser?.employeeId
                if (known == null) {
                    if (serverId != null) localId.value = repo.loadByServerId(serverId, me)
                } else {
                    // Свежая версия с сервера: решение руководителя могло прийти, пока экран был закрыт.
                    repo.request(known).first()?.serverId?.let { repo.loadByServerId(it, me) }
                }
                status.value = RefreshStatus(attempted = true)
            } catch (e: ApiException) {
                status.value = RefreshStatus(error = e, attempted = true)
            }
        }
    }

    fun cancel() = act {
        val id = localId.value ?: return@act
        when (repo.cancel(id)) {
            null -> { messages.send("Черновик удалён"); closed.value = true }
            SaveOutcome.SENT -> messages.send("Заявка отменена")
            SaveOutcome.QUEUED -> messages.send("Нет сети: отмена уйдёт автоматически")
        }
    }

    fun retry() = act {
        localId.value?.let { repo.retryFailed(it) }
        messages.send("Повторим отправку")
    }

    fun discard() = act {
        val request = state.value.request.data ?: return@act
        localId.value?.let { repo.discardFailed(it) }
        if (request.serverId == null) {
            messages.send("Черновик удалён")
            closed.value = true
        } else {
            messages.send("Вернули версию с сервера")
        }
    }

    fun review(approve: Boolean, comment: String) = act {
        val serverId = state.value.request.data?.serverId ?: return@act
        repo.review(serverId, approve, comment)
        messages.send(if (approve) "Заявка одобрена" else "Заявка отклонена")
    }

    private fun act(block: suspend () -> Unit) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                block()
            } catch (e: ApiException) {
                messages.send(if (e.isConnectivity) "Нет сети. Попробуйте позже" else e.message ?: "Ошибка")
            } finally {
                busy.value = false
            }
        }
    }
}
