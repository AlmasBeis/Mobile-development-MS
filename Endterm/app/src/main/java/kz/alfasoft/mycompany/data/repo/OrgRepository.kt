@file:OptIn(ExperimentalCoroutinesApi::class)

package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kz.alfasoft.mycompany.data.flattenTree
import kz.alfasoft.mycompany.data.local.dao.AccountDao
import kz.alfasoft.mycompany.data.local.dao.OrgDao
import kz.alfasoft.mycompany.data.remote.OrgApi
import kz.alfasoft.mycompany.data.remote.apiCall
import kz.alfasoft.mycompany.data.remote.dto.EmployeeDto
import kz.alfasoft.mycompany.data.toDomain
import kz.alfasoft.mycompany.data.toEntity
import kz.alfasoft.mycompany.domain.model.Dashboard
import kz.alfasoft.mycompany.domain.model.Department
import kz.alfasoft.mycompany.domain.model.Employee
import kz.alfasoft.mycompany.domain.model.EmployeeProfile

/** Оргструктура и сводка главного экрана. Источник правды — Room, сеть только обновляет кэш. */
class OrgRepository(
    private val api: OrgApi,
    private val dao: OrgDao,
    private val accountDao: AccountDao,
    private val cache: CacheTimestamps,
) {
    val departments: Flow<List<Department>> = dao.observeDepartments().map { list -> list.map { it.toDomain() } }

    val employees: Flow<List<Employee>> = dao.observeEmployees().map { list -> list.map { it.toDomain() } }

    val dashboard: Flow<Dashboard?> = accountDao.observeDashboard().map { it?.toDomain() }

    fun employeeProfile(id: Int): Flow<EmployeeProfile?> = dao.observeEmployee(id).flatMapLatest { rel ->
        if (rel == null) {
            flowOf(null)
        } else {
            dao.observeColleagues(rel.employee.departmentId, rel.employee.id).map { colleagues ->
                EmployeeProfile(
                    employee = rel.employee.toDomain(),
                    manager = rel.manager?.toDomain(),
                    subordinates = rel.subordinates.map { it.toDomain() }.sortedBy { it.lastName },
                    colleagues = colleagues
                        .filter { it.id != rel.employee.managerId && it.managerId != rel.employee.id }
                        .map { it.toDomain() },
                )
            }
        }
    }

    suspend fun hasCachedEmployees(): Boolean = dao.employeesCount() > 0

    /** Отделы и все сотрудники (постранично, по 100) одной транзакцией. */
    suspend fun refresh(force: Boolean) = cache.refresh(CacheTimestamps.ORG, force) {
        coroutineScope {
            val tree = async { apiCall { api.departmentTree() } }
            val employees = async { loadAllEmployees() }
            dao.replaceAll(tree.await().flattenTree(), employees.await().map { it.toEntity() })
        }
    }

    private suspend fun loadAllEmployees(): List<EmployeeDto> {
        val first = apiCall { api.employees(page = 1) }
        if (first.pages <= 1) return first.items
        val rest = (2..first.pages).flatMap { page -> apiCall { api.employees(page = page) }.items }
        return first.items + rest
    }

    /** Карточка сотрудника: свежие данные и подчинённые. Если справочника ещё нет — грузим его целиком. */
    suspend fun refreshEmployee(id: Int, force: Boolean) {
        if (!hasCachedEmployees()) {
            refresh(force = true)
            return
        }
        cache.refresh("employee:$id", force) {
            coroutineScope {
                val employee = async { apiCall { api.employee(id) } }
                val subordinates = async { apiCall { api.subordinates(id) }.items }
                dao.upsertEmployees((listOf(employee.await()) + subordinates.await()).map { it.toEntity() })
            }
        }
    }

    suspend fun refreshDashboard(force: Boolean) = cache.refresh(CacheTimestamps.DASHBOARD, force) {
        accountDao.upsertDashboard(apiCall { api.dashboard() }.toEntity())
    }
}
