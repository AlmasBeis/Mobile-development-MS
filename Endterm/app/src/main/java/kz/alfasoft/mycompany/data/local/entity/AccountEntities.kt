package kz.alfasoft.mycompany.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.PrimaryKey
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.domain.model.Role
import java.time.Instant
import java.time.LocalDate

data class EmployeeBriefColumns(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val position: String,
    val departmentId: Int,
    val departmentName: String,
)

/** Профиль вошедшего пользователя (одна строка). Показывается сразу при запуске, до ответа сервера. */
@Entity(tableName = "profile")
data class ProfileEntity(
    @PrimaryKey val id: Int = 0,
    val userId: Int,
    val username: String,
    val email: String,
    val role: Role,
    val isManager: Boolean,
    val createdAt: Instant?,
    @Embedded(prefix = "employee_") val employee: EmployeeBriefColumns?,
)

/** Сводка для главного экрана (одна строка). Поля me* и pendingReviews пустые у гостя. */
@Entity(tableName = "dashboard")
data class DashboardEntity(
    @PrimaryKey val id: Int = 0,
    val employees: Int,
    val departments: Int,
    val publishedCourses: Int,
    val onLeaveToday: Int,
    val hasMe: Boolean,
    val coursesInProgress: Int,
    val coursesCompleted: Int,
    val leavePending: Int,
    val vacationDaysThisYear: Int,
    val nextLeaveType: LeaveType?,
    val nextLeaveStart: LocalDate?,
    val nextLeaveEnd: LocalDate?,
    val pendingReviews: Int?,
)

/** Когда ресурс последний раз загружался с сервера: экран не ходит в сеть, пока кэш свежий. */
@Entity(tableName = "sync_meta")
data class SyncMetaEntity(
    @PrimaryKey val key: String,
    val syncedAt: Long,
)
