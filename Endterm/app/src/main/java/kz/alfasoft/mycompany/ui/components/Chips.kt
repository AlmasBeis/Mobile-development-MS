package kz.alfasoft.mycompany.ui.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.SyncState

@Composable
fun Pill(
    text: String,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    Surface(modifier = modifier, shape = CircleShape, color = container, contentColor = content) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            if (icon != null) Icon(icon, null, modifier = Modifier.padding(end = 4.dp).size(14.dp))
            Text(text, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
fun StatusChip(status: LeaveStatus, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    when (status) {
        LeaveStatus.PENDING -> Pill("На согласовании", s.tertiaryContainer, s.onTertiaryContainer, modifier)
        LeaveStatus.APPROVED -> Pill("Согласовано", s.secondaryContainer, s.onSecondaryContainer, modifier)
        LeaveStatus.REJECTED -> Pill("Отклонено", s.errorContainer, s.onErrorContainer, modifier)
        LeaveStatus.CANCELLED -> Pill("Отменено", s.surfaceContainerHighest, s.onSurfaceVariant, modifier)
    }
}

/** Отметка офлайн-очереди: «Ждёт отправки» или «Не отправлено». Для синхронизированных ничего не рисует. */
@Composable
fun SyncChip(state: SyncState, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    when {
        state.isPending -> Pill("Ждёт отправки", s.primaryContainer, s.onPrimaryContainer, modifier, Icons.Outlined.CloudUpload)
        state == SyncState.FAILED -> Pill("Не отправлено", s.errorContainer, s.onErrorContainer, modifier, Icons.Outlined.ErrorOutline)
        else -> Unit
    }
}

@Composable
fun EnrollmentChip(status: EnrollmentStatus, modifier: Modifier = Modifier) {
    val s = MaterialTheme.colorScheme
    when (status) {
        EnrollmentStatus.ENROLLED -> Pill("В процессе", s.tertiaryContainer, s.onTertiaryContainer, modifier)
        EnrollmentStatus.COMPLETED -> Pill("Пройден", s.secondaryContainer, s.onSecondaryContainer, modifier)
        EnrollmentStatus.DROPPED -> Pill("Отменён", s.surfaceContainerHighest, s.onSurfaceVariant, modifier)
    }
}
