package kz.alfasoft.mycompany.work

import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import kz.alfasoft.mycompany.MyCompanyApp
import kz.alfasoft.mycompany.R
import kz.alfasoft.mycompany.core.notifications.AppNotifier

/**
 * Отправляет заявки, созданные, изменённые или отменённые без сети.
 * - нет связи или 5xx → Result.retry() с экспоненциальной задержкой;
 * - 401 → Result.failure(): сессия закончилась, очередь отправим после нового входа;
 * - 409/422 → заявка помечается FAILED, пользователь получает уведомление и правит её.
 */
class OutboxSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as MyCompanyApp).container
        if (container.sessionStore.cachedToken == null) return Result.success()

        val report = container.leaveRepository.processOutbox()
        container.notifier.showSyncFailed(report.failed)
        if (report.sent > 0 && !container.isForeground.value) container.notifier.showSyncDone(report.sent)
        return when {
            report.unauthorized -> Result.failure()
            report.retryLater -> if (runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.failure()
            else -> Result.success()
        }
    }

    // Нужен для expedited-работы на Android 11 и ниже.
    override suspend fun getForegroundInfo(): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, AppNotifier.CHANNEL_SYNC)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Отправляем заявки…")
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(FOREGROUND_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(FOREGROUND_ID, notification)
        }
    }

    companion object {
        const val NAME = "leave-outbox"
        private const val MAX_ATTEMPTS = 10
        private const val FOREGROUND_ID = -2001
    }
}
