package kz.alfasoft.mycompany.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Кружок с инициалами. [seed] выбирает цвет, чтобы у одного человека он был всегда одинаковым. */
@Composable
fun InitialsAvatar(
    initials: String,
    seed: Int,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    highlighted: Boolean = false,
) {
    val scheme = MaterialTheme.colorScheme
    val palette = listOf(
        listOf(Color(0xFF5B7CFA), Color(0xFF3A4FD0)),
        listOf(Color(0xFF26A69A), Color(0xFF00796B)),
        listOf(Color(0xFFFFA25F), Color(0xFFE5672E)),
        listOf(Color(0xFFAB7BF0), Color(0xFF7A4CC8)),
        listOf(Color(0xFFEF6F8E), Color(0xFFC6416A)),
        listOf(Color(0xFF4FB3E8), Color(0xFF1C82BD)),
    )
    val colors = palette[Math.floorMod(seed, palette.size)]
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.linearGradient(colors))
            .then(if (highlighted) Modifier.border(2.dp, scheme.primary, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = initials,
            color = Color.White,
            fontWeight = FontWeight.SemiBold,
            fontSize = (size.value * 0.38f).sp,
        )
    }
}
