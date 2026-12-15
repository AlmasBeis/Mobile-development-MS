package kz.alfasoft.mycompany.ui.courses

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.AppContainer
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.domain.model.AuthState
import kz.alfasoft.mycompany.domain.model.Course
import kz.alfasoft.mycompany.domain.model.Enrollment
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import kz.alfasoft.mycompany.domain.model.User
import kz.alfasoft.mycompany.ui.Loadable
import kz.alfasoft.mycompany.ui.Refresher
import kz.alfasoft.mycompany.ui.navigation.CourseRoute
import kz.alfasoft.mycompany.ui.toLoadable

data class CoursesState(
    val query: String = "",
    val category: String? = null,
    val categories: List<String> = emptyList(),
    val user: User? = null,
    val courses: Loadable<List<Course>> = Loadable(),
)

class CoursesViewModel(private val container: AppContainer, private val saved: SavedStateHandle) : ViewModel() {
    private val refresher = Refresher(viewModelScope)
    private val query = saved.getStateFlow(KEY_QUERY, "")
    private val category = saved.getStateFlow<String?>(KEY_CATEGORY, null)

    val state: StateFlow<CoursesState> = combine(
        container.courseRepository.courses,
        query,
        category,
        container.authRepository.authState,
        refresher.status,
    ) { courses, q, cat, auth, status ->
        val filtered = courses.filter { c ->
            (cat == null || c.category == cat) &&
                (q.isBlank() || c.title.contains(q.trim(), ignoreCase = true) || c.description.contains(q.trim(), ignoreCase = true))
        }
        CoursesState(
            query = q,
            category = cat,
            categories = courses.map { it.category }.distinct().sorted(),
            user = (auth as? AuthState.Authenticated)?.user,
            courses = status.toLoadable(filtered, isEmpty = courses.isEmpty()).let {
                // Каталог есть, но фильтр ничего не нашёл — это не «пустой каталог», а пустой результат.
                if (courses.isNotEmpty()) it.copy(data = filtered) else it
            },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CoursesState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.courseRepository.refresh(force) }

    fun onQuery(value: String) { saved[KEY_QUERY] = value }
    fun onCategory(value: String?) { saved[KEY_CATEGORY] = if (category.value == value) null else value }

    private companion object {
        const val KEY_QUERY = "query"
        const val KEY_CATEGORY = "category"
    }
}

data class CourseDetailState(
    val course: Loadable<Course> = Loadable(),
    val user: User? = null,
    val busy: Boolean = false,
    val online: Boolean = true,
)

class CourseDetailViewModel(private val container: AppContainer, saved: SavedStateHandle) : ViewModel() {
    private val id = saved.toRoute<CourseRoute>().id
    private val refresher = Refresher(viewModelScope)
    private val busy = MutableStateFlow(false)
    private val messages = container.messages

    val state: StateFlow<CourseDetailState> = combine(
        container.courseRepository.course(id),
        container.authRepository.authState,
        refresher.status,
        busy,
        container.connectivity.isOnline,
    ) { course, auth, status, isBusy, online ->
        CourseDetailState(
            course = status.toLoadable(course, isEmpty = course == null),
            user = (auth as? AuthState.Authenticated)?.user,
            busy = isBusy,
            online = online,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CourseDetailState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.courseRepository.refresh(force) }

    fun enroll() = action("Вы записаны на курс") { container.courseRepository.enroll(id) }

    fun drop(enrollmentId: Int) = action("Запись отменена") { container.courseRepository.drop(enrollmentId, id) }

    private fun action(success: String, block: suspend () -> Unit) {
        if (busy.value) return
        viewModelScope.launch {
            busy.value = true
            try {
                block()
                messages.send(success)
            } catch (e: ApiException) {
                messages.send(if (e.isConnectivity) "Нет сети: запись на курс доступна только онлайн" else e.message ?: "Ошибка")
            } finally {
                busy.value = false
            }
        }
    }
}

enum class LearningFilter(val label: String, val status: EnrollmentStatus) {
    ACTIVE("В процессе", EnrollmentStatus.ENROLLED),
    DONE("Пройдены", EnrollmentStatus.COMPLETED),
    DROPPED("Отменённые", EnrollmentStatus.DROPPED),
}

data class MyLearningState(
    val filter: LearningFilter = LearningFilter.ACTIVE,
    val counts: Map<LearningFilter, Int> = emptyMap(),
    val items: Loadable<List<Enrollment>> = Loadable(),
    val busyId: Int? = null,
)

class MyLearningViewModel(private val container: AppContainer) : ViewModel() {
    private val refresher = Refresher(viewModelScope)
    private val filter = MutableStateFlow(LearningFilter.ACTIVE)
    private val busyId = MutableStateFlow<Int?>(null)
    private val messages = container.messages

    val state: StateFlow<MyLearningState> = combine(
        container.courseRepository.myEnrollments,
        filter,
        refresher.status,
        busyId,
    ) { items, f, status, busy ->
        val shown = items.filter { it.status == f.status }
        MyLearningState(
            filter = f,
            counts = LearningFilter.entries.associateWith { lf -> items.count { it.status == lf.status } },
            items = status.toLoadable(shown, isEmpty = items.isEmpty()).let { if (items.isNotEmpty()) it.copy(data = shown) else it },
            busyId = busy,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), MyLearningState())

    init {
        refresh(force = false)
    }

    fun refresh(force: Boolean = true) = refresher.launch { container.courseRepository.refresh(force) }

    fun onFilter(value: LearningFilter) { filter.value = value }

    fun drop(item: Enrollment) {
        if (busyId.value != null) return
        viewModelScope.launch {
            busyId.value = item.id
            try {
                container.courseRepository.drop(item.id, item.courseId)
                messages.send("Вы отказались от курса «${item.courseTitle}»")
            } catch (e: ApiException) {
                messages.send(e.message ?: "Ошибка")
            } finally {
                busyId.value = null
            }
        }
    }
}
