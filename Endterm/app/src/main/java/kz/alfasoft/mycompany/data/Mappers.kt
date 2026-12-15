package kz.alfasoft.mycompany.data

import kz.alfasoft.mycompany.data.local.entity.CourseEntity
import kz.alfasoft.mycompany.data.local.entity.CourseWithEnrollment
import kz.alfasoft.mycompany.data.local.entity.DashboardEntity
import kz.alfasoft.mycompany.data.local.entity.DepartmentEntity
import kz.alfasoft.mycompany.data.local.entity.EmployeeBriefColumns
import kz.alfasoft.mycompany.data.local.entity.EmployeeEntity
import kz.alfasoft.mycompany.data.local.entity.EnrollmentEntity
import kz.alfasoft.mycompany.data.local.entity.EnrollmentWithCourse
import kz.alfasoft.mycompany.data.local.entity.LeaveBalanceEntity
import kz.alfasoft.mycompany.data.local.entity.LeaveRequestEntity
import kz.alfasoft.mycompany.data.local.entity.LedgerEntryEntity
import kz.alfasoft.mycompany.data.local.entity.NotificationEntity
import kz.alfasoft.mycompany.data.local.entity.ProfileEntity
import kz.alfasoft.mycompany.data.remote.dto.CourseDto
import kz.alfasoft.mycompany.data.remote.dto.DashboardDto
import kz.alfasoft.mycompany.data.remote.dto.DepartmentDto
import kz.alfasoft.mycompany.data.remote.dto.EmployeeDto
import kz.alfasoft.mycompany.data.remote.dto.EnrollmentDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveBalanceDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestDto
import kz.alfasoft.mycompany.data.remote.dto.NotificationDto
import kz.alfasoft.mycompany.data.remote.dto.UserDto
import kz.alfasoft.mycompany.domain.model.AppNotification
import kz.alfasoft.mycompany.domain.model.CompanyStats
import kz.alfasoft.mycompany.domain.model.Course
import kz.alfasoft.mycompany.domain.model.Dashboard
import kz.alfasoft.mycompany.domain.model.Department
import kz.alfasoft.mycompany.domain.model.Employee
import kz.alfasoft.mycompany.domain.model.EmployeeBrief
import kz.alfasoft.mycompany.domain.model.Enrollment
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import kz.alfasoft.mycompany.domain.model.LeaveBalance
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.domain.model.LedgerEntry
import kz.alfasoft.mycompany.domain.model.LedgerType
import kz.alfasoft.mycompany.domain.model.MyEnrollment
import kz.alfasoft.mycompany.domain.model.MyStats
import kz.alfasoft.mycompany.domain.model.NextLeave
import kz.alfasoft.mycompany.domain.model.NotificationType
import kz.alfasoft.mycompany.domain.model.Role
import kz.alfasoft.mycompany.domain.model.SyncState
import kz.alfasoft.mycompany.domain.model.User
import java.time.Instant
import java.time.LocalDate

// DTO → Entity (кэш) и Entity → доменная модель (UI). Неизвестные значения enum с сервера не роняют приложение.

private inline fun <reified T : Enum<T>> enumOr(value: String, fallback: T): T =
    enumValues<T>().firstOrNull { it.name == value } ?: fallback

internal fun date(value: String): LocalDate = LocalDate.parse(value.take(10))
internal fun instant(value: String): Instant = Instant.parse(value)

// ---------- Профиль ----------

fun UserDto.toEntity() = ProfileEntity(
    userId = id,
    username = username,
    email = email,
    role = if (role == "admin") Role.ADMIN else Role.EMPLOYEE,
    isManager = isManager,
    createdAt = createdAt?.let(::instant),
    employee = employee?.let {
        EmployeeBriefColumns(it.id, it.firstName, it.lastName, it.middleName, it.position, it.departmentId, it.departmentName)
    },
)

fun ProfileEntity.toDomain() = User(
    id = userId,
    username = username,
    email = email,
    role = role,
    isManager = isManager,
    createdAt = createdAt,
    employee = employee?.let {
        EmployeeBrief(it.id, it.firstName, it.lastName, it.middleName, it.position, it.departmentId, it.departmentName)
    },
)

// ---------- Оргструктура ----------

/** Дерево отделов с сервера → плоский список для таблицы (parentId сохраняет иерархию). */
fun List<DepartmentDto>.flattenTree(): List<DepartmentEntity> = flatMap { dto ->
    listOf(DepartmentEntity(dto.id, dto.name, dto.description, dto.parentId, dto.employeesCount)) + dto.children.flattenTree()
}

fun EmployeeDto.toEntity() = EmployeeEntity(
    id = id,
    firstName = firstName,
    lastName = lastName,
    middleName = middleName,
    position = position,
    email = email,
    phone = phone,
    hireDate = date(hireDate),
    departmentId = departmentId,
    departmentName = departmentName,
    managerId = managerId,
    managerName = managerName,
    subordinatesCount = subordinatesCount,
)

fun DepartmentEntity.toDomain() = Department(id, name, description, parentId, employeesCount)

fun EmployeeEntity.toDomain() = Employee(
    id, firstName, lastName, middleName, position, email, phone, hireDate,
    departmentId, departmentName, managerId, managerName, subordinatesCount,
)

