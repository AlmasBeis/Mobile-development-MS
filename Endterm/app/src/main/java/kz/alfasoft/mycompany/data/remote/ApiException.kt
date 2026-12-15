package kz.alfasoft.mycompany.data.remote

import kotlinx.coroutines.CancellationException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kz.alfasoft.mycompany.data.remote.dto.ApiErrorResponse
import retrofit2.HttpException
import java.io.IOException
import java.io.InterruptedIOException

/** Единая ошибка сетевого слоя: UI показывает [message], формы — [fieldErrors] по полям. */
class ApiException(
    val kind: Kind,
    message: String,
    val status: Int? = null,
    val code: String? = null,
    val fieldErrors: Map<String, String> = emptyMap(),
    cause: Throwable? = null,
) : Exception(message, cause) {

    enum class Kind { NETWORK, TIMEOUT, UNAUTHORIZED, FORBIDDEN, NOT_FOUND, CONFLICT, VALIDATION, SERVER, PARSE, UNKNOWN }

    /** Ошибка связи: запрос можно повторить позже, данные — сохранить в офлайн-очередь. */
    val isConnectivity: Boolean get() = kind == Kind.NETWORK || kind == Kind.TIMEOUT

    /** Сервер отверг данные (их надо исправить), а не просто не ответил. */
    val isRejected: Boolean get() = kind in setOf(Kind.VALIDATION, Kind.CONFLICT, Kind.FORBIDDEN, Kind.NOT_FOUND)
}

/** Выполняет запрос и переводит любую ошибку в [ApiException]. Отмену корутины не трогает. */
suspend fun <T> apiCall(block: suspend () -> T): T = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    throw e.toApiException(NetworkModule.json)
}

fun Throwable.toApiException(json: Json): ApiException = when (this) {
    is ApiException -> this
    is HttpException -> fromHttp(this, json)
    is InterruptedIOException -> ApiException(ApiException.Kind.TIMEOUT, "Сервер не ответил вовремя. Попробуйте ещё раз", cause = this)
    is IOException -> ApiException(ApiException.Kind.NETWORK, "Нет связи с сервером. Проверьте интернет", cause = this)
    is SerializationException, is IllegalArgumentException ->
        ApiException(ApiException.Kind.PARSE, "Сервер вернул данные в неожиданном формате", cause = this)
    else -> ApiException(ApiException.Kind.UNKNOWN, message ?: "Неизвестная ошибка", cause = this)
}

private fun fromHttp(e: HttpException, json: Json): ApiException {
    val status = e.code()
    val body = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val error = body?.let { runCatching { json.decodeFromString<ApiErrorResponse>(it).error }.getOrNull() }
    val details = error?.details.orEmpty()
        .mapNotNull { (k, v) -> (v as? JsonPrimitive)?.takeIf { it.isString }?.content?.let { k to it } }
        .toMap()
    val kind = when (status) {
        401 -> ApiException.Kind.UNAUTHORIZED
        403 -> ApiException.Kind.FORBIDDEN
        404 -> ApiException.Kind.NOT_FOUND
        409 -> ApiException.Kind.CONFLICT
        400, 422 -> ApiException.Kind.VALIDATION
        in 500..599 -> ApiException.Kind.SERVER
        else -> ApiException.Kind.UNKNOWN
    }
    val message = error?.message?.takeIf { it.isNotBlank() } ?: when (kind) {
        ApiException.Kind.SERVER -> "Ошибка сервера ($status). Попробуйте позже"
        ApiException.Kind.NOT_FOUND -> "Не найдено"
        ApiException.Kind.FORBIDDEN -> "Недостаточно прав"
        else -> "Ошибка запроса ($status)"
    }
    // Для 409 с details показываем конкретную причину (например, «На эти даты уже есть заявка»).
    return ApiException(kind, message, status, error?.code, details, e)
}
