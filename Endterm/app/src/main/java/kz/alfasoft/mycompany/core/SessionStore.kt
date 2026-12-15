package kz.alfasoft.mycompany.core

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.sessionDataStore: DataStore<Preferences> by preferencesDataStore(name = "session")

class SessionStore(context: Context) {
    private val store = context.applicationContext.sessionDataStore

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    @Volatile
    var cachedToken: String? = null
        private set

    val token: Flow<String?> = data.map { it[TOKEN] }
    val onboarded: Flow<Boolean> = data.map { it[ONBOARDED] ?: false }
    val notificationPermissionAsked: Flow<Boolean> = data.map { it[NOTIFICATIONS_ASKED] ?: false }

    suspend fun load(): String? = token.first().also { cachedToken = it }

    suspend fun saveToken(token: String) {
        cachedToken = token
        store.edit {
            it[TOKEN] = token
            it[ONBOARDED] = true
        }
    }

    suspend fun clearToken() {
        cachedToken = null
        store.edit {
            it.remove(TOKEN)
            it.remove(NOTIFICATIONS_SINCE)
        }
    }

    suspend fun setOnboarded() = store.edit { it[ONBOARDED] = true }

    suspend fun setNotificationPermissionAsked() = store.edit { it[NOTIFICATIONS_ASKED] = true }

    suspend fun notificationsSince(): String? = data.first()[NOTIFICATIONS_SINCE]

    suspend fun setNotificationsSince(value: String) = store.edit { it[NOTIFICATIONS_SINCE] = value }

    private companion object {
        val TOKEN = stringPreferencesKey("token")
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val NOTIFICATIONS_ASKED = booleanPreferencesKey("notifications_asked")
        val NOTIFICATIONS_SINCE = stringPreferencesKey("notifications_since")
    }
}
