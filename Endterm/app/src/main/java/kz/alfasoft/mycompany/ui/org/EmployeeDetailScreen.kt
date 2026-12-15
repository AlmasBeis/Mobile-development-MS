package kz.alfasoft.mycompany.ui.org

import android.content.Intent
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
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.model.EmployeeProfile
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.EmployeeRow
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.InfoRow
import kz.alfasoft.mycompany.ui.components.InitialsAvatar
import kz.alfasoft.mycompany.ui.components.NavRow
import kz.alfasoft.mycompany.ui.components.Pill
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.SectionHeader
import kz.alfasoft.mycompany.ui.components.SkeletonCards
import kz.alfasoft.mycompany.ui.components.formatLongDate
import kz.alfasoft.mycompany.ui.components.formatTenure

@Composable
fun EmployeeDetailScreen(
    onBack: () -> Unit,
    onOpenEmployee: (Int) -> Unit,
    onLogin: () -> Unit,
    vm: EmployeeDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    AppScaffold(
        title = state.profile.data?.employee?.displayName ?: "Сотрудник",
        onBack = onBack,
        refreshing = state.profile.refreshing,
        onRefresh = { vm.refresh() },
    ) { padding ->
        LoadableContent(
            state = state.profile,
            onRetry = { vm.refresh() },
            skeleton = { SkeletonCards(3) },
            empty = { EmptyState(Icons.Outlined.PersonOff, "Сотрудник не найден", "Возможно, карточку удалили") },
        ) { profile ->
            EmployeeContent(profile, state, padding, onOpenEmployee, onLogin)
        }
    }
}

@Composable
private fun EmployeeContent(
    profile: EmployeeProfile,
    state: EmployeeDetailState,
    padding: PaddingValues,
    onOpenEmployee: (Int) -> Unit,
    onLogin: () -> Unit,
) {
    val e = profile.employee
    val context = LocalContext.current
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = padding.calculateBottomPadding()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                InitialsAvatar(e.initials, e.id, size = 96.dp, highlighted = state.isMe)
                Text(e.fullName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 12.dp))
                Text(e.position, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Pill(
                    e.departmentName,
                    MaterialTheme.colorScheme.secondaryContainer,
                    MaterialTheme.colorScheme.onSecondaryContainer,
                    Modifier.padding(top = 8.dp),
                )
            }
        }
        item {
            if (state.isGuest) {
                SectionCard {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.primary)
                        Text("Email и телефон видны после входа", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    }
                    FilledTonalButton(onClick = onLogin) { Text("Войти") }
                }
            } else {
                SectionCard(title = "Контакты") {
                    e.email?.let { email ->
                        NavRow(Icons.Outlined.Email, email, subtitle = "Написать письмо", onClick = {
                            context.startActivity(Intent(Intent.ACTION_SENDTO, "mailto:$email".toUri()))
                        })
                    }
                    e.phone?.let { phone ->
                        NavRow(Icons.Outlined.Call, phone, subtitle = "Позвонить", onClick = {
                            context.startActivity(Intent(Intent.ACTION_DIAL, "tel:$phone".toUri()))
                        })
                    }
                    if (e.email == null && e.phone == null) Text("Контакты не указаны", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        item {
            SectionCard(title = "Работа") {
                InfoRow("Дата приёма", formatLongDate(e.hireDate))
                InfoRow("Стаж в компании", formatTenure(e.hireDate, state.today))
            }
        }
        profile.manager?.let { manager ->
            item { SectionHeader("Руководитель") }
            item { SectionCard { EmployeeRow(manager, onClick = { onOpenEmployee(manager.id) }) } }
        }
        if (profile.subordinates.isNotEmpty()) {
            item { SectionHeader("Подчинённые · ${profile.subordinates.size}") }
            items(profile.subordinates, key = { "s${it.id}" }) { s -> EmployeeRow(s, onClick = { onOpenEmployee(s.id) }) }
        }
        if (profile.colleagues.isNotEmpty()) {
            item { SectionHeader("Коллеги по отделу") }
            items(profile.colleagues, key = { "c${it.id}" }) { c -> EmployeeRow(c, onClick = { onOpenEmployee(c.id) }) }
        }
    }
}
