package kz.alfasoft.mycompany.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kz.alfasoft.mycompany.data.remote.ApiException
import kz.alfasoft.mycompany.ui.components.ErrorState

/**
 * Данные экрана из кэша (Room) + состояние сетевого обновления.
 * data == null — кэш пуст; ошибка при непустом кэше показывается сообщением, а данные остаются на экране.
 */
data class Loadable<T>(
    val data: T? = null,
    val refreshing: Boolean = false,
    val error: String? = null,
    val offline: Boolean = false,
)

/** Состояние сетевого обновления экрана. [attempted] — загрузка хотя бы раз завершилась (успешно или нет). */
data class RefreshStatus(
    val refreshing: Boolean = false,
    val error: ApiException? = null,
    val attempted: Boolean = false,
)

/** Загрузка с сервера для ViewModel: флаг обновления и ошибка. Данные сами придут из Room через Flow. */
class Refresher(private val scope: CoroutineScope) {
    private val _status = MutableStateFlow(RefreshStatus())
    val status: StateFlow<RefreshStatus> = _status.asStateFlow()

    fun launch(block: suspend () -> Unit) {
        scope.launch {
            _status.value = _status.value.copy(refreshing = true)
            val error = try {
                block()
                null
            } catch (e: ApiException) {
                e
            }
            _status.value = RefreshStatus(refreshing = false, error = error, attempted = true)
        }
    }
}

/**
 * Собирает [Loadable] из данных кэша и статуса загрузки. Пустой кэш до первой загрузки — это ещё не
 * «пусто», а скелетон: так экран не мигает пустым состоянием при первом запуске.
 */
fun <T : Any> RefreshStatus.toLoadable(data: T?, isEmpty: Boolean): Loadable<T> = Loadable(
    data = if (isEmpty && (refreshing || !attempted || error != null)) null else data,
    refreshing = refreshing,
    error = error?.message,
    offline = error?.isConnectivity == true,
)

/** Одноразовые сообщения из ViewModel («Заявка отправлена»). */
class UiMessages {
    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()
    fun send(message: String) { _messages.tryEmit(message) }
}

private enum class Phase { SKELETON, ERROR, EMPTY, CONTENT }

/**
 * Четыре состояния экрана: первая загрузка (скелетон), ошибка без данных, пусто и контент.
 * Смена состояния анимируется.
 */
@Composable
fun <T> LoadableContent(
    state: Loadable<T>,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    isEmpty: (T) -> Boolean = { false },
    skeleton: @Composable () -> Unit,
    empty: @Composable () -> Unit = {},
    content: @Composable (T) -> Unit,
) {
    val data = state.data
    val phase = when {
        data != null && isEmpty(data) -> Phase.EMPTY
        data != null -> Phase.CONTENT
        state.error != null && !state.refreshing -> Phase.ERROR
        else -> Phase.SKELETON
    }
    AnimatedContent(
        targetState = phase,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        modifier = modifier,
        label = "loadable",
    ) { current ->
        when (current) {
            Phase.SKELETON -> skeleton()
            Phase.ERROR -> ErrorState(state.error.orEmpty(), onRetry, offline = state.offline)
            Phase.EMPTY -> empty()
            Phase.CONTENT -> state.data?.let { content(it) } ?: skeleton()
        }
    }
}
