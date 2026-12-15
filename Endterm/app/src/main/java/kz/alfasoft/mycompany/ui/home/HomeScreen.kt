package kz.alfasoft.mycompany.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Login
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.EventAvailable
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.HourglassTop
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.Dashboard
import kz.alfasoft.mycompany.domain.model.User
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.LocalSnackbar
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.SectionHeader
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.components.StatTile
import kz.alfasoft.mycompany.ui.components.daysLabel
import kz.alfasoft.mycompany.ui.components.formatPeriod
import kz.alfasoft.mycompany.ui.components.formatWeekdayDate
import kz.alfasoft.mycompany.ui.components.greeting
import kz.alfasoft.mycompany.ui.components.leaveTypeLabel
import kz.alfasoft.mycompany.ui.components.requestsLabel

@Composable
fun HomeScreen(
    onOpenNotifications: () -> Unit,
    onOpenApprovals: () -> Unit,
    onNewLeave: () -> Unit,
    onOpenLeaveTab: () -> Unit,
    onOpenOrg: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenMyLearning: () -> Unit,
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
    vm: HomeViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbar.current
    val user = state.user
    val dashboardError = state.dashboard.error
    LaunchedEffect(dashboardError, state.dashboard.data != null) {
        // Данные есть, но обновить не удалось — не прячем их, а сообщаем.
        if (dashboardError != null && state.dashboard.data != null) snackbar.showSnackbar(dashboardError)
    }

    AppScaffold(
        title = if (user != null) "${greeting(state.hour)}, ${user.employee?.firstName ?: user.username}" else greeting(state.hour),
        refreshing = state.dashboard.refreshing,
        onRefresh = { vm.refresh() },
        actions = {
            if (user != null) {
                IconButton(onClick = onOpenNotifications) {
                    BadgedBox(badge = { if (state.unread > 0) Badge { Text("${state.unread}") } }) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Уведомления")
                    }
                }
            } else {
                IconButton(onClick = onLogin) { Icon(Icons.AutoMirrored.Outlined.Login, contentDescription = "Войти") }
            }
        },
    ) { padding ->
        LoadableContent(
            state = state.dashboard,
            onRetry = { vm.refresh() },
            modifier = Modifier.fillMaxSize(),
            skeleton = { SkeletonCards(4, contentPadding = PaddingValues(16.dp)) },
        ) { dashboard ->
            HomeContent(
                user = user,
                dashboard = dashboard,
                date = formatWeekdayDate(state.today),
                pendingSync = state.pendingSync,
                padding = padding,
                onOpenApprovals = onOpenApprovals,
                onNewLeave = onNewLeave,
                onOpenLeaveTab = onOpenLeaveTab,
                onOpenOrg = onOpenOrg,
                onOpenCourses = onOpenCourses,
                onOpenMyLearning = onOpenMyLearning,
                onLogin = onLogin,
                onSignUp = onSignUp,
            )
        }
    }
}

@Composable
private fun HomeContent(
    user: User?,
    dashboard: Dashboard,
    date: String,
    pendingSync: Int,
    padding: PaddingValues,
    onOpenApprovals: () -> Unit,
    onNewLeave: () -> Unit,
    onOpenLeaveTab: () -> Unit,
    onOpenOrg: () -> Unit,
    onOpenCourses: () -> Unit,
    onOpenMyLearning: () -> Unit,
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item {
            Text(date, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        if (user == null) {
            item {
                SectionCard(containerColor = MaterialTheme.colorScheme.primaryContainer) {
                    Text("Вы в гостевом режиме", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Смотрите оргструктуру и каталог курсов. Войдите, чтобы подавать заявки на отпуск, " +
                            "записываться на курсы и видеть контакты коллег.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onLogin) { Text("Войти") }
                        OutlinedButton(onClick = onSignUp) { Text("Регистрация") }
                    }
                }
            }
        }

        if (pendingSync > 0) {
            item {
                SectionCard(onClick = onOpenLeaveTab, containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.CloudUpload, null, tint = MaterialTheme.colorScheme.onSecondaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Ждут отправки: ${requestsLabel(pendingSync)}", style = MaterialTheme.typography.titleMedium)
                            Text("Отправим автоматически, как только появится сеть", style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        if (user != null && dashboard.pendingReviews != null && dashboard.pendingReviews > 0) {
            item {
                SectionCard(onClick = onOpenApprovals, containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.TaskAlt, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                        Column(Modifier.weight(1f)) {
                            Text("Ждут вашего решения", style = MaterialTheme.typography.titleMedium)
                            Text(requestsLabel(dashboard.pendingReviews), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        }

        val me = dashboard.me
        if (user != null && me != null) {
            item { SectionHeader("Мой отпуск") }
            item {
                SectionCard(onClick = onOpenLeaveTab) {
                    val next = me.nextLeave
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Outlined.WbSunny, null, tint = MaterialTheme.colorScheme.primary)
                        Column(Modifier.weight(1f)) {
                            Text(
                                if (next != null) "Ближайший: ${formatPeriod(next.startDate, next.endDate)}" else "Отпуск не запланирован",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                next?.let { leaveTypeLabel(it.type) } ?: "Самое время спланировать отдых",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    FilledTonalButton(onClick = onNewLeave) {
                        Icon(Icons.Outlined.Add, null, Modifier.padding(end = 6.dp))
                        Text("Новая заявка")
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(daysLabel(me.vacationDaysThisYear), "в отпуске в этом году", Icons.Outlined.BeachAccess, onClick = onOpenLeaveTab)
                    StatTile(
                        me.leavePending.toString(), "на согласовании", Icons.Outlined.HourglassTop,
                        tint = MaterialTheme.colorScheme.tertiary, onClick = onOpenLeaveTab,
                    )
                }
            }
            item { SectionHeader("Обучение") }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    StatTile(me.coursesInProgress.toString(), "курсов в процессе", Icons.Outlined.School, onClick = onOpenMyLearning)
                    StatTile(
                        me.coursesCompleted.toString(), "пройдено", Icons.Outlined.EventAvailable,
                        tint = MaterialTheme.colorScheme.secondary, onClick = onOpenMyLearning,
                    )
                }
            }
        } else if (user != null) {
            item {
                SectionCard {
                    Text("Карточка сотрудника не привязана", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Аккаунт зарегистрирован на email, которого нет в справочнике. Отпуска и обучение " +
                            "станут доступны, когда администратор привяжет вашу карточку.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        item { SectionHeader("Компания") }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile(dashboard.company.employees.toString(), "сотрудников", Icons.Outlined.Groups, onClick = onOpenOrg)
                StatTile(
                    dashboard.company.departments.toString(), "отделов", Icons.Outlined.AccountTree,
                    tint = MaterialTheme.colorScheme.secondary, onClick = onOpenOrg,
                )
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile(dashboard.company.publishedCourses.toString(), "курсов в каталоге", Icons.Outlined.School, onClick = onOpenCourses)
                StatTile(
                    dashboard.company.onLeaveToday.toString(), "в отпуске сегодня", Icons.Outlined.BeachAccess,
                    tint = MaterialTheme.colorScheme.tertiary,
                )
            }
        }
    }
}
