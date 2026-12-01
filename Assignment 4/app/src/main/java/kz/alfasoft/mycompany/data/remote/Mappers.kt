package kz.alfasoft.mycompany.data.remote

import kz.alfasoft.mycompany.data.model.OrgDepartment
import kz.alfasoft.mycompany.data.model.StaffMember
import kz.alfasoft.mycompany.data.remote.dto.DepartmentDto
import kz.alfasoft.mycompany.data.remote.dto.EmployeeDto
import java.time.LocalDate

fun DepartmentDto.toDomain() = OrgDepartment(id = id, name = name, parentId = parentId)

fun EmployeeDto.toDomain() = StaffMember(
    id = id,
    firstName = firstName,
    lastName = lastName,
    middleName = middleName?.ifBlank { null },
    position = position,
    email = email,
    phone = phone?.ifBlank { null },
    hireDate = LocalDate.parse(hireDate.take(10)),
    departmentId = departmentId,
    managerId = managerId,
)
