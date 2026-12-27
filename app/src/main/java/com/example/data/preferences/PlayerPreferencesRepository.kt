package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.EqPreset
import com.example.data.local.RepeatModeOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.beatzDataStore: DataStore<Preferences> by preferencesDataStore(name = "beatz_prefs")

data class PlayerPreferences(
    val activeQueueId: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0, // 0, 2, 4, 6, 8
    val eqEnabled: Boolean = false,
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBandLevelsDb: List<Float> = EqPreset.FLAT.gainsDb,
    val bassBoostStrength: Int = 0, // 0..1000
    val virtualizerStrength: Int = 0, // 0..1000
    val loudnessGainMb: Int = 0, // 0..1000 (0..+10 dB)
    val lyricOffsetMs: Long = 0L,
    val lyricFontSize: String = "M", // "S", "M", "L"
    val savedFolderUris: Set<String> = emptySet(),
    val appTheme: String = "OBSIDIAN_EMERALD",
    val amoledBlackEnabled: Boolean = false,
    val glassmorphismEnabled: Boolean = false,
    val vinylArtworkStyle: Boolean = false,
    val volumeNormalizationEnabled: Boolean = false,
    val pauseOnDisconnect: Boolean = true,
    val resumeOnConnect: Boolean = false,
    val autoRescanOnLaunch: Boolean = false,
    val sortOption: String = "TITLE",
    val sortAscending: Boolean = true
)

class PlayerPreferencesRepository(private val context: Context) {
    private object Keys {
        val ACTIVE_QUEUE_ID = longPreferencesKey("active_queue_id")
        val SHUFFLE_ENABLED = booleanPreferencesKey("shuffle_enabled")
        val REPEAT_MODE = stringPreferencesKey("repeat_mode")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val PLAYBACK_PITCH = floatPreferencesKey("playback_pitch")
        val SKIP_SILENCE = booleanPreferencesKey("skip_silence_enabled")
        val CROSSFADE_SECONDS = intPreferencesKey("crossfade_seconds")
        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands_db")
        val BASS_BOOST = intPreferencesKey("bass_boost_strength")
        val VIRTUALIZER = intPreferencesKey("virtualizer_strength")
        val LOUDNESS_MB = intPreferencesKey("loudness_gain_mb")
        val LYRIC_OFFSET_MS = longPreferencesKey("lyric_offset_ms")
        val LYRIC_FONT_SIZE = stringPreferencesKey("lyric_font_size")
        val SAVED_FOLDER_URIS = stringSetPreferencesKey("saved_folder_uris")
        val APP_THEME = stringPreferencesKey("app_theme")
        val AMOLED_BLACK = booleanPreferencesKey("amoled_black_enabled")
        val GLASSMORPHISM_ENABLED = booleanPreferencesKey("glassmorphism_enabled")
        val VINYL_ARTWORK_STYLE = booleanPreferencesKey("vinyl_artwork_style")
        val VOLUME_NORMALIZATION = booleanPreferencesKey("volume_normalization_enabled")
        val PAUSE_ON_DISCONNECT = booleanPreferencesKey("pause_on_disconnect")
        val RESUME_ON_CONNECT = booleanPreferencesKey("resume_on_connect")
        val AUTO_RESCAN_ON_LAUNCH = booleanPreferencesKey("auto_rescan_on_launch")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SORT_ASCENDING = booleanPreferencesKey("sort_ascending")
    }

    val preferencesFlow: Flow<PlayerPreferences> = context.beatzDataStore.data.map { prefs ->
        val rawBands = prefs[Keys.EQ_BANDS]
        val bands = rawBands
            ?.split(",")
            ?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 5 }
            ?: EqPreset.FLAT.gainsDb

