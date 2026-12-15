package kz.alfasoft.mycompany.ui.navigation

import kotlinx.serialization.Serializable

// Типобезопасные маршруты Navigation Compose.

@Serializable data object WelcomeRoute
@Serializable data object LoginRoute
@Serializable data object SignUpRoute

// Вкладки островка.
@Serializable data object HomeRoute
@Serializable data object OrgRoute
@Serializable data object CoursesRoute
@Serializable data object LeaveRoute
@Serializable data object ProfileRoute

@Serializable data class EmployeeRoute(val id: Int)
@Serializable data class CourseRoute(val id: Int)
@Serializable data object MyLearningRoute
@Serializable data class LeaveFormRoute(val localId: String? = null)
@Serializable data class LeaveDetailRoute(val localId: String? = null, val serverId: Int? = null)
@Serializable data object ApprovalsRoute
@Serializable data object NotificationsRoute
@Serializable data object EditAccountRoute
@Serializable data object ChangePasswordRoute
