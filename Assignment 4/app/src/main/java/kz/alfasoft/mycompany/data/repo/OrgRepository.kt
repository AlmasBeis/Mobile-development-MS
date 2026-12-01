package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kz.alfasoft.mycompany.data.model.OrgDepartment
import kz.alfasoft.mycompany.data.model.StaffMember
import kz.alfasoft.mycompany.data.model.StaffProfile
import kz.alfasoft.mycompany.data.remote.NetworkModule
import kz.alfasoft.mycompany.data.remote.OrgApi
import kz.alfasoft.mycompany.data.remote.toApiException
import kz.alfasoft.mycompany.data.remote.toDomain
import kotlin.coroutines.cancellation.CancellationException

/**
 * Единственная точка доступа к оргструктуре из API. Возвращает доменные модели в [Result]:
 * ViewModel не видит ни Retrofit, ни DTO, ни HTTP-кодов — только текст ошибки из [ApiException].
 */
class OrgRepository(
    private val api: OrgApi,
    private val io: CoroutineDispatcher = Dispatchers.IO,
    private val json: Json = NetworkModule.json,
) {
    suspend fun departments(): Result<List<OrgDepartment>> = call {
        api.departments().items.map { it.toDomain() }
    }

    suspend fun employees(query: String? = null, departmentId: Int? = null): Result<List<StaffMember>> = call {
        api.employees(query?.trim()?.ifEmpty { null }, departmentId).items.map { it.toDomain() }
    }

    /** Сотрудник, затем параллельно его отдел, руководитель, подчинённые и коллеги. */
    suspend fun profile(id: Int): Result<StaffProfile> = call {
        val member = api.employee(id).toDomain()
        coroutineScope {
            val department = async { api.department(member.departmentId).toDomain() }
            val manager = member.managerId?.let { managerId -> async { api.employee(managerId).toDomain() } }
            val subordinates = async { api.employees(managerId = member.id).items.map { it.toDomain() } }
            val colleagues = async { api.employees(departmentId = member.departmentId).items.map { it.toDomain() } }
            val subordinateList = subordinates.await()
            val subordinateIds = subordinateList.map { it.id }.toSet()
            StaffProfile(
                member = member,
                department = department.await(),
                manager = manager?.await(),
                subordinates = subordinateList,
                // Коллеги — тот же отдел, без самого сотрудника, его руководителя и подчинённых (они уже показаны выше).
                colleagues = colleagues.await().filter {
                    it.id != member.id && it.id != member.managerId && it.id !in subordinateIds
                },
            )
        }
    }

    private suspend fun <T> call(block: suspend () -> T): Result<T> = withContext(io) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e // отмена (новый поиск, уход с экрана) — не ошибка
        } catch (e: Exception) {
            Result.failure(e.toApiException(json))
        }
    }
}
