package kz.alfasoft.mycompany.ui.notifications

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DoneAll
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.HighlightOff
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.domain.model.AppNotification
import kz.alfasoft.mycompany.domain.model.NotificationType
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.SkeletonList
import kz.alfasoft.mycompany.ui.components.formatRelative
import kz.alfasoft.mycompany.ui.toLoadable

data class NotificationsState(
    val items: Loadable<List<AppNotification>> = Loadable(),
    val unread: Int = 0,
)

class NotificationsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.notificationRepository
    private val refresher = Refresher(viewModelScope)

    val state: StateFlow<NotificationsState> = combine(repo.notifications, repo.unreadCount, refresher.status) { items, unread, status ->
        NotificationsState(status.toLoadable(items, isEmpty = items.isEmpty()), unread)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), NotificationsState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { repo.refresh(force) }

    fun open(item: AppNotification) {
        if (!item.isRead) viewModelScope.launch { repo.markRead(item.id) }
        container.notifier.cancel(item.id)
    }

    fun markAllRead() {
        viewModelScope.launch { repo.markAllRead() }
        container.notifier.cancelAll()
    }
}

@Composable
fun NotificationsScreen(
    onBack: () -> Unit,
    onOpenLeave: (Int) -> Unit,
    onOpenLearning: () -> Unit,
    vm: NotificationsViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    AppScaffold(
        title = "Уведомления",
        onBack = onBack,
        refreshing = state.items.refreshing,
        onRefresh = { vm.refresh() },
        actions = {
            if (state.unread > 0) IconButton(onClick = vm::markAllRead) { Icon(Icons.Outlined.DoneAll, "Прочитать все") }
        },
    ) { padding ->
        LoadableContent(
            state = state.items,
            onRetry = { vm.refresh() },
            isEmpty = { it.isEmpty() },
            skeleton = { SkeletonList() },
            empty = {
                EmptyState(
                    Icons.Outlined.NotificationsNone,
                    "Уведомлений нет",
                    "Здесь появятся решения по заявкам и изменения в обучении",
                )
            },
        ) { items ->
            LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
                items(items, key = { it.id }) { item ->
                    NotificationRow(item, Modifier.animateItem()) {
                        vm.open(item)
                        when {
                            item.entityType == "leave_request" && item.entityId != null -> onOpenLeave(item.entityId)
                            item.type == NotificationType.ENROLLMENT_UPDATED -> onOpenLearning()
                        }
                    }
                }
            }
        }
    }
}

private fun visualOf(type: NotificationType): Pair<ImageVector, Int> = when (type) {
    NotificationType.LEAVE_SUBMITTED -> Icons.Outlined.PostAdd to 0
    NotificationType.LEAVE_UPDATED -> Icons.Outlined.EditCalendar to 0
    NotificationType.LEAVE_APPROVED -> Icons.Outlined.CheckCircle to 1
    NotificationType.LEAVE_REJECTED -> Icons.Outlined.HighlightOff to 2
    NotificationType.LEAVE_CANCELLED -> Icons.Outlined.EventBusy to 3
    NotificationType.ENROLLMENT_UPDATED -> Icons.Outlined.School to 0
    NotificationType.UNKNOWN -> Icons.Outlined.NotificationsNone to 3
}

@Composable
private fun NotificationRow(item: AppNotification, modifier: Modifier, onClick: () -> Unit) {
    val (icon, tone) = visualOf(item.type)
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (tone) {
        1 -> scheme.secondaryContainer to scheme.onSecondaryContainer
        2 -> scheme.errorContainer to scheme.onErrorContainer
        3 -> scheme.surfaceContainerHighest to scheme.onSurfaceVariant
        else -> scheme.primaryContainer to scheme.onPrimaryContainer
    }
    Row(
        modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(shape = CircleShape, color = container) {
            Icon(icon, null, tint = content, modifier = Modifier.padding(10.dp).size(22.dp))
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (item.isRead) FontWeight.Normal else FontWeight.SemiBold,
                    modifier = Modifier.weight(1f),
                )
                Text(formatRelative(item.createdAt), style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant)
            }
            Text(item.body, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
        }
        Box(Modifier.padding(top = 6.dp).size(8.dp)) {
            if (!item.isRead) Surface(shape = CircleShape, color = scheme.primary, modifier = Modifier.size(8.dp)) {}
            else Surface(shape = CircleShape, color = Color.Transparent, modifier = Modifier.size(8.dp)) {}
        }
    }
}
