package kz.alfasoft.mycompany.data.repo

import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kz.alfasoft.mycompany.core.SessionStore
import kz.alfasoft.mycompany.data.local.dao.CourseDao
import kz.alfasoft.mycompany.data.remote.CourseApi
import kz.alfasoft.mycompany.data.remote.MeApi
import kz.alfasoft.mycompany.data.remote.apiCall
import kz.alfasoft.mycompany.data.remote.dto.EnrollmentStatusRequest
import kz.alfasoft.mycompany.data.toDomain
import kz.alfasoft.mycompany.data.toEntity
import kz.alfasoft.mycompany.domain.model.Course
import kz.alfasoft.mycompany.domain.model.Enrollment
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus

/** Каталог курсов (доступен гостю) и моё обучение (после входа). */
class CourseRepository(
    private val api: CourseApi,
    private val meApi: MeApi,
    private val dao: CourseDao,
    private val store: SessionStore,
    private val cache: CacheTimestamps,
) {
    val courses: Flow<List<Course>> = dao.observeCourses().map { list -> list.map { it.toDomain() } }

    val myEnrollments: Flow<List<Enrollment>> = dao.observeMyEnrollments().map { list -> list.map { it.toDomain() } }

    fun course(id: Int): Flow<Course?> = dao.observeCourse(id).map { it?.toDomain() }

    /** Курсы и, если пользователь вошёл, его записи — одной транзакцией. */
    suspend fun refresh(force: Boolean) = cache.refresh(CacheTimestamps.COURSES, force) {
        val signedIn = store.cachedToken != null
        coroutineScope {
            val courses = async { apiCall { api.courses() }.items }
            val enrollments = if (signedIn) async { apiCall { meApi.enrollments() }.items } else null
            dao.replaceCourses(
                courses = courses.await().map { it.toEntity() },
                enrollments = enrollments?.await()?.map { it.toEntity() } ?: emptyList(),
            )
        }
    }

    suspend fun enroll(courseId: Int) {
        val enrollment = apiCall { api.enroll(courseId) }
        val course = apiCall { api.course(courseId) }
        dao.upsertCourses(listOf(course.toEntity()))
        dao.upsertEnrollments(listOf(enrollment.toEntity()))
    }

    suspend fun drop(enrollmentId: Int, courseId: Int) {
        val enrollment = apiCall { api.updateEnrollment(enrollmentId, EnrollmentStatusRequest(EnrollmentStatus.DROPPED.name)) }
        dao.upsertEnrollments(listOf(enrollment.toEntity()))
        runCatching { apiCall { api.course(courseId) } }.getOrNull()?.let { dao.upsertCourses(listOf(it.toEntity())) }
    }
}
