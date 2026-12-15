package kz.alfasoft.mycompany.data.repo

import kz.alfasoft.mycompany.core.AppClock
import kz.alfasoft.mycompany.data.local.dao.AccountDao
import kz.alfasoft.mycompany.data.local.entity.SyncMetaEntity
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

class CacheTimestamps(private val dao: AccountDao, private val clock: AppClock) {
    suspend fun isFresh(key: String, ttl: Duration = DEFAULT_TTL): Boolean {
        val at = dao.syncedAt(key) ?: return false
        return clock.now().toEpochMilli() - at < ttl.inWholeMilliseconds
    }

    suspend fun markSynced(key: String) = dao.setSynced(SyncMetaEntity(key, clock.now().toEpochMilli()))

    /** Выполняет [load], если нужно, и отмечает время успешной загрузки. */
    suspend fun refresh(key: String, force: Boolean, ttl: Duration = DEFAULT_TTL, load: suspend () -> Unit) {
        if (!force && isFresh(key, ttl)) return
        load()
        markSynced(key)
    }

    companion object {
        val DEFAULT_TTL = 5.minutes
        const val ORG = "org"
        const val COURSES = "courses"
        const val DASHBOARD = "dashboard"
        const val MY_LEAVE = "my_leave"
        const val TEAM_LEAVE = "team_leave"
        const val PROFILE = "profile"
        const val NOTIFICATIONS = "notifications"
    }
}