// ---------- Курсы ----------

fun CourseDto.toEntity() = CourseEntity(id, title, description, category, hours, enrolledCount, completedCount, avgScore)

fun CourseDto.myEnrollmentEntity(): EnrollmentEntity? = myEnrollment?.let {
    EnrollmentEntity(it.id, id, enumOr(it.status, EnrollmentStatus.ENROLLED), it.score, Instant.EPOCH)
}

fun EnrollmentDto.toEntity() =
    EnrollmentEntity(id, courseId, enumOr(status, EnrollmentStatus.ENROLLED), score, instant(updatedAt))

fun CourseWithEnrollment.toDomain() = Course(
    id = course.id,
    title = course.title,
    description = course.description,
    category = course.category,
    hours = course.hours,
    enrolledCount = course.enrolledCount,
    completedCount = course.completedCount,
    avgScore = course.avgScore,
    myEnrollment = enrollment?.let { MyEnrollment(it.id, it.status, it.score) },
)

fun EnrollmentWithCourse.toDomain() = Enrollment(
    id = enrollment.id,
    courseId = course.id,
    courseTitle = course.title,
    courseCategory = course.category,
    courseHours = course.hours,
    status = enrollment.status,
    score = enrollment.score,
    updatedAt = enrollment.updatedAt,
)

// ---------- Отпуск ----------

fun serverLocalId(serverId: Int) = "srv-$serverId"

/** [localId] — сохраняем ключ существующей локальной записи, чтобы не потерять её при синхронизации. */
fun LeaveRequestDto.toEntity(isMine: Boolean, localId: String? = null) = LeaveRequestEntity(
    localId = localId ?: clientId ?: serverLocalId(id),
    serverId = id,
    employeeId = employeeId,
    employeeName = employeeName,
    employeePosition = employeePosition,
    type = enumOr(type, LeaveType.VACATION),
    startDate = date(startDate),
    endDate = date(endDate),
    reason = reason,
    status = enumOr(status, LeaveStatus.PENDING),
    reviewerUsername = reviewerUsername,
    reviewComment = reviewComment,
    reviewedAt = reviewedAt?.let(::instant),
    createdAt = instant(createdAt),
    updatedAt = instant(updatedAt),
    isMine = isMine,
    syncState = SyncState.SYNCED,
)

fun LeaveRequestEntity.toDomain() = LeaveRequest(
    localId, serverId, employeeId, employeeName, employeePosition, type, startDate, endDate, reason, status,
    reviewerUsername, reviewComment, reviewedAt, createdAt, syncState, syncError, failedOperation,
)

fun LeaveBalanceDto.toEntity() = LeaveBalanceEntity(0, year, annualDays, accrued, used, reserved, available)

fun LeaveBalanceDto.ledgerEntities() = entries.mapIndexed { index, e ->
    LedgerEntryEntity(
        position = index,
        date = date(e.date),
        type = enumOr(e.type, LedgerType.ACCRUAL),
        days = e.days,
        title = e.title,
        requestId = e.requestId,
        balanceAfter = e.balanceAfter,
    )
}

fun LeaveBalanceEntity.toDomain(entries: List<LedgerEntryEntity>) = LeaveBalance(
    year, annualDays, accrued, used, reserved, available,
    entries.map { LedgerEntry(it.date, it.type, it.days, it.title, it.requestId, it.balanceAfter) },
)

// ---------- Уведомления ----------

fun NotificationDto.toEntity() = NotificationEntity(
    id = id,
    type = enumOr(type, NotificationType.UNKNOWN),
    title = title,
    body = body,
    entityType = entityType,
    entityId = entityId,
    isRead = readAt != null,
    createdAt = instant(createdAt),
)

fun NotificationEntity.toDomain() = AppNotification(id, type, title, body, entityType, entityId, isRead, createdAt)

// ---------- Dashboard ----------

fun DashboardDto.toEntity() = DashboardEntity(
    employees = company.employees,
    departments = company.departments,
    publishedCourses = company.publishedCourses,
    onLeaveToday = company.onLeaveToday,
    hasMe = me != null,
    coursesInProgress = me?.coursesInProgress ?: 0,
    coursesCompleted = me?.coursesCompleted ?: 0,
    leavePending = me?.leavePending ?: 0,
    vacationDaysThisYear = me?.vacationDaysThisYear ?: 0,
    nextLeaveType = me?.nextLeave?.let { enumOr(it.type, LeaveType.VACATION) },
    nextLeaveStart = me?.nextLeave?.let { date(it.startDate) },
    nextLeaveEnd = me?.nextLeave?.let { date(it.endDate) },
    pendingReviews = pendingReviews,
)

fun DashboardEntity.toDomain() = Dashboard(
    company = CompanyStats(employees, departments, publishedCourses, onLeaveToday),
    me = if (!hasMe) null else MyStats(
        coursesInProgress, coursesCompleted, leavePending, vacationDaysThisYear,
        nextLeave = if (nextLeaveType != null && nextLeaveStart != null && nextLeaveEnd != null) {
            NextLeave(nextLeaveType, nextLeaveStart, nextLeaveEnd)
        } else {
            null
        },
    ),
    pendingReviews = pendingReviews,
)
