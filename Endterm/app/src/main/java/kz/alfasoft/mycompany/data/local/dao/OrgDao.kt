package kz.alfasoft.mycompany.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow
import kz.alfasoft.mycompany.data.local.entity.DepartmentEntity
import kz.alfasoft.mycompany.data.local.entity.DepartmentWithEmployees
import kz.alfasoft.mycompany.data.local.entity.EmployeeEntity
import kz.alfasoft.mycompany.data.local.entity.EmployeeWithRelations

@Dao
interface OrgDao {
    @Query("SELECT * FROM departments ORDER BY name")
    fun observeDepartments(): Flow<List<DepartmentEntity>>

    @Transaction
    @Query("SELECT * FROM departments ORDER BY name")
    fun observeDepartmentsWithEmployees(): Flow<List<DepartmentWithEmployees>>

    @Query("SELECT * FROM employees ORDER BY lastName, firstName")
    fun observeEmployees(): Flow<List<EmployeeEntity>>

    @Transaction
    @Query("SELECT * FROM employees WHERE id = :id")
    fun observeEmployee(id: Int): Flow<EmployeeWithRelations?>

    @Query("SELECT * FROM employees WHERE departmentId = :departmentId AND id <> :exceptId ORDER BY lastName")
    fun observeColleagues(departmentId: Int, exceptId: Int): Flow<List<EmployeeEntity>>

    @Query("SELECT COUNT(*) FROM employees")
    suspend fun employeesCount(): Int

    // Upsert, а не REPLACE: REPLACE удаляет строку, и внешний ключ с CASCADE удалил бы сотрудников отдела.
    @Upsert
    suspend fun upsertDepartments(items: List<DepartmentEntity>)

    @Upsert
    suspend fun upsertEmployees(items: List<EmployeeEntity>)

    @Query("DELETE FROM departments WHERE id NOT IN (:keep)")
    suspend fun deleteDepartmentsExcept(keep: List<Int>)

    @Query("DELETE FROM employees WHERE id NOT IN (:keep)")
    suspend fun deleteEmployeesExcept(keep: List<Int>)

    /** Полная замена справочника данными с сервера одной транзакцией: UI не увидит промежуточного состояния. */
    @Transaction
    suspend fun replaceAll(departments: List<DepartmentEntity>, employees: List<EmployeeEntity>) {
        upsertDepartments(departments)
        deleteDepartmentsExcept(departments.map { it.id })
        upsertEmployees(employees)
        deleteEmployeesExcept(employees.map { it.id })
    }

    /** После выхода контакты коллег не должны оставаться на устройстве гостя. */
    @Query("UPDATE employees SET email = NULL, phone = NULL")
    suspend fun clearContacts()
}
