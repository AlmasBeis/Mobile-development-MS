package kz.alfasoft.mycompany.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Вкладка островка. [avatar] заменяет иконку (аватар пользователя на вкладке «Профиль»). */
data class TabItem(
    val key: String,
    val label: String,
    val icon: ImageVector,
    val selectedIcon: ImageVector = icon,
    val badge: Int = 0,
    val avatar: (@Composable (selected: Boolean) -> Unit)? = null,
)

object FloatingTabBarDefaults {
    val Height = 68.dp
    val HorizontalMargin = 16.dp
    val BottomMargin = 12.dp
}

/**
 * Высота области, которую островок занимает снизу (сам островок, отступ и системная навигация).
 * Списки на вкладках добавляют её в contentPadding снизу: во время прокрутки контент проходит
 * под полупрозрачным островком, а в самом конце последний элемент стоит над ним и виден целиком.
 */
val LocalFloatingBarPadding = compositionLocalOf { 0.dp }

@Composable
fun floatingBarAreaHeight(): Dp {
    val navBar = with(LocalDensity.current) { WindowInsets.navigationBars.getBottom(this).toDp() }
    return FloatingTabBarDefaults.Height + FloatingTabBarDefaults.BottomMargin + navBar
}

/**
 * Нижняя навигация в виде плавающего «островка»: скруглённая капсула с отступами от краёв,
 * полупрозрачный фон и тень. Выбранная вкладка подсвечена «таблеткой», которая плавно переезжает.
 */
@Composable
fun FloatingTabBar(
    items: List<TabItem>,
    selectedKey: String?,
    onSelect: (TabItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val selectedIndex = items.indexOfFirst { it.key == selectedKey }
    Surface(
        modifier = modifier
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(
                start = FloatingTabBarDefaults.HorizontalMargin,
                end = FloatingTabBarDefaults.HorizontalMargin,
                bottom = FloatingTabBarDefaults.BottomMargin,
            )
            .fillMaxWidth()
            .height(FloatingTabBarDefaults.Height)
            .shadow(elevation = 16.dp, shape = CircleShape, clip = false),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f),
        tonalElevation = 3.dp,
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(6.dp)) {
            val itemWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = itemWidth * selectedIndex.coerceAtLeast(0),
                animationSpec = spring(dampingRatio = Spring.DampingRatioLowBouncy, stiffness = Spring.StiffnessMediumLow),
                label = "tabIndicator",
            )
            if (selectedIndex >= 0) {
                Box(
                    Modifier
                        .offset(x = indicatorOffset)
                        .width(itemWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                )
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    TabCell(
                        item = item,
                        selected = index == selectedIndex,
                        onClick = { onSelect(item) },
                        modifier = Modifier.width(itemWidth).fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun TabCell(item: TabItem, selected: Boolean, onClick: () -> Unit, modifier: Modifier) {
    val color by animateColorAsState(
        if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tabColor",
    )
    Column(
        modifier = modifier
            .clip(CircleShape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = androidx.compose.material3.ripple(bounded = true),
                role = Role.Tab,
                onClick = onClick,
            )
            .semantics {
                this.selected = selected
                contentDescription = item.label + if (item.badge > 0) ", ${item.badge} новых" else ""
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        BadgedBox(badge = { if (item.badge > 0) Badge { Text(if (item.badge > 99) "99+" else item.badge.toString()) } }) {
            val avatar = item.avatar
            if (avatar != null) {
                Box(Modifier.size(26.dp), contentAlignment = Alignment.Center) { avatar(selected) }
            } else {
                Icon(
                    if (selected) item.selectedIcon else item.icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(24.dp),
                )
            }
        }
        Text(
            item.label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
