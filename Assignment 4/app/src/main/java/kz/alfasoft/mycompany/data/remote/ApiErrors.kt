package kz.alfasoft.mycompany.data.remote

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kz.alfasoft.mycompany.data.remote.dto.ApiErrorResponse
import retrofit2.HttpException
import java.io.IOException

class ApiException(message: String, cause: Throwable? = null) : Exception(message, cause)

internal fun Throwable.toApiException(json: Json): ApiException = when (this) {
    is ApiException -> this
    is HttpException -> ApiException(httpMessage(json), this)
    is IOException -> ApiException("Нет связи с сервером. Проверьте, что API запущен.", this)
    is SerializationException, is IllegalArgumentException ->
        ApiException("Сервер вернул данные в неожиданном формате.", this)
    else -> ApiException("Не удалось загрузить данные.", this)
}

private fun HttpException.httpMessage(json: Json): String {
    val body = runCatching { response()?.errorBody()?.string() }.getOrNull()
    val fromApi = body?.let { runCatching { json.decodeFromString<ApiErrorResponse>(it).error.message }.getOrNull() }
    return when {
        !fromApi.isNullOrBlank() -> fromApi
        code() == 404 -> "Не найдено."
        code() >= 500 -> "Ошибка сервера (${code()}). Попробуйте позже."
        else -> "Ошибка запроса (${code()})."
    }
}
