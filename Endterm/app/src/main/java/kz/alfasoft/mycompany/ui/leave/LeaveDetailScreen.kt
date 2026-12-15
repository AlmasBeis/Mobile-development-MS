package kz.alfasoft.mycompany.ui.leave

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.SyncState
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.ConfirmDialog
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.InfoRow
import kz.alfasoft.mycompany.ui.components.InitialsAvatar
import kz.alfasoft.mycompany.ui.components.RejectDialog
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.components.StatusChip
import kz.alfasoft.mycompany.ui.components.SyncChip
import kz.alfasoft.mycompany.ui.components.daysLabel
import kz.alfasoft.mycompany.ui.components.formatDateTime
import kz.alfasoft.mycompany.ui.components.formatLongDate
import kz.alfasoft.mycompany.ui.components.leaveTypeIcon
import kz.alfasoft.mycompany.ui.components.leaveTypeLabel

@Composable
fun LeaveDetailScreen(
    onBack: () -> Unit,
    onEdit: (String) -> Unit,
    vm: LeaveDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.closed) { if (state.closed) onBack() }
    var confirmCancel by rememberSaveable { mutableStateOf(false) }
    var rejecting by rememberSaveable { mutableStateOf(false) }
    var rejectReason by rememberSaveable { mutableStateOf("") }
    val request = state.request.data

    AppScaffold(
        title = "Заявка",
        onBack = onBack,
        refreshing = state.request.refreshing,
        onRefresh = vm::load,
        actions = {
            if (request != null && state.isMine && request.isEditable) {
                IconButton(onClick = { onEdit(request.localId) }) { Icon(Icons.Outlined.Edit, "Изменить") }
            }
        },
    ) { padding ->
        LoadableContent(
            state = state.request,
            onRetry = vm::load,
            skeleton = { SkeletonCards(3) },
            empty = { EmptyState(Icons.Outlined.EventBusy, "Заявка не найдена", "Возможно, её удалили или она вам недоступна") },
        ) { r ->
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(padding).padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Header(r, state.isMine)
                if (r.syncState == SyncState.FAILED) FailedCard(r, state.busy, vm::retry, vm::discard)
                SectionCard(title = "Детали") {
                    InfoRow("Тип", leaveTypeLabel(r.type))
                    InfoRow("Начало", formatLongDate(r.startDate))
                    InfoRow("Окончание", formatLongDate(r.endDate))
                    InfoRow("Длительность", daysLabel(r.days))
                    InfoRow("Создана", formatDateTime(r.createdAt))
                    if (r.reason.isNotBlank()) {
                        Text("Комментарий", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(r.reason, style = MaterialTheme.typography.bodyLarge)
                    }
                }
                if (r.reviewedAt != null) {
                    SectionCard(title = "Решение") {
                        InfoRow("Руководитель", r.reviewerUsername ?: "—")
                        InfoRow("Когда", formatDateTime(r.reviewedAt))
                        r.reviewComment?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                    }
                }
                if (state.canReview) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = { rejecting = true },
                            enabled = !state.busy && state.online,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.weight(1f),
                        ) { Text("Отклонить") }
                        Button(onClick = { vm.review(true, "") }, enabled = !state.busy && state.online, modifier = Modifier.weight(1f)) {
                            Text("Одобрить")
                        }
                    }
                    if (!state.online) Text("Согласование доступно только онлайн", style = MaterialTheme.typography.bodySmall)
                }
                if (state.isMine && r.isCancellable(state.today)) {
                    TextButton(onClick = { confirmCancel = true }, enabled = !state.busy, modifier = Modifier.fillMaxWidth()) {
                        Text(if (r.serverId == null) "Удалить черновик" else "Отменить заявку", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (confirmCancel && request != null) {
        ConfirmDialog(
            title = if (request.serverId == null) "Удалить черновик?" else "Отменить заявку?",
            text = if (request.serverId == null) "Заявка ещё не отправлена и будет удалена с устройства."
            else "Руководитель получит уведомление. Без сети отмена уйдёт, когда появится интернет.",
            confirmLabel = if (request.serverId == null) "Удалить" else "Отменить заявку",
            destructive = true,
            onConfirm = { confirmCancel = false; vm.cancel() },
            onDismiss = { confirmCancel = false },
        )
    }
    if (rejecting && request != null) {
        RejectDialog(
            employeeName = request.employeeName,
            reason = rejectReason,
            onReasonChange = { rejectReason = it },
            onConfirm = { rejecting = false; vm.review(false, rejectReason); rejectReason = "" },
            onDismiss = { rejecting = false },
        )
    }
}

@Composable
private fun Header(r: LeaveRequest, isMine: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        if (isMine) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(leaveTypeIcon(r.type), null, tint = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.padding(14.dp).size(28.dp))
            }
        } else {
            InitialsAvatar(
                r.employeeName.split(" ").take(2).joinToString("") { it.take(1) },
                r.employeeId,
                size = 56.dp,
            )
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (isMine) leaveTypeLabel(r.type) else r.employeeName, style = MaterialTheme.typography.headlineSmall)
            if (!isMine) Text(r.employeePosition, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusChip(r.status)
                SyncChip(r.syncState)
            }
        }
    }
    if (r.status == LeaveStatus.PENDING && r.syncState.isPending) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Icon(Icons.Outlined.Schedule, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Сохранено на устройстве, отправим при подключении", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun FailedCard(r: LeaveRequest, busy: Boolean, onRetry: () -> Unit, onDiscard: () -> Unit) {
    SectionCard(containerColor = MaterialTheme.colorScheme.errorContainer) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Icons.Outlined.ErrorOutline, null, tint = MaterialTheme.colorScheme.onErrorContainer)
            Column(Modifier.weight(1f)) {
                Text("Сервер не принял изменение", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                Text(r.syncError ?: "Неизвестная ошибка", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onDiscard, enabled = !busy) { Text(if (r.serverId == null) "Удалить" else "Отменить изменения") }
            Button(onClick = onRetry, enabled = !busy) { Text("Повторить") }
        }
    }
}
