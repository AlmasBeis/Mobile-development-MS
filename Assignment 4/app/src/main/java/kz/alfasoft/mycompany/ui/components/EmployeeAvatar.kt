package kz.alfasoft.mycompany.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kz.alfasoft.mycompany.data.model.Employee
import kz.alfasoft.mycompany.data.model.StaffMember

@Composable
fun EmployeeAvatar(employee: Employee, modifier: Modifier = Modifier, size: Dp = 48.dp) =
    InitialsAvatar(employee.initials, employee.id.sumOf { it.code }, modifier, size)

@Composable
fun StaffAvatar(member: StaffMember, modifier: Modifier = Modifier, size: Dp = 48.dp) =
    InitialsAvatar(member.initials, member.id, modifier, size)

/** Кружок с инициалами; [seed] выбирает цвет, чтобы у одного человека он был всегда одинаковый. */
@Composable
fun InitialsAvatar(initials: String, seed: Int, modifier: Modifier = Modifier, size: Dp = 48.dp) {
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(
        scheme.primaryContainer to scheme.onPrimaryContainer,
        scheme.secondaryContainer to scheme.onSecondaryContainer,
        scheme.tertiaryContainer to scheme.onTertiaryContainer,
    )
    val (container, content) = palette[Math.floorMod(seed, palette.size)]
    Box(
        modifier = modifier.size(size).clip(CircleShape).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = content,
            style = MaterialTheme.typography.labelLarge,
            fontSize = (size.value * 0.36f).sp,
        )
    }
}
