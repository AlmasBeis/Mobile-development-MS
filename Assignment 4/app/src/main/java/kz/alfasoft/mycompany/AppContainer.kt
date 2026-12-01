package kz.alfasoft.mycompany

import android.content.Context
import kz.alfasoft.mycompany.core.AppClock
import kz.alfasoft.mycompany.data.local.AppDatabase
import kz.alfasoft.mycompany.data.remote.NetworkModule
import kz.alfasoft.mycompany.data.repo.EmployeeRepository
import kz.alfasoft.mycompany.data.repo.LeaveRepository
import kz.alfasoft.mycompany.data.repo.OrgRepository
import kz.alfasoft.mycompany.data.repo.SessionRepository

/** Ручной DI: одна база, один Retrofit-клиент и один набор репозиториев на процесс. */
class AppContainer(context: Context) {
    val database: AppDatabase = AppDatabase.build(context)

    val clock = AppClock()
    val employeeRepository = EmployeeRepository()
    val leaveRepository = LeaveRepository(database, clock)
    val sessionRepository = SessionRepository()

    /** Оргструктура и карточки сотрудников — из REST API (hw3). Отпуска по-прежнему в Room. */
    val orgRepository = OrgRepository(
        NetworkModule.createOrgApi(BuildConfig.API_BASE_URL, logRequests = BuildConfig.DEBUG),
    )
}
