package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kz.alfasoft.mycompany.core.AppClock
import kz.alfasoft.mycompany.core.ConnectivityObserver
import kz.alfasoft.mycompany.data.local.dao.LeaveDao
import kz.alfasoft.mycompany.data.local.entity.LeaveRequestEntity
import kz.alfasoft.mycompany.data.ledgerEntities
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.data.remote.LeaveApi
import kz.alfasoft.mycompany.data.remote.MeApi
import kz.alfasoft.mycompany.data.remote.apiCall
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestBody
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveReviewBody
import kz.alfasoft.mycompany.data.toDomain
import kz.alfasoft.mycompany.data.toEntity
import kz.alfasoft.mycompany.domain.LeaveDraft
import kz.alfasoft.mycompany.domain.model.LeaveBalance
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.SyncState
import java.util.UUID

/** Куда попало изменение: сразу на сервер или в офлайн-очередь. */
enum class SaveOutcome { SENT, QUEUED }

/** Результат прохода по офлайн-очереди (для воркера). */
data class OutboxReport(val sent: Int, val failed: List<LeaveRequest>, val retryLater: Boolean, val unauthorized: Boolean)

/**
 * Заявки на отпуск: свои и на согласование, баланс и журнал.
 *
 * Офлайн-очередь: создание, изменение и отмена работают без сети. Изменение сохраняется в Room
 * с syncState = PENDING_*, а OutboxSyncWorker отправляет его, когда появится сеть. При создании
 * передаётся clientId, поэтому повторная отправка после обрыва связи не создаёт дубль.
 */
