package kz.alfasoft.mycompany.ui.staff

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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.UiState
import kz.alfasoft.mycompany.ui.components.ErrorState
import kz.alfasoft.mycompany.ui.components.InfoRow
import kz.alfasoft.mycompany.ui.components.LoadingState
import kz.alfasoft.mycompany.ui.components.SectionCard
import kz.alfasoft.mycompany.ui.components.StaffAvatar
import kz.alfasoft.mycompany.ui.components.StaffListItem
import kz.alfasoft.mycompany.ui.components.formatDate

@Composable
fun StaffDetailScreen(
    onBack: () -> Unit,
    onOpenStaff: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: StaffDetailViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    Column(modifier = modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
            }
            Text("Карточка сотрудника", style = MaterialTheme.typography.titleMedium)
        }
        when (val s = state) {
            UiState.Loading -> LoadingState(Modifier.weight(1f))
            is UiState.Error -> ErrorState(s.message, onRetry = viewModel::load, modifier = Modifier.weight(1f))
            is UiState.Success -> StaffDetailContent(s.data, onOpenStaff, Modifier.weight(1f))
        }
    }
}

@Composable
private fun StaffDetailContent(detail: StaffDetail, onOpenStaff: (Int) -> Unit, modifier: Modifier = Modifier) {
    val profile = detail.profile
    val member = profile.member
    val colleagues = profile.colleagues
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(key = "header") {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                StaffAvatar(member, size = 88.dp)
                Text(member.fullName, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                Text(
                    member.position,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
        item(key = "info") {
            SectionCard(title = "Работа") {
                InfoRow("Отдел", profile.department.name)
                InfoRow("Дата приёма", formatDate(member.hireDate))
                InfoRow("Стаж", detail.tenure)
            }
        }
        item(key = "contacts") {
            SectionCard(title = "Контакты") {
                InfoRow("Почта", member.email)
                InfoRow("Телефон", member.phone ?: "не указан")
            }
        }
        if (profile.manager != null) {
            item(key = "manager-title") { SectionTitle("Руководитель") }
            item(key = "manager-${profile.manager.id}") {
                StaffListItem(profile.manager, onClick = { onOpenStaff(profile.manager.id) })
            }
        }
        if (profile.subordinates.isNotEmpty()) {
            item(key = "subordinates-title") { SectionTitle("Подчинённые · ${profile.subordinates.size}") }
            items(profile.subordinates, key = { "sub-${it.id}" }) { subordinate ->
                StaffListItem(subordinate, onClick = { onOpenStaff(subordinate.id) })
            }
        }
        if (colleagues.isNotEmpty()) {
            item(key = "colleagues-title") { SectionTitle("Коллеги по отделу") }
            items(colleagues, key = { "col-${it.id}" }) { colleague ->
                StaffListItem(colleague, onClick = { onOpenStaff(colleague.id) })
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 4.dp))
}