        PlayerPreferences(
            activeQueueId = prefs[Keys.ACTIVE_QUEUE_ID] ?: 0L,
            shuffleEnabled = prefs[Keys.SHUFFLE_ENABLED] ?: false,
            repeatMode = runCatching {
                RepeatModeOption.valueOf(prefs[Keys.REPEAT_MODE] ?: RepeatModeOption.OFF.name)
            }.getOrDefault(RepeatModeOption.OFF),
            playbackSpeed = (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.75f, 2.0f),
            playbackPitch = (prefs[Keys.PLAYBACK_PITCH] ?: 1.0f).coerceIn(0.75f, 1.5f),
            skipSilenceEnabled = prefs[Keys.SKIP_SILENCE] ?: false,
            crossfadeSeconds = (prefs[Keys.CROSSFADE_SECONDS] ?: 0).coerceIn(0, 8),
            eqEnabled = prefs[Keys.EQ_ENABLED] ?: false,
            eqPreset = EqPreset.fromName(prefs[Keys.EQ_PRESET] ?: EqPreset.FLAT.name),
            eqBandLevelsDb = bands,
            bassBoostStrength = (prefs[Keys.BASS_BOOST] ?: 0).coerceIn(0, 1000),
            virtualizerStrength = (prefs[Keys.VIRTUALIZER] ?: 0).coerceIn(0, 1000),
            loudnessGainMb = (prefs[Keys.LOUDNESS_MB] ?: 0).coerceIn(0, 1000),
            lyricOffsetMs = (prefs[Keys.LYRIC_OFFSET_MS] ?: 0L).coerceIn(-10_000L, 10_000L),
            lyricFontSize = prefs[Keys.LYRIC_FONT_SIZE]?.takeIf { it in setOf("S", "M", "L") } ?: "M",
            savedFolderUris = prefs[Keys.SAVED_FOLDER_URIS] ?: emptySet(),
            appTheme = prefs[Keys.APP_THEME] ?: "OBSIDIAN_EMERALD",
            amoledBlackEnabled = prefs[Keys.AMOLED_BLACK] ?: false,
            glassmorphismEnabled = prefs[Keys.GLASSMORPHISM_ENABLED] ?: false,
            vinylArtworkStyle = prefs[Keys.VINYL_ARTWORK_STYLE] ?: false,
            volumeNormalizationEnabled = prefs[Keys.VOLUME_NORMALIZATION] ?: false,
            pauseOnDisconnect = prefs[Keys.PAUSE_ON_DISCONNECT] ?: true,
            resumeOnConnect = prefs[Keys.RESUME_ON_CONNECT] ?: false,
            autoRescanOnLaunch = prefs[Keys.AUTO_RESCAN_ON_LAUNCH] ?: false,
            sortOption = prefs[Keys.SORT_OPTION] ?: "TITLE",
            sortAscending = prefs[Keys.SORT_ASCENDING] ?: true
        )
    }

    suspend fun setActiveQueueId(queueId: Long) {
        context.beatzDataStore.edit { it[Keys.ACTIVE_QUEUE_ID] = queueId }
    }

    suspend fun setShuffleEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.SHUFFLE_ENABLED] = enabled }
    }

    suspend fun setRepeatMode(mode: RepeatModeOption) {
        context.beatzDataStore.edit { it[Keys.REPEAT_MODE] = mode.name }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        context.beatzDataStore.edit { it[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.75f, 2.0f) }
    }

    suspend fun setEqEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.EQ_ENABLED] = enabled }
    }

    suspend fun setEqPresetAndBands(preset: EqPreset, bands: List<Float>) {
        context.beatzDataStore.edit { prefs ->
            prefs[Keys.EQ_PRESET] = preset.name
            prefs[Keys.EQ_BANDS] = bands.take(5).joinToString(",") { "%.2f".format(it) }
        }
    }

    suspend fun setBassBoostStrength(strength: Int) {
        context.beatzDataStore.edit { it[Keys.BASS_BOOST] = strength.coerceIn(0, 1000) }
    }

    suspend fun setLyricOffsetMs(offsetMs: Long) {
        context.beatzDataStore.edit { it[Keys.LYRIC_OFFSET_MS] = offsetMs.coerceIn(-10_000L, 10_000L) }
    }

    suspend fun setLyricFontSize(size: String) {
        if (size in setOf("S", "M", "L")) {
            context.beatzDataStore.edit { it[Keys.LYRIC_FONT_SIZE] = size }
        }
    }

    suspend fun addSavedFolderUri(uri: String) {
        context.beatzDataStore.edit { prefs ->
            val current = prefs[Keys.SAVED_FOLDER_URIS] ?: emptySet()
            prefs[Keys.SAVED_FOLDER_URIS] = current + uri
        }
    }

    suspend fun setPlaybackPitch(pitch: Float) {
        context.beatzDataStore.edit { it[Keys.PLAYBACK_PITCH] = pitch.coerceIn(0.75f, 1.5f) }
    }

    suspend fun setSkipSilenceEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.SKIP_SILENCE] = enabled }
    }

    suspend fun setCrossfadeSeconds(seconds: Int) {
        context.beatzDataStore.edit { it[Keys.CROSSFADE_SECONDS] = seconds.coerceIn(0, 8) }
    }

    suspend fun setVirtualizerStrength(strength: Int) {
        context.beatzDataStore.edit { it[Keys.VIRTUALIZER] = strength.coerceIn(0, 1000) }
    }

    suspend fun setLoudnessGainMb(gainMb: Int) {
        context.beatzDataStore.edit { it[Keys.LOUDNESS_MB] = gainMb.coerceIn(0, 1000) }
    }

    suspend fun setSort(option: String, ascending: Boolean) {
        context.beatzDataStore.edit {
            it[Keys.SORT_OPTION] = option
            it[Keys.SORT_ASCENDING] = ascending
        }
    }

    suspend fun setAppTheme(themeName: String) {
        context.beatzDataStore.edit { it[Keys.APP_THEME] = themeName }
    }

    suspend fun setAmoledBlackEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.AMOLED_BLACK] = enabled }
    }

    suspend fun setGlassmorphismEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.GLASSMORPHISM_ENABLED] = enabled }
    }

    suspend fun setVinylArtworkStyle(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.VINYL_ARTWORK_STYLE] = enabled }
    }

    suspend fun setVolumeNormalizationEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.VOLUME_NORMALIZATION] = enabled }
    }

    suspend fun setPauseOnDisconnect(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.PAUSE_ON_DISCONNECT] = enabled }
    }

    suspend fun setResumeOnConnect(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.RESUME_ON_CONNECT] = enabled }
    }

    suspend fun setAutoRescanOnLaunch(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.AUTO_RESCAN_ON_LAUNCH] = enabled }
    }
}