class LeaveRepository(
    private val api: LeaveApi,
    private val meApi: MeApi,
    private val dao: LeaveDao,
    private val connectivity: ConnectivityObserver,
    private val clock: AppClock,
    private val cache: CacheTimestamps,
    private val enqueueOutbox: () -> Unit,
) {
    val myRequests: Flow<List<LeaveRequest>> = dao.observeMine().map { list -> list.map { it.toDomain() } }

    val teamRequests: Flow<List<LeaveRequest>> = dao.observeTeam().map { list -> list.map { it.toDomain() } }

    val balance: Flow<LeaveBalance?> = combine(dao.observeBalance(), dao.observeLedger()) { balance, ledger ->
        balance?.toDomain(ledger)
    }

    val pendingCount: Flow<Int> = dao.observePendingCount()

    fun request(localId: String): Flow<LeaveRequest?> = dao.observe(localId).map { it?.toDomain() }

    // ---------- Загрузка ----------

    suspend fun refreshMine(force: Boolean) = cache.refresh(CacheTimestamps.MY_LEAVE, force) {
        val items = apiCall { meApi.leaveRequests() }.items
        merge(items, isMine = true)
        dao.deleteSyncedExcept(mine = true, keep = items.map { it.id })
        refreshBalance()
    }

    suspend fun refreshBalance() {
        val dto = apiCall { meApi.leaveBalance() }
        dao.replaceBalance(dto.toEntity(), dto.ledgerEntities())
    }

    suspend fun refreshTeam(force: Boolean) = cache.refresh(CacheTimestamps.TEAM_LEAVE, force) {
        val items = apiCall { api.teamRequests() }.items
        merge(items, isMine = false)
        dao.deleteSyncedExcept(mine = false, keep = items.map { it.id })
    }

    /** Фоновая синхронизация: только заявки, изменённые после последней известной. */
    suspend fun syncChanges() {
        val since = dao.lastUpdatedMine()?.let { java.time.Instant.ofEpochMilli(it).toString() }
        val items = apiCall { meApi.leaveRequests(updatedSince = since) }.items
        merge(items, isMine = true)
        if (items.isNotEmpty()) refreshBalance()
    }

    /** Заявка по серверному id (переход из уведомления). Возвращает локальный ключ. */
    suspend fun loadByServerId(serverId: Int, myEmployeeId: Int?): String {
        dao.getByServerId(serverId)?.let { existing ->
            runCatching { apiCall { api.request(serverId) } }.getOrNull()?.let { mergeOne(it, it.employeeId == myEmployeeId) }
            return existing.localId
        }
        val dto = apiCall { api.request(serverId) }
        return mergeOne(dto, dto.employeeId == myEmployeeId)
    }

    /** Событие WebSocket «заявка изменилась». */
    suspend fun onRealtime(dto: LeaveRequestDto, myEmployeeId: Int?) {
        val mine = dto.employeeId == myEmployeeId
        mergeOne(dto, mine)
        if (mine) runCatching { refreshBalance() }
    }

    /** Данные сервера не перезаписывают локальные изменения, которые ещё не отправлены. */
    private suspend fun merge(items: List<LeaveRequestDto>, isMine: Boolean) {
        items.forEach { mergeOne(it, isMine) }
    }

    private suspend fun mergeOne(dto: LeaveRequestDto, isMine: Boolean): String {
        val existing = dao.getByServerId(dto.id) ?: dto.clientId?.let { dao.get(it) }
        if (existing != null && existing.syncState != SyncState.SYNCED) return existing.localId
        val entity = dto.toEntity(isMine, existing?.localId)
        dao.upsert(entity)
        return entity.localId
    }

    // ---------- Изменения (офлайн-очередь) ----------

    suspend fun create(draft: LeaveDraft, employeeId: Int, employeeName: String, position: String): SaveOutcome {
        val clientId = UUID.randomUUID().toString()
        val now = clock.now()
        val local = LeaveRequestEntity(
            localId = clientId, serverId = null, employeeId = employeeId, employeeName = employeeName,
            employeePosition = position, type = draft.type, startDate = draft.startDate!!, endDate = draft.endDate!!,
            reason = draft.reason.trim(), status = LeaveStatus.PENDING, reviewerUsername = null, reviewComment = null,
            reviewedAt = null, createdAt = now, updatedAt = now, isMine = true, syncState = SyncState.PENDING_CREATE,
        )
        return sendOrQueue(local) { apiCall { api.create(local.toBody(clientId)) } }
    }

    suspend fun update(localId: String, draft: LeaveDraft): SaveOutcome {
        val current = dao.get(localId) ?: throw notFound()
        val changed = current.copy(
            type = draft.type, startDate = draft.startDate!!, endDate = draft.endDate!!,
            reason = draft.reason.trim(), updatedAt = clock.now(), syncError = null, failedOperation = null,
        )
        val serverId = current.serverId
        if (serverId == null) {
            // Ещё не отправлена: правим локальную копию, создание уйдёт с новыми данными.
            return sendOrQueue(changed.copy(syncState = SyncState.PENDING_CREATE)) {
                apiCall { api.create(changed.toBody(changed.localId)) }
            }
        }
        return sendOrQueue(changed.copy(syncState = SyncState.PENDING_UPDATE)) {
            apiCall { api.update(serverId, changed.toBody(null)) }
        }
    }

    suspend fun cancel(localId: String): SaveOutcome? {
        val current = dao.get(localId) ?: throw notFound()
        val serverId = current.serverId
        if (serverId == null) {
            // Сервер о ней не знает — просто удаляем черновик из очереди.
            dao.delete(localId)
            return null
        }
        val cancelled = current.copy(
            status = LeaveStatus.CANCELLED, syncState = SyncState.PENDING_CANCEL, updatedAt = clock.now(),
            syncError = null, failedOperation = null,
        )
        return sendOrQueue(cancelled) { apiCall { api.cancel(serverId) } }
    }

    /** Убрать отклонённое сервером изменение: черновик удаляется, для отправленной заявки берётся версия с сервера. */
    suspend fun discardFailed(localId: String) {
        val current = dao.get(localId) ?: return
        val serverId = current.serverId
        if (serverId == null) {
            dao.delete(localId)
        } else {
            dao.upsert(apiCall { api.request(serverId) }.toEntity(current.isMine, current.localId))
        }
    }

    /** Повторить отклонённую операцию (например, после того как освободились даты). */
    suspend fun retryFailed(localId: String) {
        val current = dao.get(localId) ?: return
        val op = current.failedOperation ?: if (current.serverId == null) SyncState.PENDING_CREATE else SyncState.PENDING_UPDATE
        dao.upsert(current.copy(syncState = op, syncError = null, failedOperation = null))
        enqueueOutbox()
    }

    /**
     * Есть сеть — отправляем сразу: ошибки сервера (409, 422) возвращаются в форму исключением.
     * Нет сети или запрос оборвался — сохраняем в очередь и ставим воркер.
     */
    private suspend fun sendOrQueue(
        local: LeaveRequestEntity,
        send: suspend () -> LeaveRequestDto,
    ): SaveOutcome {
        if (connectivity.online) {
            try {
                val dto = send()
                dao.upsert(dto.toEntity(isMine = true, localId = local.localId))
                runCatching { refreshBalance() }
                return SaveOutcome.SENT
            } catch (e: ApiException) {
                if (!e.isConnectivity) throw e
            }
        }
        dao.upsert(local)
        enqueueOutbox()
        return SaveOutcome.QUEUED
    }

    /** Проход по очереди. Вызывается только из OutboxSyncWorker. */
    suspend fun processOutbox(): OutboxReport {
        var sent = 0
        val failed = mutableListOf<LeaveRequest>()
        for (item in dao.pending()) {
            try {
                val dto = when (item.syncState) {
                    SyncState.PENDING_CREATE -> apiCall { api.create(item.toBody(item.localId)) }
                    SyncState.PENDING_UPDATE -> apiCall { api.update(item.serverId!!, item.toBody(null)) }
                    SyncState.PENDING_CANCEL -> apiCall { api.cancel(item.serverId!!) }
                    else -> continue
                }
                dao.upsert(dto.toEntity(isMine = true, localId = item.localId))
                sent++
            } catch (e: ApiException) {
                when {
                    e.isConnectivity || e.kind == ApiException.Kind.SERVER ->
                        return OutboxReport(sent, failed, retryLater = true, unauthorized = false)
                    e.kind == ApiException.Kind.UNAUTHORIZED ->
                        return OutboxReport(sent, failed, retryLater = false, unauthorized = true)
                    else -> {
                        // Отмену сервер не принял (например, отпуск уже начался) — показываем статус с сервера.
                        val serverStatus = if (item.syncState == SyncState.PENDING_CANCEL && item.serverId != null) {
                            runCatching { apiCall { api.request(item.serverId) } }.getOrNull()?.toEntity(true)?.status
                        } else {
                            null
                        }
                        val marked = item.copy(
                            syncState = SyncState.FAILED,
                            failedOperation = item.syncState,
                            syncError = e.fieldErrors.values.firstOrNull() ?: e.message,
                            status = serverStatus ?: item.status,
                        )
                        dao.upsert(marked)
                        failed += marked.toDomain()
                    }
                }
            }
        }
        if (sent > 0) runCatching { refreshBalance() }
        return OutboxReport(sent, failed, retryLater = false, unauthorized = false)
    }

    suspend fun hasPending(): Boolean = dao.pending().isNotEmpty()

    // ---------- Согласование (только онлайн) ----------

    suspend fun review(serverId: Int, approve: Boolean, comment: String) {
        val dto = apiCall {
            api.review(serverId, LeaveReviewBody(if (approve) "APPROVED" else "REJECTED", comment.trim()))
        }
        mergeOne(dto, isMine = false)
    }

    private fun LeaveRequestEntity.toBody(clientId: String?) = LeaveRequestBody(
        type = type.name,
        startDate = startDate.toString(),
        endDate = endDate.toString(),
        reason = reason,
        clientId = clientId,
    )

    private fun notFound() = ApiException(ApiException.Kind.NOT_FOUND, "Заявка не найдена")
}
