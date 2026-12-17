package com.obd2monitor.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.obd2monitor.domain.model.InterfaceStyle
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "user_prefs")

@Singleton
class UserPreferences @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val LAST_DEVICE = stringPreferencesKey("last_device_address")
        val AUTO_CONNECT = booleanPreferencesKey("auto_connect")
        val ANDROID_AUTO_CONNECT = booleanPreferencesKey("android_auto_connect")
        val ANDROID_AUTO_FINISHED = booleanPreferencesKey("android_auto_finished")
        val GPS_TRIP_ID = stringPreferencesKey("gps_trip_id")
        val MANUAL_PAUSE_TRIP_ID = stringPreferencesKey("manual_pause_trip_id")
        val INTERFACE_STYLE = stringPreferencesKey("interface_style")
    }

    val lastDeviceAddress: Flow<String?> = context.dataStore.data.map { it[Keys.LAST_DEVICE] }
    val autoConnect: Flow<Boolean> = context.dataStore.data.map { it[Keys.AUTO_CONNECT] ?: true }
    val androidAutoConnect: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ANDROID_AUTO_CONNECT] ?: true }
    val androidAutoFinished: Flow<Boolean> =
        context.dataStore.data.map { it[Keys.ANDROID_AUTO_FINISHED] ?: false }
    /** id открытой GPS-сессии — чтобы после перезапуска процесса продолжить её в том же
     *  режиме, а не ждать подключения адаптера. */
    val gpsTripId: Flow<String?> = context.dataStore.data.map { it[Keys.GPS_TRIP_ID] }
    /** id поездки на ручной паузе — чтобы после перезапуска процесса она не закрылась
     *  автоматически через AUTO_FINISH_PAUSE_MS. */
    val manualPauseTripId: Flow<String?> = context.dataStore.data.map { it[Keys.MANUAL_PAUSE_TRIP_ID] }
    val interfaceStyle: Flow<InterfaceStyle> = context.dataStore.data.map { values ->
        InterfaceStyle.entries.firstOrNull { it.preferenceValue == values[Keys.INTERFACE_STYLE] }
            ?: InterfaceStyle.TILES
    }.catch { error ->
        if (error is IOException) emit(InterfaceStyle.TILES) else throw error
    }

    suspend fun setInterfaceStyle(style: InterfaceStyle) = context.dataStore.edit {
        it[Keys.INTERFACE_STYLE] = style.preferenceValue
    }

    suspend fun setLastDevice(address: String) = context.dataStore.edit {
        it[Keys.LAST_DEVICE] = address
    }

    suspend fun setAutoConnect(value: Boolean) = context.dataStore.edit { it[Keys.AUTO_CONNECT] = value }

    suspend fun setAndroidAutoConnect(value: Boolean) = context.dataStore.edit {
        it[Keys.ANDROID_AUTO_CONNECT] = value
    }

    suspend fun setAndroidAutoFinished(value: Boolean) = context.dataStore.edit {
        it[Keys.ANDROID_AUTO_FINISHED] = value
    }

    suspend fun setGpsTripId(id: String?) = context.dataStore.edit { p ->
        if (id == null) p.remove(Keys.GPS_TRIP_ID) else p[Keys.GPS_TRIP_ID] = id
    }

    suspend fun setManualPauseTripId(id: String?) = context.dataStore.edit { p ->
        if (id == null) p.remove(Keys.MANUAL_PAUSE_TRIP_ID) else p[Keys.MANUAL_PAUSE_TRIP_ID] = id
    }
}
