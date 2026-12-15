package kz.alfasoft.mycompany.ui.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import kz.alfasoft.mycompany.ui.approvals.ApprovalsScreen
import kz.alfasoft.mycompany.ui.auth.LoginScreen
import kz.alfasoft.mycompany.ui.auth.SignUpScreen
import kz.alfasoft.mycompany.ui.auth.WelcomeScreen
import kz.alfasoft.mycompany.ui.courses.CourseDetailScreen
import kz.alfasoft.mycompany.ui.courses.CoursesScreen
import kz.alfasoft.mycompany.ui.courses.MyLearningScreen
import kz.alfasoft.mycompany.ui.home.HomeScreen
import kz.alfasoft.mycompany.ui.leave.LeaveDetailScreen
import kz.alfasoft.mycompany.ui.leave.LeaveFormScreen
import kz.alfasoft.mycompany.ui.leave.LeaveScreen
import kz.alfasoft.mycompany.ui.navigateToTab
import kz.alfasoft.mycompany.ui.notifications.NotificationsScreen
import kz.alfasoft.mycompany.ui.org.EmployeeDetailScreen
import kz.alfasoft.mycompany.ui.org.OrgScreen
import kz.alfasoft.mycompany.ui.profile.ChangePasswordScreen
import kz.alfasoft.mycompany.ui.profile.EditAccountScreen
import kz.alfasoft.mycompany.ui.profile.ProfileScreen

private val tabRoutes = listOf(HomeRoute::class, OrgRoute::class, CoursesRoute::class, LeaveRoute::class, ProfileRoute::class)

private fun AnimatedContentTransitionScope<*>.isTabSwitch(): Boolean {
    val from = (initialState as? androidx.navigation.NavBackStackEntry)?.destination
    val to = (targetState as? androidx.navigation.NavBackStackEntry)?.destination
    return tabRoutes.any { from?.hasRoute(it) == true } && tabRoutes.any { to?.hasRoute(it) == true }
}

/** После входа или регистрации возвращаемся туда, откуда пришли (например, на закрытую вкладку). */
private fun NavHostController.finishAuth() {
    popBackStack(SignUpRoute, inclusive = true)
    popBackStack(LoginRoute, inclusive = true)
    val current = currentBackStackEntry?.destination
    if (current == null || current.hasRoute(WelcomeRoute::class)) {
        navigate(HomeRoute) { popUpTo(graph.id) { inclusive = true } }
    }
}

private fun NavHostController.openLogin() = navigate(LoginRoute) { launchSingleTop = true }
private fun NavHostController.openSignUp() = navigate(SignUpRoute) { launchSingleTop = true }

