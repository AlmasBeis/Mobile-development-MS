package kz.alfasoft.mycompany.ui.org

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PersonSearch
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import kz.alfasoft.mycompany.domain.TreeRow
import kz.alfasoft.mycompany.ui.AppViewModelProvider
import kz.alfasoft.mycompany.ui.LoadableContent
import kz.alfasoft.mycompany.ui.components.AppScaffold
import kz.alfasoft.mycompany.ui.components.EmployeeRow
import kz.alfasoft.mycompany.ui.components.EmptyState
import kz.alfasoft.mycompany.ui.components.LocalSnackbar
import kz.alfasoft.mycompany.ui.components.Pill
import kz.alfasoft.mycompany.ui.components.SkeletonList
import kz.alfasoft.mycompany.ui.components.employeesLabel

@Composable
fun OrgScreen(
    onOpenEmployee: (Int) -> Unit,
    vm: OrgViewModel = viewModel(factory = AppViewModelProvider.Factory),
) {
    val state by vm.state.collectAsStateWithLifecycle()
    val snackbar = LocalSnackbar.current
    val content = state.content
    LaunchedEffect(content.error, content.data != null) {
        if (content.error != null && content.data != null) snackbar.showSnackbar("Показаны сохранённые данные. ${content.error}")
    }

    AppScaffold(title = "Компания", refreshing = content.refreshing, onRefresh = { vm.refresh() }) { padding ->
        Column(Modifier.fillMaxSize()) {
            SearchField(state.query, vm::onQuery, Modifier.padding(horizontal = 16.dp))
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                OrgMode.entries.forEachIndexed { index, mode ->
                    SegmentedButton(
                        selected = state.mode == mode,
                        onClick = { vm.onMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index, OrgMode.entries.size),
                    ) { Text(if (mode == OrgMode.LIST) "Сотрудники" else "Иерархия") }
                }
            }
            LoadableContent(
                state = content,
                onRetry = { vm.refresh() },
                skeleton = { SkeletonList() },
            ) { data ->
                AnimatedContent(targetState = state.mode, label = "orgMode") { mode ->
                    when (mode) {
                        OrgMode.LIST -> EmployeeList(state, data, padding, vm::onDepartment, onOpenEmployee)
                        OrgMode.TREE -> HierarchyList(state, data.tree, padding, vm::toggle, onOpenEmployee)
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        placeholder = { Text("Имя, должность или email") },
        leadingIcon = { Icon(Icons.Outlined.Search, null) },
        trailingIcon = {
            if (value.isNotEmpty()) IconButton(onClick = { onChange("") }) { Icon(Icons.Outlined.Clear, "Очистить") }
        },
        singleLine = true,
        shape = MaterialTheme.shapes.extraLarge,
        colors = TextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            focusedIndicatorColor = MaterialTheme.colorScheme.primary,
            unfocusedIndicatorColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun EmployeeList(
    state: OrgState,
    data: OrgContent,
    padding: PaddingValues,
    onDepartment: (Int?) -> Unit,
    onOpen: (Int) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item { FilterChip(selected = state.departmentId == null, onClick = { onDepartment(null) }, label = { Text("Все") }) }
                items(data.departments, key = { it.id }) { d ->
                    FilterChip(selected = state.departmentId == d.id, onClick = { onDepartment(d.id) }, label = { Text(d.name) })
                }
            }
        }
        if (state.isGuest) {
            item {
                Row(
                    Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Outlined.Lock, null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        "Контакты коллег доступны после входа",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (data.groups.isEmpty()) {
            item {
                EmptyState(
                    Icons.Outlined.PersonSearch,
                    "Никого не нашли",
                    "Попробуйте другой запрос или снимите фильтр отдела",
                )
            }
        }
        data.groups.forEach { group ->
            stickyHeader(key = "h${group.department.id}") {
                Row(
                    Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(group.department.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.weight(1f))
                    Text(employeesLabel(group.employees.size), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(group.employees, key = { it.id }) { e ->
                EmployeeRow(
                    employee = e,
                    onClick = { onOpen(e.id) },
                    highlighted = e.id == state.myEmployeeId,
                    modifier = Modifier.animateItem(),
                )
            }
        }
    }
}

@Composable
private fun HierarchyList(
    state: OrgState,
    rows: List<TreeRow>,
    padding: PaddingValues,
    onToggle: (Int) -> Unit,
    onOpen: (Int) -> Unit,
) {
    if (state.query.isNotBlank()) {
        EmptyState(Icons.Outlined.Search, "Поиск работает в списке", "Очистите поиск, чтобы увидеть дерево подчинения")
        return
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = padding.calculateBottomPadding())) {
        items(rows, key = { it.employee.id }) { row ->
            Row(
                Modifier.fillMaxWidth().animateItem().padding(start = (row.depth * 20).dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Линия-ветка слева показывает уровень вложенности.
                if (row.depth > 0) {
                    Box(Modifier.padding(start = 12.dp).width(2.dp).size(2.dp, 40.dp).background(MaterialTheme.colorScheme.outlineVariant))
                }
                EmployeeRow(
                    employee = row.employee,
                    onClick = { onOpen(row.employee.id) },
                    highlighted = row.employee.id == state.myEmployeeId,
                    modifier = Modifier.weight(1f),
                    trailing = if (row.subordinatesCount > 0) {
                        {
                            Row(
                                Modifier.clickable { onToggle(row.employee.id) }.padding(4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Pill(
                                    row.subordinatesCount.toString(),
                                    MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Icon(
                                    if (row.expanded) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                                    contentDescription = if (row.expanded) "Свернуть" else "Показать подчинённых",
                                )
                            }
                        }
                    } else {
                        null
                    },
                )
            }
        }
    }
}
