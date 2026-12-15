package kz.alfasoft.mycompany.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import kz.alfasoft.mycompany.domain.model.EnrollmentStatus
import java.time.Instant

@Entity(tableName = "courses")
data class CourseEntity(
    @PrimaryKey val id: Int,
    val title: String,
    val description: String,
    val category: String,
    val hours: Int,
    val enrolledCount: Int,
    val completedCount: Int,
    val avgScore: Double?,
)

/** Запись текущего пользователя на курс (не больше одной на курс). */
@Entity(
    tableName = "enrollments",
    foreignKeys = [
        ForeignKey(
            entity = CourseEntity::class,
            parentColumns = ["id"],
            childColumns = ["courseId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["courseId"], unique = true)],
)
data class EnrollmentEntity(
    @PrimaryKey val id: Int,
    val courseId: Int,
    val status: EnrollmentStatus,
    val score: Int?,
    val updatedAt: Instant,
)

/** one-to-one: курс → моя запись (или null). */
data class CourseWithEnrollment(
    @Embedded val course: CourseEntity,
    @Relation(parentColumn = "id", entityColumn = "courseId")
    val enrollment: EnrollmentEntity?,
)

data class EnrollmentWithCourse(
    @Embedded val enrollment: EnrollmentEntity,
    @Relation(parentColumn = "courseId", entityColumn = "id")
    val course: CourseEntity,
)
