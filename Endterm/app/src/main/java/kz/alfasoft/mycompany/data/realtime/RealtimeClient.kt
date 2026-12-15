package kz.alfasoft.mycompany.data.realtime

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.decodeFromJsonElement
import kz.alfasoft.mycompany.data.remote.dto.LeaveRequestDto
import kz.alfasoft.mycompany.data.remote.dto.NotificationDto
import kz.alfasoft.mycompany.data.remote.dto.RealtimeEnvelope
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import kotlin.math.min

/** Событие с сервера по WebSocket. */
sealed interface RealtimeEvent {
    data class NotificationCreated(val notification: NotificationDto) : RealtimeEvent
    data class LeaveRequestUpdated(val request: LeaveRequestDto) : RealtimeEvent
}

enum class RealtimeStatus { DISCONNECTED, CONNECTING, CONNECTED }

/**
 * WebSocket /ws?token=…: держит соединение, пока пользователь вошёл, приложение на экране и есть сеть.
 * При обрыве переподключается с растущей задержкой (1, 2, 4 … 30 с).
 */
class RealtimeClient(
    private val client: OkHttpClient,
    baseUrl: String,
    private val json: Json,
    private val scope: CoroutineScope,
    private val onEvent: suspend (RealtimeEvent) -> Unit,
    /** Сервер отверг токен при подключении: пусть REST-запрос проверит сессию и завершит её. */
    private val onUnauthorized: suspend () -> Unit,
) {
    private val wsUrl = baseUrl.trimEnd('/').replaceFirst("http", "ws") + "/ws"

    private val _status = MutableStateFlow(RealtimeStatus.DISCONNECTED)
    val status: StateFlow<RealtimeStatus> = _status.asStateFlow()

    private var socket: WebSocket? = null
    private var loop: Job? = null

    /** Подписывается на условия и сам подключается/отключается. */
    fun bind(token: StateFlow<String?>, foreground: StateFlow<Boolean>, online: StateFlow<Boolean>) {
        scope.launch {
            combine(token, foreground, online) { t, fg, net -> if (fg && net) t else null }
                .distinctUntilChanged()
                .collect { activeToken -> if (activeToken != null) start(activeToken) else stop() }
        }
    }

    private fun start(token: String) {
        stop()
        loop = scope.launch {
            var attempt = 0
            while (true) {
                _status.value = RealtimeStatus.CONNECTING
                val result = connectOnce(token) { attempt = 0 }
                _status.value = RealtimeStatus.DISCONNECTED
                if (result == CloseResult.UNAUTHORIZED) {
                    onUnauthorized()
                    return@launch
                }
                val backoff = min(30_000L, 1_000L shl min(attempt, 5))
                attempt++
                delay(backoff)
            }
        }
    }

    private fun stop() {
        loop?.cancel()
        loop = null
        socket?.close(1000, null)
        socket = null
        _status.value = RealtimeStatus.DISCONNECTED
    }

    private enum class CloseResult { CLOSED, UNAUTHORIZED }

    private suspend fun connectOnce(token: String, onOpen: () -> Unit): CloseResult {
        val done = kotlinx.coroutines.CompletableDeferred<CloseResult>()
        val request = Request.Builder().url("$wsUrl?token=$token").build()
        val ws = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                _status.value = RealtimeStatus.CONNECTED
                onOpen()
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                val event = parse(text) ?: return
                scope.launch { runCatching { onEvent(event) }.onFailure { Log.w(TAG, "event failed", it) } }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                done.complete(CloseResult.CLOSED)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                done.complete(if (response?.code == 401) CloseResult.UNAUTHORIZED else CloseResult.CLOSED)
            }
        })
        socket = ws
        return try {
            done.await()
        } finally {
            ws.cancel()
        }
    }

    private fun parse(text: String): RealtimeEvent? = runCatching {
        val envelope = json.decodeFromString<RealtimeEnvelope>(text)
        val data = envelope.data ?: return null
        when (envelope.type) {
            "notification.created" -> RealtimeEvent.NotificationCreated(json.decodeFromJsonElement(data))
            "leave_request.updated" -> RealtimeEvent.LeaveRequestUpdated(json.decodeFromJsonElement(data))
            else -> null
        }
    }.getOrNull()

    private companion object {
        const val TAG = "Realtime"
    }
}
