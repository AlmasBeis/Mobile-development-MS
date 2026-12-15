package kz.alfasoft.mycompany

import android.app.Application
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import kotlinx.coroutines.runBlocking

class MyCompanyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifier.createChannels()
        // Токен нужен OkHttp синхронно уже в первом запросе; чтение DataStore занимает миллисекунды.
        runBlocking { container.sessionStore.load() }

        // WebSocket держим только пока приложение на экране; в фоне работает WorkManager.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.setForeground(true)
            override fun onStop(owner: LifecycleOwner) = container.setForeground(false)
        })
        container.start()
    }
}
