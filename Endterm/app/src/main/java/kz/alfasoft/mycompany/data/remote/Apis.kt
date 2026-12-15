package kz.alfasoft.mycompany.data.remote

import kz.alfasoft.mycompany.data.remote.dto.AuthResponse
import kz.alfasoft.mycompany.data.remote.dto.CourseDto
import kz.alfasoft.mycompany.data.remote.dto.DashboardDto
import kz.alfasoft.mycompany.data.remote.dto.DepartmentDto
import kz.alfasoft.mycompany.data.remote.dto.EmployeeDto
import kz.alfasoft.mycompany.data.remote.dto.EnrollmentDto
import kz.alfasoft.mycompany.data.remote.dto.EnrollmentStatusRequest
import kz.alfasoft.mycompany.data.remote.dto.ItemsDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveBalanceDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestBody
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestDto
import kz.alfasoft.mycompany.data.remote.dto.LeaveReviewBody
import kz.alfasoft.mycompany.data.remote.dto.LoginRequest
import kz.alfasoft.mycompany.data.remote.dto.NotificationsPageDto
import kz.alfasoft.mycompany.data.remote.dto.PageDto
import kz.alfasoft.mycompany.data.remote.dto.PasswordChangeRequest
import kz.alfasoft.mycompany.data.remote.dto.ProfileUpdateRequest
import kz.alfasoft.mycompany.data.remote.dto.SignupRequest
import kz.alfasoft.mycompany.data.remote.dto.UserDto
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface AuthApi {
    @POST("api/auth/login")
    suspend fun login(@Body body: LoginRequest): AuthResponse

    @POST("api/auth/signup")
    suspend fun signup(@Body body: SignupRequest): AuthResponse

    @POST("api/auth/refresh")
    suspend fun refresh(): AuthResponse

    @POST("api/auth/logout")
    suspend fun logout()
}

interface MeApi {
    @GET("api/me")
    suspend fun me(): UserDto

    @PATCH("api/me")
    suspend fun updateProfile(@Body body: ProfileUpdateRequest): UserDto

    @PATCH("api/me/password")
    suspend fun changePassword(@Body body: PasswordChangeRequest)

    @GET("api/me/enrollments")
    suspend fun enrollments(@Query("limit") limit: Int = 100): PageDto<EnrollmentDto>

    @GET("api/me/leave-requests")
    suspend fun leaveRequests(
        @Query("updatedSince") updatedSince: String? = null,
        @Query("limit") limit: Int = 100,
    ): PageDto<LeaveRequestDto>

    @GET("api/me/leave-balance")
    suspend fun leaveBalance(): LeaveBalanceDto

    @GET("api/me/notifications")
    suspend fun notifications(
        @Query("since") since: String? = null,
        @Query("limit") limit: Int = 50,
    ): NotificationsPageDto

    @PATCH("api/me/notifications/{id}/read")
    suspend fun markNotificationRead(@Path("id") id: Int)

    @POST("api/me/notifications/read-all")
    suspend fun markAllNotificationsRead()
}

interface OrgApi {
    @GET("api/departments/tree")
    suspend fun departmentTree(): List<DepartmentDto>

    @GET("api/employees")
    suspend fun employees(@Query("limit") limit: Int = 100, @Query("page") page: Int = 1): PageDto<EmployeeDto>

    @GET("api/employees/{id}")
    suspend fun employee(@Path("id") id: Int): EmployeeDto

    @GET("api/employees/{id}/subordinates")
    suspend fun subordinates(@Path("id") id: Int): ItemsDto<EmployeeDto>

    @GET("api/stats/dashboard")
    suspend fun dashboard(): DashboardDto
}

interface CourseApi {
    @GET("api/courses")
    suspend fun courses(@Query("limit") limit: Int = 100, @Query("page") page: Int = 1): PageDto<CourseDto>

    @GET("api/courses/{id}")
    suspend fun course(@Path("id") id: Int): CourseDto

    @POST("api/courses/{id}/enroll")
    suspend fun enroll(@Path("id") id: Int): EnrollmentDto

    @PATCH("api/enrollments/{id}")
    suspend fun updateEnrollment(@Path("id") id: Int, @Body body: EnrollmentStatusRequest): EnrollmentDto
}

interface LeaveApi {
    @GET("api/leave-requests")
    suspend fun teamRequests(
        @Query("status") status: String? = null,
        @Query("sort") sort: String = "createdAt",
        @Query("order") order: String = "desc",
        @Query("limit") limit: Int = 100,
    ): PageDto<LeaveRequestDto>

    @GET("api/leave-requests/{id}")
    suspend fun request(@Path("id") id: Int): LeaveRequestDto

    @POST("api/leave-requests")
    suspend fun create(@Body body: LeaveRequestBody): LeaveRequestDto

    @PUT("api/leave-requests/{id}")
    suspend fun update(@Path("id") id: Int, @Body body: LeaveRequestBody): LeaveRequestDto

    @PATCH("api/leave-requests/{id}/cancel")
    suspend fun cancel(@Path("id") id: Int): LeaveRequestDto

    @PATCH("api/leave-requests/{id}/review")
    suspend fun review(@Path("id") id: Int, @Body body: LeaveReviewBody): LeaveRequestDto
}
