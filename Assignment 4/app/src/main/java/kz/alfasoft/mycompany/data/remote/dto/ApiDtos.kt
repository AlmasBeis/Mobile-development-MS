package kz.alfasoft.mycompany.data.remote.dto

import kotlinx.serialization.Serializable

@Serializable
data class ListResponse<T>(
    val items: List<T>,
    val total: Int,
)

/** `GET /api/departments`, `GET /api/departments/{id}`. */
@Serializable
data class DepartmentDto(
    val id: Int,
    val name: String,
    /** `null` — отдел верхнего уровня. */
    val parentId: Int? = null,
)

/** `GET /api/employees`, `GET /api/employees/{id}`. Даты приходят строками: `hireDate` — `YYYY-MM-DD`. */
@Serializable
data class EmployeeDto(
    val id: Int,
    val firstName: String,
    val lastName: String,
    val middleName: String? = null,
    val position: String,
    val email: String,
    val phone: String? = null,
    val hireDate: String,
    val departmentId: Int,
    /** `null` — у сотрудника нет руководителя (верх иерархии). */
    val managerId: Int? = null,
    val createdAt: String? = null,
)

/** Тело ошибки: `{ "error": { "code", "message", "details" } }`. */
@Serializable
data class ApiErrorResponse(val error: ApiErrorBody)

@Serializable
data class ApiErrorBody(
    val code: String,
    val message: String,
    val details: Map<String, String>? = null,
)
