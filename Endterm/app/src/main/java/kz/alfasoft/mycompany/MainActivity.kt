package kz.alfasoft.mycompany

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow
import kz.alfasoft.mycompany.core.notifications.DeepLink
import kz.alfasoft.mycompany.ui.AppRoot
import kz.alfasoft.mycompany.ui.theme.MyCompanyTheme

class MainActivity : ComponentActivity() {
    /** Переход из системного уведомления; AppRoot обрабатывает и сбрасывает его. */
    private val deepLink = MutableStateFlow<DeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) deepLink.value = DeepLink.from(intent)
        setContent {
            MyCompanyTheme {
                AppRoot(deepLink = deepLink, onDeepLinkHandled = { deepLink.value = null })
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        DeepLink.from(intent)?.let { deepLink.value = it }
    }
}