@Composable
fun AppNavHost(navController: NavHostController, startDestination: Any, onContinueAsGuest: () -> Unit) {
    NavHost(
        navController = navController,
        startDestination = startDestination,
        // Вкладки меняются плавным затуханием, детальные экраны въезжают сбоку.
        enterTransition = {
            if (isTabSwitch()) fadeIn(tween(220))
            else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300)) + fadeIn(tween(300))
        },
        exitTransition = {
            if (isTabSwitch()) fadeOut(tween(180))
            else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.Start, tween(300), targetOffset = { it / 4 }) + fadeOut(tween(300))
        },
        popEnterTransition = {
            if (isTabSwitch()) fadeIn(tween(220))
            else slideIntoContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300), initialOffset = { it / 4 }) + fadeIn(tween(300))
        },
        popExitTransition = {
            if (isTabSwitch()) fadeOut(tween(180))
            else slideOutOfContainer(AnimatedContentTransitionScope.SlideDirection.End, tween(300)) + fadeOut(tween(300))
        },
    ) {
        composable<WelcomeRoute> {
            WelcomeScreen(
                onLogin = navController::openLogin,
                onSignUp = navController::openSignUp,
                onGuest = {
                    onContinueAsGuest()
                    navController.navigate(HomeRoute) { popUpTo(WelcomeRoute) { inclusive = true } }
                },
            )
        }
        composable<LoginRoute> {
            LoginScreen(
                onBack = { navController.popBackStack() },
                onSuccess = navController::finishAuth,
                onSignUp = {
                    navController.navigate(SignUpRoute) { popUpTo(LoginRoute) { inclusive = true } }
                },
            )
        }
        composable<SignUpRoute> {
            SignUpScreen(
                onBack = { navController.popBackStack() },
                onSuccess = navController::finishAuth,
                onLogin = {
                    navController.navigate(LoginRoute) { popUpTo(SignUpRoute) { inclusive = true } }
                },
            )
        }

        composable<HomeRoute> {
            HomeScreen(
                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                onOpenApprovals = { navController.navigate(ApprovalsRoute) },
                onNewLeave = { navController.navigate(LeaveFormRoute()) },
                onOpenLeaveTab = { navController.navigateToTab(LeaveRoute) },
                onOpenOrg = { navController.navigateToTab(OrgRoute) },
                onOpenCourses = { navController.navigateToTab(CoursesRoute) },
                onOpenMyLearning = { navController.navigate(MyLearningRoute) },
                onLogin = navController::openLogin,
                onSignUp = navController::openSignUp,
            )
        }
        composable<OrgRoute> {
            OrgScreen(onOpenEmployee = { navController.navigate(EmployeeRoute(it)) })
        }
        composable<CoursesRoute> {
            CoursesScreen(
                onOpenCourse = { navController.navigate(CourseRoute(it)) },
                onOpenMyLearning = { navController.navigate(MyLearningRoute) },
                onLogin = navController::openLogin,
            )
        }
        composable<LeaveRoute> {
            LeaveScreen(
                onNew = { navController.navigate(LeaveFormRoute()) },
                onOpen = { navController.navigate(LeaveDetailRoute(localId = it)) },
                onOpenApprovals = { navController.navigate(ApprovalsRoute) },
                onLogin = navController::openLogin,
                onSignUp = navController::openSignUp,
            )
        }
        composable<ProfileRoute> {
            ProfileScreen(
                onLogin = navController::openLogin,
                onSignUp = navController::openSignUp,
                onEditAccount = { navController.navigate(EditAccountRoute) },
                onChangePassword = { navController.navigate(ChangePasswordRoute) },
                onOpenEmployee = { navController.navigate(EmployeeRoute(it)) },
                onOpenNotifications = { navController.navigate(NotificationsRoute) },
                onOpenMyLearning = { navController.navigate(MyLearningRoute) },
            )
        }

        composable<EmployeeRoute> {
            EmployeeDetailScreen(
                onBack = { navController.popBackStack() },
                onOpenEmployee = { navController.navigate(EmployeeRoute(it)) },
                onLogin = navController::openLogin,
            )
        }
        composable<CourseRoute> {
            CourseDetailScreen(onBack = { navController.popBackStack() }, onLogin = navController::openLogin)
        }
        composable<MyLearningRoute> {
            MyLearningScreen(
                onBack = { navController.popBackStack() },
                onOpenCourse = { navController.navigate(CourseRoute(it)) },
                onOpenCatalog = { navController.navigateToTab(CoursesRoute) },
            )
        }
        composable<LeaveFormRoute> {
            LeaveFormScreen(onBack = { navController.popBackStack() }, onSaved = { navController.popBackStack() })
        }
        composable<LeaveDetailRoute> {
            LeaveDetailScreen(
                onBack = { navController.popBackStack() },
                onEdit = { navController.navigate(LeaveFormRoute(localId = it)) },
            )
        }
        composable<ApprovalsRoute> {
            ApprovalsScreen(
                onBack = { navController.popBackStack() },
                onOpen = { navController.navigate(LeaveDetailRoute(localId = it)) },
            )
        }
        composable<NotificationsRoute> {
            NotificationsScreen(
                onBack = { navController.popBackStack() },
                onOpenLeave = { navController.navigate(LeaveDetailRoute(serverId = it)) },
                onOpenLearning = { navController.navigate(MyLearningRoute) },
            )
        }
        composable<EditAccountRoute> { EditAccountScreen(onBack = { navController.popBackStack() }) }
        composable<ChangePasswordRoute> { ChangePasswordScreen(onBack = { navController.popBackStack() }) }
    }
}
