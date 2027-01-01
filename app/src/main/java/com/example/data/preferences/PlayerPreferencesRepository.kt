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
import com.example.data.local.AudioDeviceProfileCodec
import com.example.data.local.DeviceAudioProfile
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
    val sortAscending: Boolean = true,
    // Power-user Pack preferences
    val minTrackDurationSec: Int = 0,
    val excludedFolders: Set<String> = emptySet(),
    val rememberPositionMode: String = "LONG_ONLY",
    val fadeDurationMs: Int = 0,
    val headsetDoubleClickAction: String = "NEXT",
    val headsetTripleClickAction: String = "PREVIOUS",
    val playerActionOrder: String = "AB_LOOP,BOOKMARKS,SPEED,UP_NEXT",
    val bottomTabOrder: String = "NOW_PLAYING,QUEUES,FOLDERS,SONGS,PLAYLISTS",
    val hiddenBottomTabs: Set<String> = emptySet(),
    val notificationCustomActions: String = "FAVORITE,REWIND_10",
    val widgetExtraAction: String = "FAVORITE",
    val widgetShowQueueName: Boolean = true,
    // Speed, Gestures & Precision Pack preferences
    val skipIntervalSeconds: Int = 10,
    val compactListMode: Boolean = false,
    val preampDb: Float = 0f,
    val audioBalance: Float = 0f,
    val monoAudioEnabled: Boolean = false,
    val sleepFadeOutEnabled: Boolean = true,
    val repeatOneTargetCount: Int = 0,
    // Ultra-Light Pro Pack preferences
    val smartResumeRewindSec: Int = 0,
    val smartResumeMinPauseSec: Int = 30,
    val autoResumeOnLaunch: Boolean = false,
    val keepPlayingOnQueueSwitch: Boolean = false,
    val recentSearchesCsv: String = "",
    // Auto-switching per-device EQ & DSP profiles
    val autoSwitchEqByDevice: Boolean = true,
    val activeAudioDeviceKey: String = AudioDeviceProfileCodec.KEY_SPEAKER,
    val activeAudioDeviceName: String = AudioDeviceProfileCodec.NAME_SPEAKER,
    val deviceAudioProfilesJson: String = "",
    // Dynamic album-artwork visualizer gradient preset
    val visualizerTheme: String = "ARTWORK_VIVID",
    // Audiophile DSP: ReplayGain loudness normalization & Bauer BS2B headphone crossfeed
    val replayGainMode: String = "OFF",
    val replayGainPreampDb: Float = 0f,
    val replayGainPreventClipping: Boolean = true,
    val crossfeedMode: String = "OFF"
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

        val MIN_TRACK_DURATION_SEC = intPreferencesKey("min_track_duration_sec")
        val EXCLUDED_FOLDERS = stringSetPreferencesKey("excluded_folders")
        val REMEMBER_POSITION_MODE = stringPreferencesKey("remember_position_mode")
        val FADE_DURATION_MS = intPreferencesKey("fade_duration_ms")
        val HEADSET_DOUBLE_ACTION = stringPreferencesKey("headset_double_action")
        val HEADSET_TRIPLE_ACTION = stringPreferencesKey("headset_triple_action")
        val PLAYER_ACTION_ORDER = stringPreferencesKey("player_action_order")
        val BOTTOM_TAB_ORDER = stringPreferencesKey("bottom_tab_order")
        val HIDDEN_BOTTOM_TABS = stringSetPreferencesKey("hidden_bottom_tabs")
        val NOTIFICATION_CUSTOM_ACTIONS = stringPreferencesKey("notification_custom_actions")
        val WIDGET_EXTRA_ACTION = stringPreferencesKey("widget_extra_action")
        val WIDGET_SHOW_QUEUE_NAME = booleanPreferencesKey("widget_show_queue_name")
        val SKIP_INTERVAL_SECONDS = intPreferencesKey("skip_interval_seconds")
        val COMPACT_LIST_MODE = booleanPreferencesKey("compact_list_mode")
        val PREAMP_DB = floatPreferencesKey("preamp_db")
        val AUDIO_BALANCE = floatPreferencesKey("audio_balance")
        val MONO_AUDIO_ENABLED = booleanPreferencesKey("mono_audio_enabled")
        val SLEEP_FADE_OUT_ENABLED = booleanPreferencesKey("sleep_fade_out_enabled")
        val REPEAT_ONE_TARGET_COUNT = intPreferencesKey("repeat_one_target_count")
        val SMART_RESUME_REWIND_SEC = intPreferencesKey("smart_resume_rewind_sec")
        val SMART_RESUME_MIN_PAUSE_SEC = intPreferencesKey("smart_resume_min_pause_sec")
        val AUTO_RESUME_ON_LAUNCH = booleanPreferencesKey("auto_resume_on_launch")
        val KEEP_PLAYING_ON_QUEUE_SWITCH = booleanPreferencesKey("keep_playing_on_queue_switch")
        val RECENT_SEARCHES_CSV = stringPreferencesKey("recent_searches_csv")
        val AUTO_SWITCH_EQ_BY_DEVICE = booleanPreferencesKey("auto_switch_eq_by_device")
        val ACTIVE_AUDIO_DEVICE_KEY = stringPreferencesKey("active_audio_device_key")
        val ACTIVE_AUDIO_DEVICE_NAME = stringPreferencesKey("active_audio_device_name")
        val DEVICE_AUDIO_PROFILES_JSON = stringPreferencesKey("device_audio_profiles_json")
        val VISUALIZER_THEME = stringPreferencesKey("visualizer_theme")
        val REPLAY_GAIN_MODE = stringPreferencesKey("replay_gain_mode")
        val REPLAY_GAIN_PREAMP_DB = floatPreferencesKey("replay_gain_preamp_db")
        val REPLAY_GAIN_PREVENT_CLIPPING = booleanPreferencesKey("replay_gain_prevent_clipping")
        val CROSSFEED_MODE = stringPreferencesKey("crossfeed_mode")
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
            sortAscending = prefs[Keys.SORT_ASCENDING] ?: true,
            minTrackDurationSec = (prefs[Keys.MIN_TRACK_DURATION_SEC] ?: 0).coerceIn(0, 300),
            excludedFolders = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet(),
            rememberPositionMode = prefs[Keys.REMEMBER_POSITION_MODE] ?: "LONG_ONLY",
            fadeDurationMs = (prefs[Keys.FADE_DURATION_MS] ?: 0).coerceIn(0, 1500),
            headsetDoubleClickAction = prefs[Keys.HEADSET_DOUBLE_ACTION] ?: "NEXT",
            headsetTripleClickAction = prefs[Keys.HEADSET_TRIPLE_ACTION] ?: "PREVIOUS",
            playerActionOrder = prefs[Keys.PLAYER_ACTION_ORDER] ?: "AB_LOOP,BOOKMARKS,SPEED,UP_NEXT",
            bottomTabOrder = prefs[Keys.BOTTOM_TAB_ORDER] ?: "NOW_PLAYING,QUEUES,FOLDERS,SONGS,PLAYLISTS",
            hiddenBottomTabs = prefs[Keys.HIDDEN_BOTTOM_TABS] ?: emptySet(),
            notificationCustomActions = prefs[Keys.NOTIFICATION_CUSTOM_ACTIONS] ?: "FAVORITE,REWIND_10",
            widgetExtraAction = prefs[Keys.WIDGET_EXTRA_ACTION] ?: "FAVORITE",
            widgetShowQueueName = prefs[Keys.WIDGET_SHOW_QUEUE_NAME] ?: true,
            skipIntervalSeconds = (prefs[Keys.SKIP_INTERVAL_SECONDS] ?: 10).coerceIn(5, 60),
            compactListMode = prefs[Keys.COMPACT_LIST_MODE] ?: false,
            preampDb = (prefs[Keys.PREAMP_DB] ?: 0f).coerceIn(-12f, 12f),
            audioBalance = (prefs[Keys.AUDIO_BALANCE] ?: 0f).coerceIn(-1f, 1f),
            monoAudioEnabled = prefs[Keys.MONO_AUDIO_ENABLED] ?: false,
            sleepFadeOutEnabled = prefs[Keys.SLEEP_FADE_OUT_ENABLED] ?: true,
            repeatOneTargetCount = (prefs[Keys.REPEAT_ONE_TARGET_COUNT] ?: 0).coerceIn(0, 20),
            smartResumeRewindSec = (prefs[Keys.SMART_RESUME_REWIND_SEC] ?: 0).coerceIn(0, 15),
            smartResumeMinPauseSec = (prefs[Keys.SMART_RESUME_MIN_PAUSE_SEC] ?: 30).coerceIn(5, 600),
            autoResumeOnLaunch = prefs[Keys.AUTO_RESUME_ON_LAUNCH] ?: false,
            keepPlayingOnQueueSwitch = prefs[Keys.KEEP_PLAYING_ON_QUEUE_SWITCH] ?: false,
            recentSearchesCsv = prefs[Keys.RECENT_SEARCHES_CSV] ?: "",
            autoSwitchEqByDevice = prefs[Keys.AUTO_SWITCH_EQ_BY_DEVICE] ?: true,
            activeAudioDeviceKey = prefs[Keys.ACTIVE_AUDIO_DEVICE_KEY] ?: AudioDeviceProfileCodec.KEY_SPEAKER,
            activeAudioDeviceName = prefs[Keys.ACTIVE_AUDIO_DEVICE_NAME] ?: AudioDeviceProfileCodec.NAME_SPEAKER,
            deviceAudioProfilesJson = prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] ?: "",
            visualizerTheme = prefs[Keys.VISUALIZER_THEME] ?: "ARTWORK_VIVID",
            replayGainMode = prefs[Keys.REPLAY_GAIN_MODE] ?: "OFF",
            replayGainPreampDb = (prefs[Keys.REPLAY_GAIN_PREAMP_DB] ?: 0f).coerceIn(-6f, 6f),
            replayGainPreventClipping = prefs[Keys.REPLAY_GAIN_PREVENT_CLIPPING] ?: true,
            crossfeedMode = prefs[Keys.CROSSFEED_MODE] ?: "OFF"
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

    suspend fun setVisualizerTheme(themeName: String) {
        context.beatzDataStore.edit { it[Keys.VISUALIZER_THEME] = themeName }
    }

    suspend fun setReplayGainSettings(mode: String, preampDb: Float, preventClipping: Boolean) {
        context.beatzDataStore.edit {
            it[Keys.REPLAY_GAIN_MODE] = mode
            it[Keys.REPLAY_GAIN_PREAMP_DB] = preampDb.coerceIn(-6f, 6f)
            it[Keys.REPLAY_GAIN_PREVENT_CLIPPING] = preventClipping
        }
    }

    suspend fun setCrossfeedMode(mode: String) {
        context.beatzDataStore.edit { it[Keys.CROSSFEED_MODE] = mode }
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

    suspend fun setMinTrackDurationSec(seconds: Int) {
        context.beatzDataStore.edit { it[Keys.MIN_TRACK_DURATION_SEC] = seconds.coerceIn(0, 300) }
    }

    suspend fun setExcludedFolders(folders: Set<String>) {
        context.beatzDataStore.edit { it[Keys.EXCLUDED_FOLDERS] = folders }
    }

    suspend fun addExcludedFolder(folderPath: String) {
        if (folderPath.isBlank()) return
        context.beatzDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = current + folderPath
        }
    }

    suspend fun removeExcludedFolder(folderPath: String) {
        context.beatzDataStore.edit { prefs ->
            val current = prefs[Keys.EXCLUDED_FOLDERS] ?: emptySet()
            prefs[Keys.EXCLUDED_FOLDERS] = current - folderPath
        }
    }

    suspend fun setRememberPositionMode(mode: String) {
        context.beatzDataStore.edit { it[Keys.REMEMBER_POSITION_MODE] = mode }
    }

    suspend fun setFadeDurationMs(durationMs: Int) {
        context.beatzDataStore.edit { it[Keys.FADE_DURATION_MS] = durationMs.coerceIn(0, 1500) }
    }

    suspend fun setHeadsetActions(doubleClick: String, tripleClick: String) {
        context.beatzDataStore.edit {
            it[Keys.HEADSET_DOUBLE_ACTION] = doubleClick
            it[Keys.HEADSET_TRIPLE_ACTION] = tripleClick
        }
    }

    suspend fun setPlayerActionOrder(orderCsv: String) {
        context.beatzDataStore.edit { it[Keys.PLAYER_ACTION_ORDER] = orderCsv }
    }

    suspend fun setBottomTabConfig(orderCsv: String, hiddenTabs: Set<String>) {
        context.beatzDataStore.edit {
            it[Keys.BOTTOM_TAB_ORDER] = orderCsv
            it[Keys.HIDDEN_BOTTOM_TABS] = hiddenTabs
        }
    }

    suspend fun setNotificationCustomActions(actionsCsv: String) {
        context.beatzDataStore.edit { it[Keys.NOTIFICATION_CUSTOM_ACTIONS] = actionsCsv }
    }

    suspend fun setWidgetConfig(extraAction: String, showQueueName: Boolean) {
        context.beatzDataStore.edit {
            it[Keys.WIDGET_EXTRA_ACTION] = extraAction
            it[Keys.WIDGET_SHOW_QUEUE_NAME] = showQueueName
        }
    }

    suspend fun setSkipIntervalSeconds(seconds: Int) {
        context.beatzDataStore.edit { it[Keys.SKIP_INTERVAL_SECONDS] = seconds.coerceIn(5, 60) }
    }

    suspend fun setCompactListMode(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.COMPACT_LIST_MODE] = enabled }
    }

    suspend fun setAudioPrecision(preampDb: Float, balance: Float, mono: Boolean) {
        context.beatzDataStore.edit {
            it[Keys.PREAMP_DB] = preampDb.coerceIn(-12f, 12f)
            it[Keys.AUDIO_BALANCE] = balance.coerceIn(-1f, 1f)
            it[Keys.MONO_AUDIO_ENABLED] = mono
        }
    }

    suspend fun setSleepFadeOutEnabled(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.SLEEP_FADE_OUT_ENABLED] = enabled }
    }

    suspend fun setRepeatOneTargetCount(count: Int) {
        context.beatzDataStore.edit { it[Keys.REPEAT_ONE_TARGET_COUNT] = count.coerceIn(0, 20) }
    }

    suspend fun setSmartResumeRewindSec(seconds: Int) {
        context.beatzDataStore.edit { it[Keys.SMART_RESUME_REWIND_SEC] = seconds.coerceIn(0, 15) }
    }

    suspend fun setSmartResumeMinPauseSec(seconds: Int) {
        context.beatzDataStore.edit { it[Keys.SMART_RESUME_MIN_PAUSE_SEC] = seconds.coerceIn(5, 600) }
    }

    suspend fun setAutoResumeOnLaunch(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.AUTO_RESUME_ON_LAUNCH] = enabled }
    }

    suspend fun setKeepPlayingOnQueueSwitch(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.KEEP_PLAYING_ON_QUEUE_SWITCH] = enabled }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim().replace("|", " ")
        if (clean.length < 2) return
        context.beatzDataStore.edit { prefs ->
            val existing = (prefs[Keys.RECENT_SEARCHES_CSV] ?: "")
                .split("|")
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.equals(clean, ignoreCase = true) }
            prefs[Keys.RECENT_SEARCHES_CSV] = (listOf(clean) + existing).take(6).joinToString("|")
        }
    }

    suspend fun clearRecentSearches() {
        context.beatzDataStore.edit { it[Keys.RECENT_SEARCHES_CSV] = "" }
    }

    suspend fun setAutoSwitchEqByDevice(enabled: Boolean) {
        context.beatzDataStore.edit { it[Keys.AUTO_SWITCH_EQ_BY_DEVICE] = enabled }
    }

    suspend fun setActiveAudioDevice(key: String, displayName: String) {
        context.beatzDataStore.edit {
            it[Keys.ACTIVE_AUDIO_DEVICE_KEY] = key
            it[Keys.ACTIVE_AUDIO_DEVICE_NAME] = displayName
        }
    }

    suspend fun saveDeviceAudioProfile(
        profile: DeviceAudioProfile,
        syncActiveAudioPrefs: Boolean
    ) {
        val safe = profile.sanitized()
        context.beatzDataStore.edit { prefs ->
            val map = AudioDeviceProfileCodec.parseMap(prefs[Keys.DEVICE_AUDIO_PROFILES_JSON]).toMutableMap()
            map[safe.key] = safe
            prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] = AudioDeviceProfileCodec.encodeMap(map)
            if (syncActiveAudioPrefs) {
                prefs[Keys.EQ_ENABLED] = safe.eqEnabled
                prefs[Keys.EQ_PRESET] = safe.eqPreset.name
                prefs[Keys.EQ_BANDS] = safe.bandsDb.take(5).joinToString(",") { "%.2f".format(it) }
                prefs[Keys.BASS_BOOST] = safe.bassBoost
                prefs[Keys.VIRTUALIZER] = safe.virtualizer
                prefs[Keys.LOUDNESS_MB] = safe.loudnessMb
                prefs[Keys.PREAMP_DB] = safe.preampDb
                prefs[Keys.AUDIO_BALANCE] = safe.balance
                prefs[Keys.MONO_AUDIO_ENABLED] = safe.monoEnabled
            }
        }
    }

    suspend fun applyDeviceProfileAsActive(profile: DeviceAudioProfile) {
        val safe = profile.sanitized().copy(lastUsedAt = System.currentTimeMillis())
        context.beatzDataStore.edit { prefs ->
            val map = AudioDeviceProfileCodec.parseMap(prefs[Keys.DEVICE_AUDIO_PROFILES_JSON]).toMutableMap()
            map[safe.key] = safe
            prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] = AudioDeviceProfileCodec.encodeMap(map)
            prefs[Keys.ACTIVE_AUDIO_DEVICE_KEY] = safe.key
            prefs[Keys.ACTIVE_AUDIO_DEVICE_NAME] = safe.displayName
            prefs[Keys.EQ_ENABLED] = safe.eqEnabled
            prefs[Keys.EQ_PRESET] = safe.eqPreset.name
            prefs[Keys.EQ_BANDS] = safe.bandsDb.take(5).joinToString(",") { "%.2f".format(it) }
            prefs[Keys.BASS_BOOST] = safe.bassBoost
            prefs[Keys.VIRTUALIZER] = safe.virtualizer
            prefs[Keys.LOUDNESS_MB] = safe.loudnessMb
            prefs[Keys.PREAMP_DB] = safe.preampDb
            prefs[Keys.AUDIO_BALANCE] = safe.balance
            prefs[Keys.MONO_AUDIO_ENABLED] = safe.monoEnabled
        }
    }

    suspend fun deleteDeviceAudioProfile(key: String) {
        if (key == AudioDeviceProfileCodec.KEY_SPEAKER || key == AudioDeviceProfileCodec.KEY_WIRED) return
        context.beatzDataStore.edit { prefs ->
            val map = AudioDeviceProfileCodec.parseMap(prefs[Keys.DEVICE_AUDIO_PROFILES_JSON]).toMutableMap()
            if (map.remove(key) != null) {
                prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] = AudioDeviceProfileCodec.encodeMap(map)
            }
        }
    }

    suspend fun renameDeviceAudioProfile(key: String, newName: String) {
        val clean = newName.trim().take(36)
        if (clean.isEmpty()) return
        context.beatzDataStore.edit { prefs ->
            val map = AudioDeviceProfileCodec.parseMap(prefs[Keys.DEVICE_AUDIO_PROFILES_JSON]).toMutableMap()
            val existing = map[key] ?: return@edit
            map[key] = existing.copy(displayName = clean)
            prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] = AudioDeviceProfileCodec.encodeMap(map)
            if (prefs[Keys.ACTIVE_AUDIO_DEVICE_KEY] == key) {
                prefs[Keys.ACTIVE_AUDIO_DEVICE_NAME] = clean
            }
        }
    }

    suspend fun mergeImportedDeviceProfiles(imported: List<DeviceAudioProfile>): Int {
        if (imported.isEmpty()) return 0
        var count = 0
        context.beatzDataStore.edit { prefs ->
            val map = AudioDeviceProfileCodec.parseMap(prefs[Keys.DEVICE_AUDIO_PROFILES_JSON]).toMutableMap()
            val activeKey = prefs[Keys.ACTIVE_AUDIO_DEVICE_KEY] ?: AudioDeviceProfileCodec.KEY_SPEAKER
            imported.forEach { raw ->
                val safe = raw.sanitized()
                map[safe.key] = safe
                count++
                if (safe.key == activeKey) {
                    prefs[Keys.ACTIVE_AUDIO_DEVICE_NAME] = safe.displayName
                    if (prefs[Keys.AUTO_SWITCH_EQ_BY_DEVICE] != false) {
                        prefs[Keys.EQ_ENABLED] = safe.eqEnabled
                        prefs[Keys.EQ_PRESET] = safe.eqPreset.name
                        prefs[Keys.EQ_BANDS] = safe.bandsDb.take(5).joinToString(",") { "%.2f".format(it) }
                        prefs[Keys.BASS_BOOST] = safe.bassBoost
                        prefs[Keys.VIRTUALIZER] = safe.virtualizer
                        prefs[Keys.LOUDNESS_MB] = safe.loudnessMb
                        prefs[Keys.PREAMP_DB] = safe.preampDb
                        prefs[Keys.AUDIO_BALANCE] = safe.balance
                        prefs[Keys.MONO_AUDIO_ENABLED] = safe.monoEnabled
                    }
                }
            }
            prefs[Keys.DEVICE_AUDIO_PROFILES_JSON] = AudioDeviceProfileCodec.encodeMap(map)
        }
        return count
    }
}
