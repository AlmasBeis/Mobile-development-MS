package kz.alfasoft.mycompany.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import androidx.compose.ui.platform.LocalContext
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BeachAccess
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.outlined.AccountCircle
import androidx.compose.material.icons.outlined.BeachAccess
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.School
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import kotlinx.coroutines.flow.StateFlow
import kz.alfasoft.mycompany.core.notifications.DeepLink
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.ui.components.FloatingTabBar
import kz.alfasoft.mycompany.ui.components.InitialsAvatar
import kz.alfasoft.mycompany.ui.components.LocalFloatingBarPadding
import kz.alfasoft.mycompany.ui.components.LocalSnackbar
import kz.alfasoft.mycompany.ui.components.OfflinePill
import kz.alfasoft.mycompany.ui.components.TabItem
import kz.alfasoft.mycompany.ui.components.floatingBarAreaHeight
import kz.alfasoft.mycompany.ui.components.rememberLocalNetworkAccess
import kz.alfasoft.mycompany.ui.navigation.AppNavHost
import kz.alfasoft.mycompany.ui.navigation.AppViewModel
import kz.alfasoft.mycompany.ui.navigation.CoursesRoute
import kz.alfasoft.mycompany.ui.navigation.HomeRoute
import kz.alfasoft.mycompany.ui.navigation.LeaveDetailRoute
import kz.alfasoft.mycompany.ui.navigation.LeaveRoute
import kz.alfasoft.mycompany.ui.navigation.LoginRoute
import kz.alfasoft.mycompany.ui.navigation.MyLearningRoute
import kz.alfasoft.mycompany.ui.navigation.NotificationsRoute
import kz.alfasoft.mycompany.ui.navigation.OrgRoute
import kz.alfasoft.mycompany.ui.navigation.ProfileRoute
import kz.alfasoft.mycompany.ui.navigation.WelcomeRoute

private enum class Tab(val route: Any) { HOME(HomeRoute), ORG(OrgRoute), COURSES(CoursesRoute), LEAVE(LeaveRoute), PROFILE(ProfileRoute) }

private fun NavDestination?.currentTab(): Tab? = Tab.entries.firstOrNull { tab -> this?.hasRoute(tab.route::class) == true }

