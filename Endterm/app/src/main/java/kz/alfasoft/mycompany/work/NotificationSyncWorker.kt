package kz.alfasoft.mycompany.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import kz.alfasoft.mycompany.MyCompanyApp
import kz.alfasoft.mycompany.data.remote.ApiException

/**
 * Периодическая фоновая синхронизация: новые уведомления (с показом системных) и изменения
 * своих заявок, чтобы статус был актуален и офлайн. Заодно досылает офлайн-очередь, если там что-то осталось.
 */
class NotificationSyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val container = (applicationContext as MyCompanyApp).container
        if (container.sessionStore.cachedToken == null) return Result.success()
        return try {
            container.notificationRepository.syncNew()
            container.leaveRepository.syncChanges()
            if (container.leaveRepository.hasPending()) container.workScheduler.enqueueOutbox()
            Result.success()
        } catch (e: ApiException) {
            when {
                e.kind == ApiException.Kind.UNAUTHORIZED -> Result.failure()
                e.isConnectivity || e.kind == ApiException.Kind.SERVER -> Result.retry()
                else -> Result.failure()
            }
        }
    }

    companion object {
        const val NAME = "notification-sync"
    }
}
