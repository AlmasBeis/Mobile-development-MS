package kz.alfasoft.mycompany.ui.leave

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.data.repo.SaveOutcome
import kz.alfasoft.mycompany.domain.LeaveDraft
import kz.alfasoft.mycompany.domain.LeaveField
import kz.alfasoft.mycompany.domain.LeaveRequestValidator
import kz.alfasoft.mycompany.domain.model.LeaveRequest
import kz.alfasoft.mycompany.domain.model.LeaveType
import kz.alfasoft.mycompany.ui.navigation.LeaveFormRoute
import java.time.LocalDate

data class LeaveFormState(
    val isEdit: Boolean = false,
    val draft: LeaveDraft = LeaveDraft(LeaveType.VACATION, null, null, ""),
    val errors: Map<LeaveField, String> = emptyMap(),
    val formError: String? = null,
    val available: Int? = null,
    val online: Boolean = true,
    val submitting: Boolean = false,
    val today: LocalDate = LocalDate.now(),
    val done: Boolean = false,
) {
    /** Сколько дней останется после согласования (только ежегодный отпуск). */
    val remainingAfter: Int?
        get() = if (draft.type == LeaveType.VACATION) draft.days?.let { d -> available?.let { it - d } } else null
}

/**
 * Форма заявки: создание и изменение. Значения полей хранятся в SavedStateHandle и переживают
 * поворот экрана и смерть процесса. Проверка — до отправки (LeaveRequestValidator), а ошибки
 * сервера (409 пересечение, 422) раскладываются по полям.
 */
class LeaveFormViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    private val localId = saved.toRoute<LeaveFormRoute>().localId
    private val repo = container.leaveRepository
    private var editing: LeaveRequest? = null
    private val messages = container.messages

    private val form = MutableStateFlow(
        FormValues(
            type = saved.get<String>(KEY_TYPE)?.let(LeaveType::valueOf) ?: LeaveType.VACATION,
            start = saved.get<String>(KEY_START)?.let(LocalDate::parse),
            end = saved.get<String>(KEY_END)?.let(LocalDate::parse),
            reason = saved.get<String>(KEY_REASON) ?: "",
        ),
    )
    private val errors = MutableStateFlow<Map<LeaveField, String>>(emptyMap())
    private val formError = MutableStateFlow<String?>(null)
    private val submitting = MutableStateFlow(false)
    private val done = MutableStateFlow(false)

    val state: StateFlow<LeaveFormState> = combine(
        combine(form, errors, formError) { f, e, fe -> Triple(f, e, fe) },
        repo.balance,
        container.connectivity.isOnline,
        submitting,
        done,
    ) { (f, e, fe), balance, online, isSubmitting, isDone ->
        LeaveFormState(
            isEdit = localId != null,
            draft = LeaveDraft(f.type, f.start, f.end, f.reason),
            errors = e,
            formError = fe,
            available = balance?.available,
            online = online,
            submitting = isSubmitting,
            today = container.clock.today(),
            done = isDone,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LeaveFormState(isEdit = localId != null))

    init {
        if (localId != null) {
            viewModelScope.launch {
                val request = repo.request(localId).first() ?: return@launch
                editing = request
                // Подставляем значения заявки, только если форму ещё не трогали (после поворота они уже в SavedStateHandle).
                if (!saved.contains(KEY_TYPE)) {
                    setForm(FormValues(request.type, request.startDate, request.endDate, request.reason))
                }
            }
        }
    }

    fun onType(type: LeaveType) = change(LeaveField.TYPE) { copy(type = type) }

    fun onStart(date: LocalDate) = change(LeaveField.START) {
        // Окончание раньше нового начала — сдвигаем его, чтобы не заставлять пользователя исправлять вручную.
        copy(start = date, end = end?.takeIf { !it.isBefore(date) } ?: date)
    }

    fun onEnd(date: LocalDate) = change(LeaveField.END) { copy(end = date) }

    fun onReason(text: String) {
        if (text.length <= LeaveRequestValidator.MAX_REASON) change(LeaveField.REASON) { copy(reason = text) }
    }

    private fun change(field: LeaveField, transform: FormValues.() -> FormValues) {
        setForm(form.value.transform())
        errors.update { it - field }
        formError.value = null
    }

    private fun setForm(values: FormValues) {
        form.value = values
        saved[KEY_TYPE] = values.type.name
        saved[KEY_START] = values.start?.toString()
        saved[KEY_END] = values.end?.toString()
        saved[KEY_REASON] = values.reason
    }

    fun submit() {
        if (submitting.value) return
        viewModelScope.launch {
            val current = state.value
            val user = container.authRepository.currentUser
            val employee = user?.employee
            if (employee == null) {
                formError.value = "К аккаунту не привязана карточка сотрудника"
                return@launch
            }
            val mine = repo.myRequests.first()
            val validation = LeaveRequestValidator.validate(current.draft, current.today, current.available, mine, editing)
            if (validation.isNotEmpty()) {
                errors.value = validation
                return@launch
            }
            submitting.value = true
            try {
                val outcome = if (localId == null) {
                    repo.create(current.draft, employee.id, "${employee.lastName} ${employee.firstName}", employee.position)
                } else {
                    repo.update(localId, current.draft)
                }
                messages.send(
                    when (outcome) {
                        SaveOutcome.SENT -> if (localId == null) "Заявка отправлена руководителю" else "Изменения сохранены"
                        SaveOutcome.QUEUED -> "Нет сети: заявка сохранена и уйдёт автоматически"
                    },
                )
                done.value = true
            } catch (e: ApiException) {
                errors.value = e.fieldErrors.mapNotNull { (key, message) -> fieldOf(key)?.let { it to message } }.toMap()
                formError.value = if (errors.value.isEmpty()) e.message else null
            } finally {
                submitting.value = false
            }
        }
    }

    private fun fieldOf(key: String) = when (key) {
        "type" -> LeaveField.TYPE
        "startDate" -> LeaveField.START
        "endDate" -> LeaveField.END
        "reason" -> LeaveField.REASON
        else -> null
    }

    private data class FormValues(val type: LeaveType, val start: LocalDate?, val end: LocalDate?, val reason: String)

    private companion object {
        const val KEY_TYPE = "type"
        const val KEY_START = "start"
        const val KEY_END = "end"
        const val KEY_REASON = "reason"
    }
}
