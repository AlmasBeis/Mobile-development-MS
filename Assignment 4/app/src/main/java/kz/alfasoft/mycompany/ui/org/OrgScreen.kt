package kz.alfasoft.mycompany.ui.org

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.data.model.DepartmentGroup
import kz.alfasoft.mycompany.domain.StaffDirectory
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.UiState
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.ErrorState
import kz.alfasoft.mycompany.ui.components.LoadingState
import kz.alfasoft.mycompany.ui.components.StaffListItem
import kz.alfasoft.mycompany.ui.components.pluralRu
import kz.alfasoft.mycompany.ui.components.rememberLocalNetworkAccess

private val modes = listOf("Все сотрудники", "Иерархия")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrgScreen(
    onOpenStaff: (Int) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OrgViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val query by viewModel.query.collectAsStateWithLifecycle()
    val departmentId by viewModel.departmentId.collectAsStateWithLifecycle()
    val network = rememberLocalNetworkAccess(onGranted = viewModel::refresh)

    var mode by rememberSaveable { mutableIntStateOf(0) }
    var userExpanded by rememberSaveable { mutableStateOf<List<Int>?>(null) }

    Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp)) {
            modes.forEachIndexed { index, label ->
                SegmentedButton(
                    selected = mode == index,
                    onClick = { mode = index },
                    shape = SegmentedButtonDefaults.itemShape(index, modes.size),
                ) { Text(label) }
            }
        }
        if (mode == 0) {
            SearchAndFilters(
                query = query,
                departmentId = departmentId,
                state = state,
                onQueryChange = viewModel::onQueryChange,
                onDepartmentSelected = viewModel::onDepartmentSelected,
            )
        }

        when (val content = state.content) {
            UiState.Loading -> LoadingState(Modifier.weight(1f))
            is UiState.Error -> ErrorState(
                message = if (network.isGranted) content.message
                else "Нет доступа к локальной сети. Разрешите его, чтобы загрузить данные с сервера.",
                onRetry = { network.ensure(viewModel::refresh) },
                modifier = Modifier.weight(1f),
            )
            is UiState.Success -> PullToRefreshBox(
                isRefreshing = state.isRefreshing,
                onRefresh = viewModel::refresh,
                modifier = Modifier.weight(1f),
            ) {
                if (mode == 0) {
                    StaffList(
                        groups = content.data.groups,
                        foundCount = content.data.foundCount,
                        onOpenStaff = onOpenStaff,
                    )
                } else {
                    val all = content.data.allEmployees
                    val defaultExpanded = remember(all, state.currentStaffId) {
                        state.currentStaffId?.let { StaffDirectory.ancestors(it, all).toSet() }.orEmpty()
                    }
                    val expanded = userExpanded?.toSet() ?: defaultExpanded
                    val rows = remember(all, expanded) { StaffDirectory.flatten(all, expanded) }
                    HierarchyTree(
                        rows = rows,
                        currentStaffId = state.currentStaffId,
                        onToggle = { id -> userExpanded = (if (id in expanded) expanded - id else expanded + id).toList() },
                        onExpandAll = { userExpanded = StaffDirectory.nodesWithSubordinates(all).toList() },
                        onCollapseAll = { userExpanded = emptyList() },
                        onOpenStaff = onOpenStaff,
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilters(
    query: String,
    departmentId: Int?,
    state: OrgUiState,
    onQueryChange: (String) -> Unit,
    onDepartmentSelected: (Int?) -> Unit,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        singleLine = true,
        placeholder = { Text("Имя или фамилия") },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Очистить поиск")
                }
            }
        },
    )
    if (state.departments.isNotEmpty()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                FilterChip(
                    selected = departmentId == null,
                    onClick = { onDepartmentSelected(null) },
                    label = { Text("Все") },
                )
            }
            items(state.departments, key = { it.id }) { department ->
                FilterChip(
                    selected = departmentId == department.id,
                    onClick = { onDepartmentSelected(department.id) },
                    label = { Text(department.name) },
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StaffList(
    groups: List<DepartmentGroup>,
    foundCount: Int,
    onOpenStaff: (Int) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
        item(key = "count") {
            Text(
                "Найдено: $foundCount",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (groups.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    icon = Icons.Default.Search,
                    title = "Никого не найдено",
                    message = "Попробуйте изменить запрос или выбрать другой отдел.",
                )
            }
        }
        groups.forEach { group ->
            stickyHeader(key = "department-${group.department.id}") {
                val count = group.employees.size
                Text(
                    "${group.department.name} · $count ${pluralRu(count, "сотрудник", "сотрудника", "сотрудников")}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = 12.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            items(group.employees, key = { "staff-${it.id}" }) { member ->
                StaffListItem(member = member, onClick = { onOpenStaff(member.id) })
            }
        }
    }
}
