package kz.alfasoft.mycompany.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kz.alfasoft.mycompany.domain.model.LedgerType
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.domain.model.SyncState
import java.time.Instant
import java.time.LocalDate

/**
 * Заявка на отпуск: свои (isMine = true) и заявки подчинённых на согласование.
 * Заявка, созданная офлайн, живёт только здесь (serverId = null, syncState = PENDING_CREATE),
 * пока OutboxSyncWorker не отправит её на сервер.
 */
@Entity(
    tableName = "leave_requests",
    indices = [Index(value = ["serverId"], unique = true), Index("employeeId"), Index("isMine")],
)
data class LeaveRequestEntity(
    @PrimaryKey val localId: String,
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
    val updatedAt: Instant,
    val isMine: Boolean,
    val syncState: SyncState,
    /** Версия 2: почему сервер отклонил изменение (текст ошибки API). */
    val syncError: String? = null,
    /** Версия 2: какая операция не прошла (PENDING_CREATE / PENDING_UPDATE / PENDING_CANCEL). */
    val failedOperation: SyncState? = null,
)

/** Баланс ежегодного отпуска (одна строка). */
@Entity(tableName = "leave_balance")
data class LeaveBalanceEntity(
    @PrimaryKey val id: Int = 0,
    val year: Int,
    val annualDays: Int,
    val accrued: Int,
    val used: Int,
    val reserved: Int,
    val available: Int,
)

/** Журнал начислений и списаний; position сохраняет порядок с сервера. */
@Entity(tableName = "ledger_entries")
data class LedgerEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val position: Int,
    val date: LocalDate,
    val type: LedgerType,
    val days: Int,
    val title: String,
    val requestId: Int?,
    val balanceAfter: Int,
)
