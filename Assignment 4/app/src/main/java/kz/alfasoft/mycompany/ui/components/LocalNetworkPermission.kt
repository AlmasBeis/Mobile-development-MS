package kz.alfasoft.mycompany.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * Android 17 (API 37) защищает локальную сеть: без разрешения ACCESS_LOCAL_NETWORK
 * запросы на 10.0.2.2 и адреса вида 192.168.x.x молча отбрасываются и заканчиваются таймаутом.
 * API из hw3 работает локально, поэтому перед первым запросом спрашиваем пользователя.
 */
private const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"
private const val API_LOCAL_NETWORK_PROTECTION = 37

private fun Context.needsLocalNetworkPermission(): Boolean =
    Build.VERSION.SDK_INT >= API_LOCAL_NETWORK_PROTECTION &&
        ContextCompat.checkSelfPermission(this, LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED

class LocalNetworkAccess(private val context: Context, private val request: () -> Unit) {
    val isGranted: Boolean get() = !context.needsLocalNetworkPermission()

    /** Спросить разрешение, если его нет; иначе сразу [onReady]. */
    fun ensure(onReady: () -> Unit) = if (isGranted) onReady() else request()
}

/** Спрашивает разрешение при первом показе экрана и вызывает [onGranted], когда оно выдано. */
@Composable
fun rememberLocalNetworkAccess(onGranted: () -> Unit): LocalNetworkAccess {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) onGranted()
    }
    val access = remember(context) { LocalNetworkAccess(context) { launcher.launch(LOCAL_NETWORK) } }
    LaunchedEffect(access) {
        if (!access.isGranted) launcher.launch(LOCAL_NETWORK)
    }
    return access
}
