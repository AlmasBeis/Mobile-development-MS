package kz.alfasoft.mycompany.domain.model

import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

// Доменные модели: то, с чем работают ViewModel и UI. Не зависят ни от Retrofit, ни от Room.

enum class Role { ADMIN, EMPLOYEE }

data class EmployeeBrief(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val position: String,
    val departmentId: Int,
    val departmentName: String,
) {
    val displayName: String get() = "$firstName $lastName"
    val initials: String get() = initialsOf(firstName, lastName)
}

data class User(
    val id: Int,
    val username: String,
    val email: String,
    val role: Role,
    val employee: EmployeeBrief?,
    val isManager: Boolean,
    val createdAt: Instant?,
) {
    val employeeId: Int? get() = employee?.id
    val hasEmployeeCard: Boolean get() = employee != null
    val canReview: Boolean get() = isManager || role == Role.ADMIN
    val displayName: String get() = employee?.displayName ?: username
    val initials: String get() = employee?.initials ?: username.take(2).uppercase()
}

data class Department(
    val id: Int,
    val name: String,
    val description: String,
    val parentId: Int?,
    val employeesCount: Int,
)

data class Employee(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val position: String,
    /** null для гостя: сервер не отдаёт контакты без входа. */
    val email: String?,
    val phone: String?,
    val hireDate: LocalDate,
    val departmentId: Int,
    val departmentName: String,
    val managerId: Int?,
    val managerName: String?,
    val subordinatesCount: Int,
) {
    val fullName: String get() = listOfNotNull(lastName, firstName, middleName).joinToString(" ")
    val displayName: String get() = "$firstName $lastName"
    val initials: String get() = initialsOf(firstName, lastName)
}

fun initialsOf(firstName: String, lastName: String): String =
    "${lastName.firstOrNull() ?: ""}${firstName.firstOrNull() ?: ""}".uppercase()

data class EmployeeProfile(
    val employee: Employee,
    val manager: Employee?,
    val subordinates: List<Employee>,
    val colleagues: List<Employee>,
)

enum class EnrollmentStatus { ENROLLED, COMPLETED, DROPPED }

data class MyEnrollment(val id: Int, val status: EnrollmentStatus, val score: Int?)

data class Course(
    val id: Int,
    val title: String,
    val description: String,
    val category: String,
    val hours: Int,
    val enrolledCount: Int,
    val completedCount: Int,
    val avgScore: Double?,
    val myEnrollment: MyEnrollment?,
)

data class Enrollment(
    val id: Int,
    val courseId: Int,
    val courseTitle: String,
    val courseCategory: String,
    val courseHours: Int,
    val status: EnrollmentStatus,
    val score: Int?,
    val updatedAt: Instant,
)

enum class LeaveType { VACATION, SICK, UNPAID }

enum class LeaveStatus { PENDING, APPROVED, REJECTED, CANCELLED }

/** Состояние синхронизации локальной копии заявки с сервером (офлайн-очередь). */
enum class SyncState {
    SYNCED,
    PENDING_CREATE,
    PENDING_UPDATE,
    PENDING_CANCEL,
    /** Сервер отклонил изменение (пересечение дат, нехватка дней…): нужно поправить или удалить. */
    FAILED;

    val isPending: Boolean get() = this == PENDING_CREATE || this == PENDING_UPDATE || this == PENDING_CANCEL
}

data class LeaveRequest(
    /** Локальный ключ: clientId (UUID), созданный на устройстве, или «srv-<id>» для заявок с сервера. */
    val localId: String,
    val serverId: Int?,
    val employeeId: Int,
    val employeeName: String,
    val employeePosition: String,
    val type: LeaveType,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val reason: String,
    val status: LeaveStatus,
    val reviewerUsername: String?,
    val reviewComment: String?,
    val reviewedAt: Instant?,
    val createdAt: Instant,
    val syncState: SyncState,
    val syncError: String?,
    /** Какая операция не прошла, если syncState = FAILED. */
    val failedOperation: SyncState?,
) {
    val days: Int get() = (ChronoUnit.DAYS.between(startDate, endDate) + 1).toInt()

    /** Отменить можно заявку на рассмотрении или согласованный отпуск, который ещё не начался. */
    fun isCancellable(today: LocalDate): Boolean =
        status == LeaveStatus.PENDING || (status == LeaveStatus.APPROVED && startDate.isAfter(today))

    val isEditable: Boolean get() = status == LeaveStatus.PENDING && syncState != SyncState.PENDING_CANCEL
}

enum class LedgerType { ACCRUAL, USAGE }

data class LedgerEntry(
    val date: LocalDate,
    val type: LedgerType,
    val days: Int,
    val title: String,
    val requestId: Int?,
    val balanceAfter: Int,
)

data class LeaveBalance(
    val year: Int,
    val annualDays: Int,
    val accrued: Int,
    val used: Int,
    val reserved: Int,
    val available: Int,
    val entries: List<LedgerEntry>,
)

enum class NotificationType {
    LEAVE_SUBMITTED, LEAVE_UPDATED, LEAVE_APPROVED, LEAVE_REJECTED, LEAVE_CANCELLED, ENROLLMENT_UPDATED, UNKNOWN,
}

data class AppNotification(
    val id: Int,
    val type: NotificationType,
    val title: String,
    val body: String,
    val entityType: String?,
    val entityId: Int?,
    val isRead: Boolean,
    val createdAt: Instant,
)

data class CompanyStats(val employees: Int, val departments: Int, val publishedCourses: Int, val onLeaveToday: Int)

data class NextLeave(val type: LeaveType, val startDate: LocalDate, val endDate: LocalDate)

data class MyStats(
    val coursesInProgress: Int,
    val coursesCompleted: Int,
    val leavePending: Int,
    val vacationDaysThisYear: Int,
    val nextLeave: NextLeave?,
)

data class Dashboard(val company: CompanyStats, val me: MyStats?, val pendingReviews: Int?)
