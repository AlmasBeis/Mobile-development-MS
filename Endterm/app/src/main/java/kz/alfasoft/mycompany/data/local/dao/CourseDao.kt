package kz.alfasoft.mycompany.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.alfasoft.mycompany.data.local.entity.CourseEntity
import kz.alfasoft.mycompany.data.local.entity.CourseWithEnrollment
import kz.alfasoft.mycompany.data.local.entity.EnrollmentEntity
import kz.alfasoft.mycompany.data.local.entity.EnrollmentWithCourse

@Dao
interface CourseDao {
    @Transaction
    @Query("SELECT * FROM courses ORDER BY title")
    fun observeCourses(): Flow<List<CourseWithEnrollment>>

    @Transaction
    @Query("SELECT * FROM courses WHERE id = :id")
    fun observeCourse(id: Int): Flow<CourseWithEnrollment?>

    @Transaction
    @Query("SELECT * FROM enrollments ORDER BY updatedAt DESC")
    fun observeMyEnrollments(): Flow<List<EnrollmentWithCourse>>

    @Upsert
    suspend fun upsertCourses(items: List<CourseEntity>)

    @Query("DELETE FROM courses WHERE id NOT IN (:keep)")
    suspend fun deleteCoursesExcept(keep: List<Int>)

    @Upsert
    suspend fun upsertEnrollments(items: List<EnrollmentEntity>)

    @Query("DELETE FROM enrollments")
    suspend fun clearEnrollments()

    @Query("SELECT id FROM courses")
    suspend fun courseIds(): List<Int>

    @Transaction
    suspend fun replaceCourses(courses: List<CourseEntity>, enrollments: List<EnrollmentEntity>?) {
        upsertCourses(courses)
        deleteCoursesExcept(courses.map { it.id })
        if (enrollments != null) replaceEnrollments(enrollments)
    }

    @Transaction
    suspend fun replaceEnrollments(items: List<EnrollmentEntity>) {
        clearEnrollments()
        val known = courseIds().toSet()
        upsertEnrollments(items.filter { it.courseId in known })
    }
}
