package kz.alfasoft.mycompany.data.remote.dto

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

// DTO повторяют JSON API (Web Dev/Endterm, см. API.md). Даты приходят строками и разбираются в мапперах.

@Serializable
data class PageDto<T>(
    val items: List<T>,
    val total: Int = 0,
    val page: Int = 1,
    val limit: Int = 0,
    val pages: Int = 1,
)

@Serializable
data class ItemsDto<T>(val items: List<T>)

@Serializable
data class ApiErrorResponse(val error: ApiErrorBody)

@Serializable
data class ApiErrorBody(val code: String, val message: String, val details: JsonObject? = null)

// ---------- Auth ----------

@Serializable
data class LoginRequest(val login: String, val password: String)

@Serializable
data class SignupRequest(val username: String, val email: String, val password: String)

@Serializable
data class AuthResponse(val token: String, val user: UserDto)

@Serializable
data class EmployeeBriefDto(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String? = null,
    val position: String,
    val departmentId: Int,
    val departmentName: String,
)

@Serializable
data class UserDto(
    val id: Int,
    val username: String,
    val email: String,
    val role: String,
    val status: String,
    val employeeId: Int? = null,
    val employee: EmployeeBriefDto? = null,
    val isManager: Boolean = false,
    val createdAt: String? = null,
)

@Serializable
data class ProfileUpdateRequest(val username: String, val email: String)

@Serializable
data class PasswordChangeRequest(val currentPassword: String, val newPassword: String)

// ---------- Оргструктура ----------

@Serializable
data class DepartmentDto(
    val id: Int,
    val name: String,
    val description: String = "",
    val parentId: Int? = null,
    val employeesCount: Int = 0,
    val children: List<DepartmentDto> = emptyList(),
)

@Serializable
data class EmployeeDto(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String? = null,
    val position: String,
    val email: String? = null,
    val phone: String? = null,
    val hireDate: String,
    val departmentId: Int,
    val departmentName: String,
    val managerId: Int? = null,
    val managerName: String? = null,
    val subordinatesCount: Int = 0,
)

// ---------- Курсы ----------

@Serializable
data class MyEnrollmentDto(val id: Int, val status: String, val score: Int? = null)

@Serializable
data class CourseDto(
    val id: Int,
    val title: String,
    val description: String = "",
    val category: String,
    val hours: Int,
    val isPublished: Boolean = true,
    val enrolledCount: Int = 0,
    val completedCount: Int = 0,
    val avgScore: Double? = null,
    val myEnrollment: MyEnrollmentDto? = null,
)

@Serializable
data class EnrollmentDto(
    val id: Int,
    val employeeId: Int,
    val courseId: Int,
    val status: String,
    val score: Int? = null,
    val updatedAt: String,
    val courseTitle: String,
    val courseCategory: String,
    val courseHours: Int,
)

@Serializable
data class EnrollmentStatusRequest(val status: String)

// ---------- Отпуск ----------

@Serializable
data class LeaveRequestDto(
    val id: Int,
    val employeeId: Int,
    val employeeName: String,
    val employeePosition: String = "",
    val managerId: Int? = null,
    val type: String,
    val startDate: String,
    val endDate: String,
    val days: Int,
    val reason: String = "",
    val status: String,
    val reviewerUsername: String? = null,
    val reviewComment: String? = null,
    val reviewedAt: String? = null,
    val createdAt: String,
    val updatedAt: String,
    val clientId: String? = null,
)

@Serializable
data class LeaveRequestBody(
    val type: String,
    val startDate: String,
    val endDate: String,
    val reason: String,
    val clientId: String? = null,
)

@Serializable
data class LeaveReviewBody(val status: String, val comment: String)

@Serializable
data class LedgerEntryDto(
    val date: String,
    val type: String,
    val days: Int,
    val title: String,
    val requestId: Int? = null,
    val balanceAfter: Int,
)

@Serializable
data class LeaveBalanceDto(
    val year: Int,
    val annualDays: Int,
    val accrued: Int,
    val used: Int,
    val reserved: Int,
    val available: Int,
    val entries: List<LedgerEntryDto>,
)

// ---------- Уведомления ----------

@Serializable
data class NotificationDto(
    val id: Int,
    val type: String,
    val title: String,
    val body: String = "",
    val entityType: String? = null,
    val entityId: Int? = null,
    val readAt: String? = null,
    val createdAt: String,
)

@Serializable
data class NotificationsPageDto(
    val items: List<NotificationDto>,
    val total: Int = 0,
    val unread: Int = 0,
)

// ---------- Dashboard ----------

@Serializable
data class CompanyStatsDto(val employees: Int, val departments: Int, val publishedCourses: Int, val onLeaveToday: Int)

@Serializable
data class NextLeaveDto(val id: Int, val type: String, val startDate: String, val endDate: String)

@Serializable
data class MyStatsDto(
    val coursesInProgress: Int,
    val coursesCompleted: Int,
    val leavePending: Int,
    val vacationDaysThisYear: Int,
    val nextLeave: NextLeaveDto? = null,
)

@Serializable
data class DashboardDto(val company: CompanyStatsDto, val me: MyStatsDto? = null, val pendingReviews: Int? = null)

// ---------- WebSocket ----------

@Serializable
data class RealtimeEnvelope(val type: String, val data: kotlinx.serialization.json.JsonElement? = null)
