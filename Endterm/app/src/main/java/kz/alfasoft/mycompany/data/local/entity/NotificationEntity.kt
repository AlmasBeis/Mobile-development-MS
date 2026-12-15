package kz.alfasoft.mycompany.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kz.alfasoft.mycompany.domain.model.NotificationType
import java.time.Instant

/** Уведомление с сервера (появилось в версии 2 базы). id — серверный, поэтому дубли из WebSocket и воркера отсекаются. */
@Entity(tableName = "notifications", indices = [Index("createdAt")])
data class NotificationEntity(
    @PrimaryKey val id: Int,
    val type: NotificationType,
    val title: String,
    val body: String,
    val entityType: String?,
    val entityId: Int?,
    val isRead: Boolean,
    val createdAt: Instant,
)
