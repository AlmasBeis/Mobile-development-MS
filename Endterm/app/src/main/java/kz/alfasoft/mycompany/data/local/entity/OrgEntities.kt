package kz.alfasoft.mycompany.data.local.entity

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

@Entity(tableName = "departments")
data class DepartmentEntity(
    @PrimaryKey val id: Int,
    val name: String,
    val description: String,
    val parentId: Int?,
    val employeesCount: Int,
)

/** Сотрудник справочника. Отдел — внешний ключ, руководитель — ссылка на ту же таблицу (связь через @Relation). */
@Entity(
    tableName = "employees",
    foreignKeys = [
        ForeignKey(
            entity = DepartmentEntity::class,
            parentColumns = ["id"],
            childColumns = ["departmentId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("departmentId"), Index("managerId")],
)
data class EmployeeEntity(
    @PrimaryKey val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String?,
    val position: String,
    /** null, если данные загружены гостем: контакты доступны только после входа. */
    val email: String?,
    val phone: String?,
    val hireDate: LocalDate,
    val departmentId: Int,
    val departmentName: String,
    val managerId: Int?,
    val managerName: String?,
    val subordinatesCount: Int,
)

/** one-to-many: отдел → сотрудники. */
data class DepartmentWithEmployees(
    @Embedded val department: DepartmentEntity,
    @Relation(parentColumn = "id", entityColumn = "departmentId")
    val employees: List<EmployeeEntity>,
)

/** Карточка сотрудника: отдел, руководитель и подчинённые (self-relation по managerId). */
data class EmployeeWithRelations(
    @Embedded val employee: EmployeeEntity,
    @Relation(parentColumn = "departmentId", entityColumn = "id")
    val department: DepartmentEntity?,
    @Relation(parentColumn = "managerId", entityColumn = "id")
    val manager: EmployeeEntity?,
    @Relation(parentColumn = "id", entityColumn = "managerId")
    val subordinates: List<EmployeeEntity>,
)