/** Корень UI: навигация, островок, общий Snackbar, плашка «нет сети», разрешения и переходы из уведомлений. */
@Composable
fun AppRoot(deepLink: StateFlow<DeepLink?>, onDeepLinkHandled: () -> Unit) {
    val vm: AppViewModel = viewModel(factory = AppViewModelProvider.Factory)
    val shell by vm.state.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbar = remember { SnackbarHostState() }
    val backStack by navController.currentBackStackEntryAsState()
    val currentTab = backStack?.destination.currentTab()

    // Android 17: доступ к локальной сети (API на 10.0.2.2 / IP компьютера).
    rememberLocalNetworkAccess(onGranted = vm::onLocalNetworkGranted)

    val auth = shell.auth
    if (auth is AuthState.Loading) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val startDestination: Any = remember {
        if (auth is AuthState.Guest && !auth.onboarded) WelcomeRoute else HomeRoute
    }

    // Сессия закончилась на сервере: причина в Snackbar и экран входа.
    LaunchedEffect(Unit) {
        vm.sessionEnded.collect { reason ->
            navController.navigate(LoginRoute) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                launchSingleTop = true
            }
            snackbar.showSnackbar(reason.message)
        }
    }

    LaunchedEffect(Unit) { vm.messages.collect { snackbar.showSnackbar(it) } }

    // Переход из системного уведомления.
    val link by deepLink.collectAsStateWithLifecycle()
    LaunchedEffect(link, auth is AuthState.Authenticated) {
        val target = link ?: return@LaunchedEffect
        if (auth !is AuthState.Authenticated) return@LaunchedEffect
        when (target) {
            is DeepLink.LeaveRequest -> navController.navigate(LeaveDetailRoute(serverId = target.serverId))
            DeepLink.LeaveTab -> navController.navigateToTab(LeaveRoute)
            DeepLink.MyLearning -> navController.navigate(MyLearningRoute)
            DeepLink.Notifications -> navController.navigate(NotificationsRoute)
        }
        onDeepLinkHandled()
    }

    NotificationPermissionPrompt(
        show = auth is AuthState.Authenticated && !shell.notificationPermissionAsked,
        onAsked = vm::onNotificationPermissionAsked,
    )

    val user = (auth as? AuthState.Authenticated)?.user
    val tabs = Tab.entries.map { tab ->
        when (tab) {
            Tab.HOME -> TabItem("home", "Главная", Icons.Outlined.Home, Icons.Filled.Home, badge = shell.unreadNotifications)
            Tab.ORG -> TabItem("org", "Компания", Icons.Outlined.Groups, Icons.Filled.Groups)
            Tab.COURSES -> TabItem("courses", "Обучение", Icons.Outlined.School, Icons.Filled.School)
            Tab.LEAVE -> TabItem("leave", "Отпуск", Icons.Outlined.BeachAccess, Icons.Filled.BeachAccess, badge = shell.pendingSync)
            Tab.PROFILE -> TabItem(
                "profile", "Профиль", Icons.Outlined.AccountCircle,
                avatar = user?.let { u -> { selected -> InitialsAvatar(u.initials, u.employeeId ?: u.id, size = 26.dp, highlighted = selected) } },
            )
        }
    }

    val barArea = floatingBarAreaHeight()
    CompositionLocalProvider(
        LocalSnackbar provides snackbar,
        LocalFloatingBarPadding provides if (currentTab != null) barArea else 0.dp,
    ) {
        Box(Modifier.fillMaxSize()) {
            AppNavHost(navController = navController, startDestination = startDestination, onContinueAsGuest = vm::continueAsGuest)

            AnimatedVisibility(
                visible = currentTab != null,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter),
            ) {
                FloatingTabBar(
                    items = tabs,
                    selectedKey = currentTab?.let { tabs[it.ordinal].key },
                    onSelect = { item -> navController.navigateToTab(Tab.entries[tabs.indexOf(item)].route) },
                )
            }

            Column(
                Modifier
                    .align(Alignment.BottomCenter)
                    .then(
                        if (currentTab != null) Modifier.padding(bottom = barArea + 8.dp)
                        else Modifier.windowInsetsPadding(WindowInsets.navigationBars).padding(bottom = 8.dp),
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                SnackbarHost(snackbar)
            }

            // Плашка «Нет сети» — сверху, на вкладках (там над заголовком пусто): внизу она перекрывала бы FAB и островок.
            // Внутренние экраны предупреждают сами, например форма заявки.
            AnimatedVisibility(
                visible = !shell.online && currentTab != null,
                enter = fadeIn() + slideInVertically { -it },
                exit = fadeOut() + slideOutVertically { -it },
                modifier = Modifier.align(Alignment.TopCenter).windowInsetsPadding(WindowInsets.statusBars).padding(top = 8.dp),
            ) {
                OfflinePill(pending = shell.pendingSync)
            }
        }
    }
}

/** Переход на вкладку: одна копия в стеке, состояние вкладок сохраняется и восстанавливается. */
fun NavHostController.navigateToTab(route: Any) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}

/**
 * Android 13+: системный диалог разрешения на уведомления. Сначала объясняем, зачем оно нужно,
 * и спрашиваем один раз; отказ уважаем — включить можно позже в профиле.
 */
@Composable
private fun NotificationPermissionPrompt(show: Boolean, onAsked: () -> Unit) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        LaunchedEffect(show) { if (show) onAsked() }
        return
    }
    val context = LocalContext.current
    val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    // Разрешение уже есть (например, выдано в настройках) — спрашивать нечего.
    LaunchedEffect(show, granted) { if (show && granted) onAsked() }
    if (granted) return
    var dismissed by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onAsked() }
    if (show && !dismissed) {
        AlertDialog(
            onDismissRequest = { dismissed = true; onAsked() },
            icon = { Icon(Icons.Outlined.NotificationsActive, null) },
            title = { Text("Уведомления о заявках") },
            text = {
                Text(
                    "Сообщим, когда руководитель рассмотрит вашу заявку, когда подчинённый подаст новую " +
                        "и когда заявки, созданные без сети, будут отправлены.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    dismissed = true
                    launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Разрешить") }
            },
            dismissButton = { TextButton(onClick = { dismissed = true; onAsked() }) { Text("Не сейчас") } },
        )
    }
}
