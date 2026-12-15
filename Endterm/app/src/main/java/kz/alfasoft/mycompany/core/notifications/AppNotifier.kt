package kz.alfasoft.mycompany.core.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import kz.alfasoft.mycompany.MainActivity
import kz.alfasoft.mycompany.R
import kz.alfasoft.mycompany.domain.model.AppNotification
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.NotificationType

/** Каналы и показ системных уведомлений. Нажатие открывает нужный экран через [DeepLink]. */
class AppNotifier(private val context: Context) {

    private val manager = NotificationManagerCompat.from(context)

    /** Каналы создаются при старте приложения; пользователь может выключить любой в настройках системы. */
    fun createChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val system = context.getSystemService(NotificationManager::class.java)
        system.createNotificationChannels(
            listOf(
                NotificationChannel(CHANNEL_APPROVALS, "Согласования", NotificationManager.IMPORTANCE_HIGH)
                    .apply { description = "Новые и изменённые заявки подчинённых" },
                NotificationChannel(CHANNEL_MY_REQUESTS, "Мои заявки и обучение", NotificationManager.IMPORTANCE_DEFAULT)
                    .apply { description = "Решение по вашим заявкам, изменения в обучении" },
                NotificationChannel(CHANNEL_SYNC, "Синхронизация", NotificationManager.IMPORTANCE_LOW)
                    .apply { description = "Отправка заявок, созданных без сети" },
            ),
        )
    }

    fun canPost(): Boolean =
        (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) &&
            manager.areNotificationsEnabled()

    fun show(notification: AppNotification) {
        val channel = when (notification.type) {
            NotificationType.LEAVE_SUBMITTED, NotificationType.LEAVE_UPDATED -> CHANNEL_APPROVALS
            NotificationType.LEAVE_CANCELLED -> if (notification.title.startsWith("Заявка отозвана")) CHANNEL_APPROVALS else CHANNEL_MY_REQUESTS
            else -> CHANNEL_MY_REQUESTS
        }
        val link = when {
            notification.entityType == "leave_request" && notification.entityId != null ->
                DeepLink.LeaveRequest(notification.entityId)
            notification.type == NotificationType.ENROLLMENT_UPDATED -> DeepLink.MyLearning
            else -> DeepLink.Notifications
        }
        post(
            id = notification.id,
            channel = channel,
            title = notification.title,
            text = notification.body,
            link = link,
            notificationId = notification.id,
        )
    }

    /** Воркер не смог отправить заявки из офлайн-очереди: сервер их отклонил. */
    fun showSyncFailed(failed: List<LeaveRequest>) {
        if (failed.isEmpty()) return
        val first = failed.first()
        val text = if (failed.size == 1) {
            "${first.startDate}–${first.endDate}: ${first.syncError ?: "сервер не принял изменение"}"
        } else {
            "Не отправлено заявок: ${failed.size}. Откройте, чтобы исправить"
        }
        post(SYNC_FAILED_ID, CHANNEL_SYNC, "Заявка не отправлена", text, DeepLink.LeaveTab)
    }

    fun showSyncDone(count: Int) {
        if (count <= 0) return
        val text = if (count == 1) "Заявка, созданная без сети, отправлена на согласование"
        else "Отправлено заявок, созданных без сети: $count"
        post(SYNC_DONE_ID, CHANNEL_SYNC, "Синхронизация завершена", text, DeepLink.LeaveTab)
    }

    fun cancel(id: Int) = manager.cancel(id)

    fun cancelAll() = manager.cancelAll()

    private fun post(
        id: Int,
        channel: String,
        title: String,
        text: String,
        link: DeepLink,
        notificationId: Int? = null,
    ) {
        if (!canPost()) return
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
            link.writeTo(this)
            notificationId?.let { putExtra(DeepLink.EXTRA_NOTIFICATION_ID, it) }
        }
        val pending = PendingIntent.getActivity(
            context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setPriority(if (channel == CHANNEL_APPROVALS) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT)
            .build()
        try {
            manager.notify(id, notification)
        } catch (_: SecurityException) {
            // Разрешение отозвали между проверкой и показом.
        }
    }

    companion object {
        const val CHANNEL_APPROVALS = "approvals"
        const val CHANNEL_MY_REQUESTS = "my_requests"
        const val CHANNEL_SYNC = "sync"
        private const val SYNC_FAILED_ID = -1001
        private const val SYNC_DONE_ID = -1002
    }
}

/** Куда вести пользователя после нажатия на уведомление. */
sealed interface DeepLink {
    data class LeaveRequest(val serverId: Int) : DeepLink
    data object LeaveTab : DeepLink
    data object MyLearning : DeepLink
    data object Notifications : DeepLink

    fun writeTo(intent: Intent) {
        when (this) {
            is LeaveRequest -> intent.putExtra(EXTRA_TARGET, "leave").putExtra(EXTRA_ID, serverId)
            LeaveTab -> intent.putExtra(EXTRA_TARGET, "leave_tab")
            MyLearning -> intent.putExtra(EXTRA_TARGET, "learning")
            Notifications -> intent.putExtra(EXTRA_TARGET, "notifications")
        }
    }

    companion object {
        private const val EXTRA_TARGET = "deeplink_target"
        private const val EXTRA_ID = "deeplink_id"
        const val EXTRA_NOTIFICATION_ID = "deeplink_notification_id"

        fun from(intent: Intent?): DeepLink? = when (intent?.getStringExtra(EXTRA_TARGET)) {
            "leave" -> intent.getIntExtra(EXTRA_ID, -1).takeIf { it > 0 }?.let(::LeaveRequest)
            "leave_tab" -> LeaveTab
            "learning" -> MyLearning
            "notifications" -> Notifications
            else -> null
        }
    }
}
