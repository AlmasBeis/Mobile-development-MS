package kz.alfasoft.mycompany.ui.org

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kz.alfasoft.mycompany.domain.StaffRow
import kz.alfasoft.mycompany.ui.components.StaffAvatar

/** Дерево подчинения по `managerId` из API. Раскрытые узлы хранит экран. */
@Composable
fun HierarchyTree(
    rows: List<StaffRow>,
    currentStaffId: Int?,
    onToggle: (Int) -> Unit,
    onExpandAll: () -> Unit,
    onCollapseAll: () -> Unit,
    onOpenStaff: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        Row(Modifier.padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = onExpandAll) { Text("Развернуть всё") }
            TextButton(onClick = onCollapseAll) { Text("Свернуть всё") }
        }
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 8.dp, end = 8.dp, bottom = 16.dp)) {
            items(rows, key = { it.member.id }) { row ->
                TreeRow(
                    row = row,
                    highlighted = row.member.id == currentStaffId,
                    onToggle = { onToggle(row.member.id) },
                    onOpen = { onOpenStaff(row.member.id) },
                )
            }
        }
    }
}

@Composable
private fun TreeRow(row: StaffRow, highlighted: Boolean, onToggle: () -> Unit, onOpen: () -> Unit) {
    val background = if (highlighted) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(background, MaterialTheme.shapes.small)
            .clickable(onClick = onOpen)
            .padding(start = (row.depth * 20).dp, top = 2.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (row.subordinatesCount > 0) {
            IconButton(onClick = onToggle, modifier = Modifier.size(40.dp)) {
                Icon(
                    imageVector = if (row.expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = if (row.expanded) "Свернуть" else "Развернуть",
                )
            }
        } else {
            Box(Modifier.size(40.dp))
        }
        StaffAvatar(row.member, size = 40.dp)
        Column(Modifier.weight(1f).padding(start = 12.dp, end = 8.dp)) {
            Text(row.member.displayName, style = MaterialTheme.typography.titleMedium)
            Text(
                row.member.position,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (row.subordinatesCount > 0) {
                Text(
                    "подчинённых: ${row.subordinatesCount}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
