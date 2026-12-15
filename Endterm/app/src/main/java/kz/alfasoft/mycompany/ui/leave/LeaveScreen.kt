package kz.alfasoft.mycompany.ui.leave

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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.TaskAlt
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.BalanceCard
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.GuestGate
import kz.alfasoft.mycompany.ui.components.LedgerRow
import kz.alfasoft.mycompany.ui.components.LeaveRequestCard
import kz.alfasoft.mycompany.ui.components.LocalSnackbar
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.components.requestsLabel

@Composable
fun LeaveScreen(
    onNew: () -> Unit,
    onOpen: (String) -> Unit,
    onOpenApprovals: () -> Unit,
    onLogin: () -> Unit,
    onSignUp: () -> Unit,
    vm: LeaveViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val user = state.user
    var section by rememberSaveable { mutableIntStateOf(0) }
    val snackbar = LocalSnackbar.current
    LaunchedEffect(state.content.error, state.content.data != null) {
        if (state.content.error != null && state.content.data != null) snackbar.showSnackbar("Показаны сохранённые данные. ${state.content.error}")
    }
    // Вход выполнен после открытия вкладки — загружаем данные пользователя.
    LaunchedEffect(user?.id) { if (user != null) vm.refresh(force = false) }

    val canCreate = user?.hasEmployeeCard == true
    AppScaffold(
        title = "Отпуск",
        refreshing = state.content.refreshing,
        onRefresh = if (canCreate) ({ vm.refresh() }) else null,
        floatingActionButton = {
            if (canCreate) {
                ExtendedFloatingActionButton(
                    onClick = onNew,
                    icon = { Icon(Icons.Outlined.Add, null) },
                    text = { Text("Новая заявка") },
                )
            }
        },
    ) { padding ->
        when {
            state.auth is AuthState.Guest -> GuestGate(
                icon = Icons.Outlined.BeachAccess,
                title = "Отпуска после входа",
                message = "Заявки и баланс дней привязаны к вашей карточке сотрудника",
                features = listOf(
                    "Баланс и журнал начислений",
                    "Заявки на отпуск, больничный и отпуск за свой счёт",
                    "Работает без сети: заявка уйдёт, когда появится интернет",
                    "Уведомление, когда руководитель примет решение",
                ),
                onLogin = onLogin,
                onSignUp = onSignUp,
                contentPadding = padding,
            )
            user != null && !user.hasEmployeeCard -> EmptyState(
                Icons.Outlined.EventBusy,
                "Карточка сотрудника не привязана",
                "Отпуска доступны сотрудникам. Обратитесь к администратору, чтобы он привязал вашу карточку",
            )
            else -> LoadableContent(
                state = state.content,
                onRetry = { vm.refresh() },
                skeleton = { SkeletonCards(4) },
            ) { content ->
                LazyColumn(
                    Modifier.fillMaxSize(),
                    // Ещё 72 dp снизу, чтобы последняя карточка не пряталась за кнопкой «Новая заявка».
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding() + 72.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    content.balance?.let { item { BalanceCard(it) } }
                    if (user?.canReview == true) {
                        item {
                            SectionCard(onClick = onOpenApprovals, containerColor = MaterialTheme.colorScheme.tertiaryContainer) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Outlined.TaskAlt, null)
                                    Column(Modifier.weight(1f)) {
                                        Text("Согласования", style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            if (state.teamPending > 0) "Ждут решения: ${requestsLabel(state.teamPending)}" else "Новых заявок нет",
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (state.pendingSync > 0) {
                        item {
                            SectionCard(containerColor = MaterialTheme.colorScheme.secondaryContainer) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Outlined.CloudUpload, null)
                                    Text(
                                        "Ждут отправки: ${requestsLabel(state.pendingSync)}. Отправим автоматически при подключении",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }
                    item {
                        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                            listOf("Заявки", "Журнал").forEachIndexed { i, label ->
                                SegmentedButton(
                                    selected = section == i,
                                    onClick = { section = i },
                                    shape = SegmentedButtonDefaults.itemShape(i, 2),
                                ) { Text(label) }
                            }
                        }
                    }
                    if (section == 0) {
                        if (content.requests.isEmpty()) {
                            item {
                                EmptyState(
                                    Icons.Outlined.BeachAccess,
                                    "Заявок пока нет",
                                    "Запланируйте отпуск: заявка уйдёт руководителю на согласование",
                                    actionLabel = "Новая заявка",
                                    onAction = onNew,
                                )
                            }
                        }
                        items(content.requests, key = { it.localId }) { r ->
                            LeaveRequestCard(r, onClick = { onOpen(r.localId) }, modifier = Modifier.animateItem())
                        }
                    } else {
                        val entries = content.balance?.entries.orEmpty()
                        if (entries.isEmpty()) {
                            item { EmptyState(Icons.Outlined.EventBusy, "Журнал пуст", "Начисления появятся с первого числа месяца") }
                        } else {
                            item {
                                SectionCard {
                                    entries.forEachIndexed { i, e ->
                                        LedgerRow(e)
                                        if (i != entries.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
