package kz.alfasoft.mycompany.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.alfasoft.mycompany.data.local.entity.NotificationEntity

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE isRead = 0")
    fun observeUnreadCount(): Flow<Int>

    /** Возвращает rowId или -1, если уведомление уже есть: так понятно, какие из них новые. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertIgnore(items: List<NotificationEntity>): List<Long>

    @Upsert
    suspend fun upsertAll(items: List<NotificationEntity>)

    @Query("DELETE FROM notifications WHERE id NOT IN (:keep)")
    suspend fun deleteExcept(keep: List<Int>)

    @Transaction
    suspend fun replaceAll(items: List<NotificationEntity>) {
        upsertAll(items)
        deleteExcept(items.map { it.id })
    }

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markRead(id: Int)

    @Query("UPDATE notifications SET isRead = 1")
    suspend fun markAllRead()

    @Query("DELETE FROM notifications")
    suspend fun clear()
}
