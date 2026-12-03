package com.example.twoaccmess.live.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Preset chất lượng áp dụng cho track selection của Media3. */
enum class QualityPreset(
    val displayName: String,
    val description: String,
    val maxHeightPx: Int?,
    val maxBitrateBps: Int?,
    val maxFrameRate: Int?,
) {
    AUTO(
        displayName = "Tự động",
        description = "Không giới hạn, để player chọn rendition tốt nhất có thể",
        maxHeightPx = null,
        maxBitrateBps = null,
        maxFrameRate = null,
    ),
    P360(
        displayName = "360p",
        description = "Khuyến nghị cho 4 luồng · ~400–900 Kbps · 30 fps",
        maxHeightPx = 360,
        maxBitrateBps = 900_000,
        maxFrameRate = 30,
    ),
    P480(
        displayName = "480p",
        description = "~900–1.600 Kbps · 30 fps",
        maxHeightPx = 480,
        maxBitrateBps = 1_600_000,
        maxFrameRate = 30,
    ),
    P720(
        displayName = "720p",
        description = "~2.000–3.500 Kbps · 30 fps, dùng khi xem 1 ô",
        maxHeightPx = 720,
        maxBitrateBps = 3_500_000,
        maxFrameRate = 30,
    ),
    ;

    companion object {
        fun fromName(name: String?): QualityPreset =
            entries.firstOrNull { it.name == name } ?: P360
    }
}

/** Toàn bộ cấu hình người dùng, được lưu bền trong DataStore. */
data class AppSettings(
    val qualityPreset: QualityPreset = QualityPreset.P360,
    val autoReconnect: Boolean = true,
    val autoSaveSlots: Boolean = true,
    val dataSaverMode: Boolean = false,
    val singleAudioOnly: Boolean = true,
    val desktopWebLayout: Boolean = true,
    val reconnectMaxAttempts: Int = 3,
) {
    /** Preset thực tế sau khi áp dụng chế độ tiết kiệm tài nguyên. */
    fun effectivePreset(): QualityPreset =
        if (dataSaverMode) QualityPreset.P360 else qualityPreset
}

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun set(settings: AppSettings)
}

class DataStoreSettingsRepository(
    private val dataStore: DataStore<Preferences>,
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        val defaults = AppSettings()
        AppSettings(
            qualityPreset = QualityPreset.fromName(prefs[Keys.Quality]),
            autoReconnect = prefs[Keys.AutoReconnect] ?: defaults.autoReconnect,
            autoSaveSlots = prefs[Keys.AutoSave] ?: defaults.autoSaveSlots,
            dataSaverMode = prefs[Keys.DataSaver] ?: defaults.dataSaverMode,
            singleAudioOnly = prefs[Keys.SingleAudio] ?: defaults.singleAudioOnly,
            desktopWebLayout = prefs[Keys.DesktopWebLayout] ?: defaults.desktopWebLayout,
            reconnectMaxAttempts = prefs[Keys.MaxAttempts] ?: defaults.reconnectMaxAttempts,
        )
    }

    override suspend fun set(settings: AppSettings) {
        dataStore.edit { prefs ->
            prefs[Keys.Quality] = settings.qualityPreset.name
            prefs[Keys.AutoReconnect] = settings.autoReconnect
            prefs[Keys.AutoSave] = settings.autoSaveSlots
            prefs[Keys.DataSaver] = settings.dataSaverMode
            prefs[Keys.SingleAudio] = settings.singleAudioOnly
            prefs[Keys.DesktopWebLayout] = settings.desktopWebLayout
            prefs[Keys.MaxAttempts] = settings.reconnectMaxAttempts
        }
    }

    private object Keys {
        val Quality = stringPreferencesKey("quality_preset")
        val AutoReconnect = booleanPreferencesKey("auto_reconnect")
        val AutoSave = booleanPreferencesKey("auto_save")
        val DataSaver = booleanPreferencesKey("data_saver")
        val SingleAudio = booleanPreferencesKey("single_audio")
        val DesktopWebLayout = booleanPreferencesKey("tiktok_desktop_layout")
        val MaxAttempts = intPreferencesKey("reconnect_max_attempts")
    }
}
