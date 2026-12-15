package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.alfasoft.mycompany.core.SessionStore
import kz.alfasoft.mycompany.core.notifications.AppNotifier
import kz.alfasoft.mycompany.data.local.dao.NotificationDao
import kz.alfasoft.mycompany.data.remote.MeApi
import kz.alfasoft.mycompany.data.remote.apiCall
import kz.alfasoft.mycompany.data.remote.dto.NotificationDto
import kz.alfasoft.mycompany.data.toDomain
import kz.alfasoft.mycompany.data.toEntity
import kz.alfasoft.mycompany.domain.model.AppNotification

/**
 * Уведомления о событиях на сервере. Приходят двумя путями: по WebSocket, пока приложение открыто,
 * и через NotificationSyncWorker в фоне. Системное уведомление показывается только для новых
 * (которых ещё нет в Room), поэтому одно событие не всплывёт дважды.
 */
class NotificationRepository(
    private val api: MeApi,
    private val dao: NotificationDao,
    private val store: SessionStore,
    private val notifier: AppNotifier,
    private val cache: CacheTimestamps,
) {
    val notifications: Flow<List<AppNotification>> = dao.observeAll().map { list -> list.map { it.toDomain() } }

    val unreadCount: Flow<Int> = dao.observeUnreadCount()

    /** Экран уведомлений: полная загрузка последних 50. Системные уведомления не показываем — пользователь и так их видит. */
    suspend fun refresh(force: Boolean) = cache.refresh(CacheTimestamps.NOTIFICATIONS, force) {
        val page = apiCall { api.notifications(limit = 50) }
        dao.replaceAll(page.items.map { it.toEntity() })
        page.items.maxOfOrNull { it.createdAt }?.let { rememberSince(it) }
    }

    /** Фоновая синхронизация: только новые с прошлого раза. Возвращает число новых. */
    suspend fun syncNew(): Int {
        val since = store.notificationsSince()
        val page = apiCall { api.notifications(since = since, limit = 50) }
        val fresh = insertNew(page.items)
        // Самый первый запуск: старые события не показываем системными уведомлениями.
        if (since != null) fresh.forEach(notifier::show)
        return fresh.size
    }

    /** Событие из WebSocket. */
    suspend fun onRealtime(dto: NotificationDto) {
        insertNew(listOf(dto)).forEach(notifier::show)
    }

    private suspend fun insertNew(items: List<NotificationDto>): List<AppNotification> {
        if (items.isEmpty()) return emptyList()
        val entities = items.map { it.toEntity() }
        val rowIds = dao.insertIgnore(entities)
        items.maxOfOrNull { it.createdAt }?.let { rememberSince(it) }
        return entities.filterIndexed { i, _ -> rowIds[i] != -1L }.map { it.toDomain() }
    }

    private suspend fun rememberSince(value: String) {
        val current = store.notificationsSince()
        if (current == null || value > current) store.setNotificationsSince(value)
    }

    /** Прочитано сразу локально; сервер — по возможности (без сети отметка останется только на устройстве). */
    suspend fun markRead(id: Int) {
        dao.markRead(id)
        notifier.cancel(id)
        runCatching { apiCall { api.markNotificationRead(id) } }
    }

    suspend fun markAllRead() {
        apiCall { api.markAllNotificationsRead() }
        dao.markAllRead()
        notifier.cancelAll()
    }
}
