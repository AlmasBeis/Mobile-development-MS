package kz.alfasoft.mycompany.data.model

import java.time.LocalDate
data class OrgDepartment(val id: Int, val name: String, val parentId: Int? = null)

data class StaffMember(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String? = null,
    val position: String,
    val email: String,
    val phone: String? = null,
    val hireDate: LocalDate,
    val departmentId: Int,
    val managerId: Int? = null,
) {
    val fullName: String get() = listOfNotNull(lastName, firstName, middleName).joinToString(" ")
    val displayName: String get() = "$firstName $lastName"
    val initials: String get() = "${lastName.firstOrNull() ?: ' '}${firstName.firstOrNull() ?: ' '}".trim()
}

/** Отдел и его сотрудники, для списка с заголовками. */
data class DepartmentGroup(val department: OrgDepartment, val employees: List<StaffMember>)

/** Карточка сотрудника: он сам, отдел, руководитель, подчинённые и коллеги по отделу. */
data class StaffProfile(
    val member: StaffMember,
    val department: OrgDepartment,
    val manager: StaffMember?,
    val subordinates: List<StaffMember>,
    val colleagues: List<StaffMember>,
)
