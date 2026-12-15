package kz.alfasoft.mycompany.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Healing
import androidx.compose.material.icons.outlined.MoneyOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kz.alfasoft.mycompany.domain.model.LeaveBalance
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.domain.model.LedgerEntry

fun leaveTypeIcon(type: LeaveType): ImageVector = when (type) {
    LeaveType.VACATION -> Icons.Outlined.BeachAccess
    LeaveType.SICK -> Icons.Outlined.Healing
    LeaveType.UNPAID -> Icons.Outlined.MoneyOff
}

/** Баланс отпуска: кольцо «доступно из начисленного» и три цифры. */
@Composable
fun BalanceCard(balance: LeaveBalance, modifier: Modifier = Modifier) {
    val fraction = if (balance.accrued > 0) balance.available.toFloat() / balance.accrued else 0f
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(800), label = "balance")
    val track = MaterialTheme.colorScheme.surfaceContainerHighest
    val progress = MaterialTheme.colorScheme.primary
    SectionCard(modifier = modifier, containerColor = MaterialTheme.colorScheme.primaryContainer) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Box(Modifier.size(104.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.size(104.dp)) {
                    val stroke = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round)
                    drawArc(track, -90f, 360f, false, style = stroke)
                    drawArc(progress, -90f, 360f * animated, false, style = stroke)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(balance.available.toString(), style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                    Text(pluralRu(balance.available, "день", "дня", "дней"), style = MaterialTheme.typography.labelMedium)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Доступно в ${balance.year}", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                BalanceLine("Начислено", balance.accrued)
                BalanceLine("Использовано", balance.used)
                BalanceLine("На согласовании", balance.reserved)
            }
        }
    }
}

@Composable
private fun BalanceLine(label: String, value: Int) {
    Row {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
        Text(value.toString(), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
fun LeaveRequestCard(request: LeaveRequest, onClick: () -> Unit, modifier: Modifier = Modifier, showEmployee: Boolean = false) {
    SectionCard(modifier = modifier, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showEmployee) {
                InitialsAvatar(
                    request.employeeName.split(" ").let { p -> (p.getOrNull(0)?.take(1) ?: "") + (p.getOrNull(1)?.take(1) ?: "") },
                    request.employeeId,
                    size = 40.dp,
                )
            } else {
                Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.secondaryContainer) {
                    Icon(leaveTypeIcon(request.type), null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.padding(10.dp).size(22.dp))
                }
            }
            Column(Modifier.weight(1f)) {
                Text(
                    if (showEmployee) request.employeeName else formatPeriod(request.startDate, request.endDate),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    if (showEmployee) "${formatPeriod(request.startDate, request.endDate)} · ${daysLabel(request.days)}"
                    else "${leaveTypeLabel(request.type)} · ${daysLabel(request.days)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusChip(request.status)
            SyncChip(request.syncState)
            if (showEmployee) Pill(leaveTypeLabel(request.type), MaterialTheme.colorScheme.surfaceContainerHighest, MaterialTheme.colorScheme.onSurfaceVariant)
        }
        request.syncError?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
fun LedgerRow(entry: LedgerEntry, modifier: Modifier = Modifier) {
    val positive = entry.days > 0
    val color: Color = if (positive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.error
    Row(
        modifier.fillMaxWidth().padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(entry.title, style = MaterialTheme.typography.bodyLarge)
            Text(formatDate(entry.date), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(horizontalAlignment = Alignment.End) {
            Text((if (positive) "+" else "−") + kotlin.math.abs(entry.days), style = MaterialTheme.typography.titleMedium, color = color)
            Text("остаток ${entry.balanceAfter}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
