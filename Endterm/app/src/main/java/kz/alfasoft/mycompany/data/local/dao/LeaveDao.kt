package kz.alfasoft.mycompany.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.alfasoft.mycompany.data.local.entity.LeaveBalanceEntity
import kz.alfasoft.mycompany.data.local.entity.LeaveRequestEntity
import kz.alfasoft.mycompany.data.local.entity.LedgerEntryEntity
import kz.alfasoft.mycompany.domain.model.SyncState

@Dao
interface LeaveDao {
    @Query("SELECT * FROM leave_requests WHERE isMine = 1 ORDER BY startDate DESC, createdAt DESC")
    fun observeMine(): Flow<List<LeaveRequestEntity>>

    @Query("SELECT * FROM leave_requests WHERE isMine = 0 ORDER BY createdAt DESC")
    fun observeTeam(): Flow<List<LeaveRequestEntity>>

    @Query("SELECT * FROM leave_requests WHERE localId = :localId")
    fun observe(localId: String): Flow<LeaveRequestEntity?>

    @Query("SELECT * FROM leave_requests WHERE localId = :localId")
    suspend fun get(localId: String): LeaveRequestEntity?

    @Query("SELECT * FROM leave_requests WHERE serverId = :serverId")
    suspend fun getByServerId(serverId: Int): LeaveRequestEntity?

    /** Офлайн-очередь: заявки, ожидающие отправки, в порядке создания. */
    @Query("SELECT * FROM leave_requests WHERE syncState IN ('PENDING_CREATE', 'PENDING_UPDATE', 'PENDING_CANCEL') ORDER BY createdAt")
    suspend fun pending(): List<LeaveRequestEntity>

    @Query("SELECT COUNT(*) FROM leave_requests WHERE syncState IN ('PENDING_CREATE', 'PENDING_UPDATE', 'PENDING_CANCEL')")
    fun observePendingCount(): Flow<Int>

    @Query("SELECT MAX(updatedAt) FROM leave_requests WHERE isMine = 1 AND syncState = 'SYNCED'")
    suspend fun lastUpdatedMine(): Long?

    @Upsert
    suspend fun upsert(item: LeaveRequestEntity)

    @Upsert
    suspend fun upsertAll(items: List<LeaveRequestEntity>)

    @Query("DELETE FROM leave_requests WHERE localId = :localId")
    suspend fun delete(localId: String)

    @Query("UPDATE leave_requests SET syncState = :state WHERE localId = :localId")
    suspend fun setSyncState(localId: String, state: SyncState)

    /** Синхронизированные заявки из списка, которых больше нет на сервере. Неотправленные не трогаем. */
    @Query("DELETE FROM leave_requests WHERE isMine = :mine AND syncState = 'SYNCED' AND serverId NOT IN (:keep)")
    suspend fun deleteSyncedExcept(mine: Boolean, keep: List<Int>)

    @Query("DELETE FROM leave_requests")
    suspend fun clear()

    @Query("SELECT * FROM leave_balance WHERE id = 0")
    fun observeBalance(): Flow<LeaveBalanceEntity?>

    @Query("SELECT * FROM ledger_entries ORDER BY position")
    fun observeLedger(): Flow<List<LedgerEntryEntity>>

    @Upsert
    suspend fun upsertBalance(balance: LeaveBalanceEntity)

    @Upsert
    suspend fun insertLedger(entries: List<LedgerEntryEntity>)

    @Query("DELETE FROM ledger_entries")
    suspend fun clearLedger()

    @Query("DELETE FROM leave_balance")
    suspend fun clearBalance()

    @Transaction
    suspend fun replaceBalance(balance: LeaveBalanceEntity, entries: List<LedgerEntryEntity>) {
        upsertBalance(balance)
        clearLedger()
        insertLedger(entries)
    }
}
