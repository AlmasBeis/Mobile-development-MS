package kz.alfasoft.mycompany.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import kz.alfasoft.mycompany.data.local.dao.AccountDao
import kz.alfasoft.mycompany.data.local.dao.CourseDao
import kz.alfasoft.mycompany.data.local.dao.LeaveDao
import kz.alfasoft.mycompany.data.local.dao.NotificationDao
import kz.alfasoft.mycompany.data.local.dao.OrgDao
import kz.alfasoft.mycompany.data.local.entity.CourseEntity
import kz.alfasoft.mycompany.data.local.entity.DashboardEntity
import kz.alfasoft.mycompany.data.local.entity.DepartmentEntity
import kz.alfasoft.mycompany.data.local.entity.EmployeeEntity
import kz.alfasoft.mycompany.data.local.entity.EnrollmentEntity
import kz.alfasoft.mycompany.data.local.entity.LeaveBalanceEntity
import kz.alfasoft.mycompany.data.local.entity.LeaveRequestEntity
import kz.alfasoft.mycompany.data.local.entity.LedgerEntryEntity
import kz.alfasoft.mycompany.data.local.entity.NotificationEntity
import kz.alfasoft.mycompany.data.local.entity.ProfileEntity
import kz.alfasoft.mycompany.data.local.entity.SyncMetaEntity

@Database(
    entities = [
        DepartmentEntity::class, EmployeeEntity::class,
        CourseEntity::class, EnrollmentEntity::class,
        LeaveRequestEntity::class, LeaveBalanceEntity::class, LedgerEntryEntity::class,
        ProfileEntity::class, DashboardEntity::class, SyncMetaEntity::class,
        NotificationEntity::class,
    ],
    // 1 → 2: таблица notifications и поля syncError / failedOperation у заявок (см. Migrations.kt).
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun orgDao(): OrgDao
    abstract fun courseDao(): CourseDao
    abstract fun leaveDao(): LeaveDao
    abstract fun accountDao(): AccountDao
    abstract fun notificationDao(): NotificationDao

    companion object {
        const val NAME = "mycompany.db"

        fun build(context: Context): AppDatabase =
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, NAME)
                .addMigrations(*Migrations.ALL)
                // Понижение версии бывает только при откате сборки разработчиком: кэш можно пересоздать.
                .fallbackToDestructiveMigrationOnDowngrade(dropAllTables = true)
                .build()
    }
}
