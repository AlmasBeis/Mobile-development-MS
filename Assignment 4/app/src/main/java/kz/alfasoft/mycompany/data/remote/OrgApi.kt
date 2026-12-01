package kz.alfasoft.mycompany.data.remote

import kz.alfasoft.mycompany.data.remote.dto.DepartmentDto
import kz.alfasoft.mycompany.data.remote.dto.EmployeeDto
import kz.alfasoft.mycompany.data.remote.dto.ListResponse
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface OrgApi {
    @GET("api/departments")
    suspend fun departments(): ListResponse<DepartmentDto>

    @GET("api/departments/{id}")
    suspend fun department(@Path("id") id: Int): DepartmentDto

    @GET("api/employees")
    suspend fun employees(
        @Query("q") query: String? = null,
        @Query("departmentId") departmentId: Int? = null,
        @Query("managerId") managerId: Int? = null,
    ): ListResponse<EmployeeDto>

    @GET("api/employees/{id}")
    suspend fun employee(@Path("id") id: Int): EmployeeDto
}
