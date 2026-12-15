package kz.alfasoft.mycompany.ui.approvals

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.LeaveRequestCard
import kz.alfasoft.mycompany.ui.components.RejectDialog
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.toLoadable

data class ApprovalsState(
    val pendingOnly: Boolean = true,
    val pendingCount: Int = 0,
    val items: Loadable<List<LeaveRequest>> = Loadable(),
    val busyId: Int? = null,
    val online: Boolean = true,
)

/** Заявки подчинённых: кэш в Room, решение — только онлайн. */
class ApprovalsViewModel(private val container: AppContainer) : ViewModel() {
    private val refresher = Refresher(viewModelScope)
    private val pendingOnly = MutableStateFlow(true)
    private val busyId = MutableStateFlow<Int?>(null)

    val state: StateFlow<ApprovalsState> = combine(
        container.leaveRepository.teamRequests,
        pendingOnly,
        refresher.status,
        busyId,
        container.connectivity.isOnline,
    ) { team, onlyPending, status, busy, online ->
        val shown = if (onlyPending) team.filter { it.status == LeaveStatus.PENDING }.sortedBy { it.startDate } else team
        ApprovalsState(
            pendingOnly = onlyPending,
            pendingCount = team.count { it.status == LeaveStatus.PENDING },
            items = status.toLoadable(shown, isEmpty = team.isEmpty()).let { if (team.isNotEmpty()) it.copy(data = shown) else it },
            busyId = busy,
            online = online,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ApprovalsState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.leaveRepository.refreshTeam(force) }

    fun setPendingOnly(value: Boolean) { pendingOnly.value = value }

    fun review(request: LeaveRequest, approve: Boolean, comment: String) {
        val serverId = request.serverId ?: return
        if (busyId.value != null) return
        viewModelScope.launch {
            busyId.value = serverId
            try {
                container.leaveRepository.review(serverId, approve, comment)
                container.messages.send(if (approve) "Одобрено: ${request.employeeName}" else "Отклонено: ${request.employeeName}")
            } catch (e: ApiException) {
                container.messages.send(if (e.isConnectivity) "Нет сети: решение можно принять только онлайн" else e.message ?: "Ошибка")
            } finally {
                busyId.value = null
            }
        }
    }
}

@Composable
fun ApprovalsScreen(
    onBack: () -> Unit,
    onOpen: (String) -> Unit,
    vm: ApprovalsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    var rejecting by rememberSaveable { mutableStateOf<String?>(null) }
    var reason by rememberSaveable { mutableStateOf("") }

    AppScaffold(title = "Согласования", onBack = onBack, refreshing = state.items.refreshing, onRefresh = { vm.refresh() }) { padding ->
        Column(Modifier.fillMaxSize()) {
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                SegmentedButton(state.pendingOnly, { vm.setPendingOnly(true) }, SegmentedButtonDefaults.itemShape(0, 2)) {
                    Text("Ждут решения · ${state.pendingCount}")
                }
                SegmentedButton(!state.pendingOnly, { vm.setPendingOnly(false) }, SegmentedButtonDefaults.itemShape(1, 2)) {
                    Text("Все")
                }
            }
            LoadableContent(
                state = state.items,
                onRetry = { vm.refresh() },
                isEmpty = { it.isEmpty() },
                skeleton = { SkeletonCards(3) },
                empty = {
                    EmptyState(
                        Icons.Outlined.TaskAlt,
                        if (state.pendingOnly) "Всё согласовано" else "Заявок нет",
                        "Когда подчинённый отправит заявку, придёт уведомление",
                    )
                },
            ) { items ->
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    items(items, key = { it.localId }) { r ->
                        Column(Modifier.animateItem(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            LeaveRequestCard(r, onClick = { onOpen(r.localId) }, showEmployee = true)
                            if (r.status == LeaveStatus.PENDING) {
                                val busy = state.busyId != null || !state.online
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { rejecting = r.localId },
                                        enabled = !busy,
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier.weight(1f),
                                    ) { Text("Отклонить") }
                                    Button(onClick = { vm.review(r, true, "") }, enabled = !busy, modifier = Modifier.weight(1f)) {
                                        Text(if (state.busyId == r.serverId) "…" else "Одобрить")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    val target = state.items.data?.find { it.localId == rejecting }
    if (target != null) {
        RejectDialog(
            employeeName = target.employeeName,
            reason = reason,
            onReasonChange = { reason = it },
            onConfirm = { vm.review(target, false, reason); rejecting = null; reason = "" },
            onDismiss = { rejecting = null },
        )
    }
}
