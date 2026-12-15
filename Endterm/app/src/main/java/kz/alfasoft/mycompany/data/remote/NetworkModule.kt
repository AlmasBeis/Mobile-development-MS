package kz.alfasoft.mycompany.data.remote

import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Response
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import java.util.concurrent.TimeUnit

object NetworkModule {
    val json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
        coerceInputValues = true
    }

    fun okHttp(auth: AuthInterceptor, logRequests: Boolean): OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        // WebSocket: пинг каждые 20 с, чтобы быстро замечать обрыв соединения.
        .pingInterval(20, TimeUnit.SECONDS)
        .addInterceptor(auth)
        .apply {
            if (logRequests) addInterceptor(HttpLoggingInterceptor().setLevel(HttpLoggingInterceptor.Level.BASIC))
        }
        .build()

    fun retrofit(baseUrl: String, client: OkHttpClient): Retrofit = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
        .build()
}

/**
 * Подставляет Bearer-токен и следит за 401.
 * Если сервер отверг именно текущий токен (истёк, отозван, аккаунт заблокирован), вызывает [onSessionRejected]:
 * приложение завершает сессию и показывает экран входа. Ответы на старый токен (например, после refresh)
 * сессию не завершают.
 */
class AuthInterceptor(
    private val currentToken: () -> String?,
    private val onSessionRejected: (token: String, code: String?) -> Unit,
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val publicAuthCall = original.url.encodedPath.let { it.endsWith("/auth/login") || it.endsWith("/auth/signup") }
        val token = if (publicAuthCall) null else currentToken()
        val request = if (token != null) {
            original.newBuilder().header("Authorization", "Bearer $token").build()
        } else {
            original
        }
        val response = chain.proceed(request)
        if (response.code == 401 && token != null) {
            val code = runCatching {
                Regex("\"code\"\\s*:\\s*\"([A-Z_]+)\"").find(response.peekBody(4096).string())?.groupValues?.get(1)
            }.getOrNull()
            onSessionRejected(token, code)
        }
        return response
    }
}
