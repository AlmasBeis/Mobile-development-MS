package kz.alfasoft.mycompany.work

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.concurrent.TimeUnit

/** Постановка фоновых задач. Обе требуют сеть: без неё WorkManager просто ждёт. */
class WorkScheduler(context: Context) {
    private val workManager = WorkManager.getInstance(context)

    private val network = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Отправка офлайн-очереди. APPEND_OR_REPLACE: если воркер уже идёт, новый запуск встанет за ним
     * и подхватит заявку, добавленную во время работы.
     */
    fun enqueueOutbox() {
        val request = OneTimeWorkRequestBuilder<OutboxSyncWorker>()
            .setConstraints(network)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .addTag(TAG_SESSION)
            .build()
        workManager.enqueueUniqueWork(OutboxSyncWorker.NAME, ExistingWorkPolicy.APPEND_OR_REPLACE, request)
    }

    /** Раз в 15 минут (минимум для WorkManager): новые уведомления и статусы заявок, пока приложение закрыто. */
    fun startPeriodicSync() {
        val request = PeriodicWorkRequestBuilder<NotificationSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(network)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .addTag(TAG_SESSION)
            .build()
        workManager.enqueueUniquePeriodicWork(NotificationSyncWorker.NAME, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    /** Выход из аккаунта: задачи прежнего пользователя больше не нужны. */
    fun cancelSessionWork() {
        workManager.cancelAllWorkByTag(TAG_SESSION)
    }

    private companion object {
        const val TAG_SESSION = "session"
    }
}
