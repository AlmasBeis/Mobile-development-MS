package kz.alfasoft.mycompany.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.alfasoft.mycompany.data.local.entity.DashboardEntity
import kz.alfasoft.mycompany.data.local.entity.ProfileEntity
import kz.alfasoft.mycompany.data.local.entity.SyncMetaEntity

@Dao
interface AccountDao {
    @Query("SELECT * FROM profile WHERE id = 0")
    fun observeProfile(): Flow<ProfileEntity?>

    @Query("SELECT * FROM profile WHERE id = 0")
    suspend fun profile(): ProfileEntity?

    @Upsert
    suspend fun upsertProfile(profile: ProfileEntity)

    @Query("DELETE FROM profile")
    suspend fun clearProfile()

    @Query("SELECT * FROM dashboard WHERE id = 0")
    fun observeDashboard(): Flow<DashboardEntity?>

    @Upsert
    suspend fun upsertDashboard(dashboard: DashboardEntity)

    @Query("DELETE FROM dashboard")
    suspend fun clearDashboard()

    @Query("SELECT syncedAt FROM sync_meta WHERE `key` = :key")
    suspend fun syncedAt(key: String): Long?

    @Upsert
    suspend fun setSynced(meta: SyncMetaEntity)

    @Query("DELETE FROM sync_meta")
    suspend fun clearSyncMeta()
}
