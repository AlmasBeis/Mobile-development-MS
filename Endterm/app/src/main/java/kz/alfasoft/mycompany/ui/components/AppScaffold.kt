package kz.alfasoft.mycompany.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Общий SnackbarHost приложения: он стоит над островком, поэтому сообщения не перекрываются навигацией. */
val LocalSnackbar = staticCompositionLocalOf { SnackbarHostState() }

/**
 * Каркас экрана.
 * - Вкладка ([onBack] = null): крупный заголовок, сворачивающийся при прокрутке; снизу контент получает
 *   отступ под островок ([LocalFloatingBarPadding]).
 * - Детальный экран: компактная панель со стрелкой «назад».
 * Если задан [onRefresh], контент можно обновить жестом pull-to-refresh.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    refreshing: Boolean = false,
    onRefresh: (() -> Unit)? = null,
    content: @Composable (PaddingValues) -> Unit,
) {
    val isTab = onBack == null
    val scrollBehavior = if (isTab) {
        TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    } else {
        TopAppBarDefaults.pinnedScrollBehavior()
    }
    val barPadding = LocalFloatingBarPadding.current
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        contentWindowInsets = if (isTab) {
            WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
        } else {
            // Клавиатуру учитывают сами формы (imePadding), иначе отступ получится двойным.
            WindowInsets.safeDrawing.exclude(WindowInsets.ime)
        },
        topBar = {
            val colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            )
            if (isTab) {
                LargeTopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                    colors = colors,
                )
            } else {
                TopAppBar(
                    title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    navigationIcon = {
                        IconButton(onClick = onBack!!) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад") }
                    },
                    actions = actions,
                    scrollBehavior = scrollBehavior,
                    colors = colors,
                )
            }
        },
        floatingActionButton = {
            Box(Modifier.padding(bottom = if (isTab) barPadding else 0.dp)) { floatingActionButton() }
        },
    ) { inner ->
        val direction = LocalLayoutDirection.current
        val padding = PaddingValues(
            start = inner.calculateStartPadding(direction),
            end = inner.calculateEndPadding(direction),
            top = inner.calculateTopPadding(),
            bottom = if (isTab) barPadding + 16.dp else inner.calculateBottomPadding() + 16.dp,
        )
        if (onRefresh != null) {
            PullToRefreshBox(
                isRefreshing = refreshing,
                onRefresh = onRefresh,
                modifier = Modifier.fillMaxSize().padding(top = inner.calculateTopPadding()),
            ) {
                content(PaddingValues(start = padding.calculateStartPadding(direction), end = padding.calculateEndPadding(direction), bottom = padding.calculateBottomPadding()))
            }
        } else {
            content(padding)
        }
    }
}
