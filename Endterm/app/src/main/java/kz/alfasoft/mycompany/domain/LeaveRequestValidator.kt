package kz.alfasoft.mycompany.domain

import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveStatus
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.domain.model.SyncState
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Данные формы заявки. */
data class LeaveDraft(
    val type: LeaveType,
    val startDate: LocalDate?,
    val endDate: LocalDate?,
    val reason: String,
) {
    val days: Int?
        get() = if (startDate != null && endDate != null && !endDate.isBefore(startDate)) {
            (ChronoUnit.DAYS.between(startDate, endDate) + 1).toInt()
        } else {
            null
        }
}

enum class LeaveField { TYPE, START, END, REASON }

/**
 * Проверка формы до отправки — те же правила, что на сервере, плюс правила, которые сервер не знает
 * (обязательная причина для отпуска за свой счёт). Работает и офлайн: остаток и пересечения
 * берутся из кэша, сервер всё равно перепроверит при синхронизации.
 */
object LeaveRequestValidator {
    const val MAX_DAYS = 90
    const val MAX_REASON = 500

    fun validate(
        draft: LeaveDraft,
        today: LocalDate,
        /** Доступный остаток ежегодного отпуска (null — баланс ещё не загружен). */
        available: Int?,
        myRequests: List<LeaveRequest>,
        editing: LeaveRequest? = null,
    ): Map<LeaveField, String> {
        val errors = linkedMapOf<LeaveField, String>()
        val start = draft.startDate
        val end = draft.endDate

        if (start == null) errors[LeaveField.START] = "Укажите дату начала"
        if (end == null) errors[LeaveField.END] = "Укажите дату окончания"

        if (start != null && draft.type != LeaveType.SICK && start.isBefore(today)) {
            errors[LeaveField.START] = "Отпуск нельзя оформить задним числом"
        }
        if (start != null && end != null) {
            if (end.isBefore(start)) {
                errors[LeaveField.END] = "Окончание раньше начала"
            } else {
                val days = draft.days ?: 0
                if (days > MAX_DAYS) errors[LeaveField.END] = "Не более $MAX_DAYS дней в одной заявке"

                if (draft.type == LeaveType.VACATION && available != null && start.year == today.year) {
                    // При редактировании своя же заявка уже учтена в резерве.
                    val own = editing?.takeIf { it.type == LeaveType.VACATION && it.status == LeaveStatus.PENDING }?.days ?: 0
                    val left = available + own
                    if (days > left) errors[LeaveField.END] = "Недостаточно дней: доступно $left"
                }

                overlap(start, end, myRequests, editing)?.let {
                    errors[LeaveField.START] = "Пересекается с заявкой на ${it.startDate}–${it.endDate}"
                }
            }
        }
        if (draft.type == LeaveType.UNPAID && draft.reason.isBlank()) {
            errors[LeaveField.REASON] = "Для отпуска за свой счёт укажите причину"
        }
        if (draft.reason.length > MAX_REASON) errors[LeaveField.REASON] = "Не более $MAX_REASON символов"
        return errors
    }

    /** Активная (на согласовании или согласованная) заявка на пересекающиеся даты, кроме редактируемой. */
    fun overlap(start: LocalDate, end: LocalDate, requests: List<LeaveRequest>, editing: LeaveRequest?): LeaveRequest? =
        requests.firstOrNull { r ->
            r.localId != editing?.localId &&
                (r.status == LeaveStatus.PENDING || r.status == LeaveStatus.APPROVED) &&
                r.syncState != SyncState.PENDING_CANCEL && r.syncState != SyncState.FAILED &&
                !r.startDate.isAfter(end) && !r.endDate.isBefore(start)
        }
}
