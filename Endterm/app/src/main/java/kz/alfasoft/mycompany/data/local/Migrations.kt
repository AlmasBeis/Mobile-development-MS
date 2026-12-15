package kz.alfasoft.mycompany.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Миграции схемы. Данные пользователя (в том числе неотправленные заявки из офлайн-очереди) при обновлении
 * приложения сохраняются. Схемы всех версий лежат в app/schemas, миграции проверяет MigrationTest.
 */
object Migrations {
    /** 1 → 2: входящие уведомления и причина, по которой сервер отклонил изменение заявки. */
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE IF NOT EXISTS `notifications` (`id` INTEGER NOT NULL, `type` TEXT NOT NULL, " +
                    "`title` TEXT NOT NULL, `body` TEXT NOT NULL, `entityType` TEXT, `entityId` INTEGER, " +
                    "`isRead` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
            )
            db.execSQL("CREATE INDEX IF NOT EXISTS `index_notifications_createdAt` ON `notifications` (`createdAt`)")
            db.execSQL("ALTER TABLE `leave_requests` ADD COLUMN `syncError` TEXT")
            db.execSQL("ALTER TABLE `leave_requests` ADD COLUMN `failedOperation` TEXT")
            // В версии 1 у отклонённых сервером заявок не было причины: даём общий текст.
            db.execSQL(
                "UPDATE `leave_requests` SET `syncError` = 'Сервер не принял изменение', " +
                    "`failedOperation` = 'PENDING_CREATE' WHERE `syncState` = 'FAILED' AND `serverId` IS NULL",
            )
        }
    }

    val ALL = arrayOf(MIGRATION_1_2)
}
