package com.example.playback

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.BeatzApplication
import com.example.MainActivity
import com.example.R
import com.example.data.local.AudioDeviceProfileCodec
import com.example.data.local.CrossfeedMode
import com.example.data.local.HeadsetAction
import com.example.data.local.NotificationCustomAction
import com.example.data.local.TrackEntity
import com.example.data.local.WidgetExtraAction
import com.example.data.lyrics.LrcParser
import com.example.widget.BeatzWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.cos
import kotlin.math.sin

@OptIn(UnstableApi::class)
class BeatzPlaybackService : MediaSessionService() {
    companion object {
        const val ACTION_APPLY_EQ = "com.example.beatz.APPLY_EQ"
        const val EXTRA_EQ_ENABLED = "eq_enabled"
        const val EXTRA_EQ_BANDS = "eq_bands"
        const val EXTRA_BASS_BOOST = "eq_bass_boost"
        const val EXTRA_VIRTUALIZER = "eq_virtualizer"
        const val EXTRA_LOUDNESS_MB = "eq_loudness_mb"

        const val ACTION_SET_SKIP_SILENCE = "com.example.beatz.SET_SKIP_SILENCE"
        const val EXTRA_SKIP_SILENCE = "skip_silence"

        const val ACTION_SET_NORMALIZATION = "com.example.beatz.SET_NORMALIZATION"
        const val EXTRA_NORMALIZATION = "normalization"

        const val ACTION_SET_HEADSET_PREFS = "com.example.beatz.SET_HEADSET_PREFS"
        const val EXTRA_PAUSE_DISCONNECT = "pause_disconnect"
        const val EXTRA_RESUME_CONNECT = "resume_connect"

        const val ACTION_SET_POWER_PREFS = "com.example.beatz.SET_POWER_PREFS"
        const val EXTRA_FADE_MS = "fade_ms"
        const val EXTRA_HEADSET_DOUBLE = "headset_double"
        const val EXTRA_HEADSET_TRIPLE = "headset_triple"
        const val EXTRA_NOTIF_ACTIONS = "notif_actions"
        const val EXTRA_WIDGET_ACTION = "widget_action"
        const val EXTRA_WIDGET_SHOW_QUEUE = "widget_show_queue"
        const val EXTRA_QUEUE_NAME = "queue_name"

        const val ACTION_SET_CROSSFADE = "com.example.beatz.SET_CROSSFADE"
        const val EXTRA_CROSSFADE_MS = "crossfade_ms"
        const val ACTION_SET_STOP_AFTER_TRACK = "com.example.beatz.SET_STOP_AFTER_TRACK"
        const val EXTRA_STOP_AFTER_TRACK = "stop_after_track"
        const val ACTION_CANCEL_CROSSFADE = "com.example.beatz.CANCEL_CROSSFADE"
        const val EXTRA_CROSSFADE_SEQ = "crossfade_seq"

        const val ACTION_SET_AUDIO_PRECISION = "com.example.beatz.SET_AUDIO_PRECISION"
        const val EXTRA_PREAMP_DB = "preamp_db"
        const val EXTRA_AUDIO_BALANCE = "audio_balance"
        const val EXTRA_MONO_AUDIO = "mono_audio"

        const val ACTION_SET_REPLAY_GAIN = "com.example.beatz.SET_REPLAY_GAIN"
        const val EXTRA_REPLAY_GAIN_DB = "replay_gain_db"

        const val ACTION_SET_CROSSFEED = "com.example.beatz.SET_CROSSFEED"
        const val EXTRA_CROSSFEED_MODE = "crossfeed_mode"

        const val ACTION_SET_DEVICE_AUTO_SWITCH = "com.example.beatz.SET_DEVICE_AUTO_SWITCH"
        const val EXTRA_AUTO_SWITCH_EQ = "auto_switch_eq"

        const val ACTION_PLAY_WITH_FADE = "com.example.beatz.PLAY_WITH_FADE"
        const val ACTION_PAUSE_WITH_FADE = "com.example.beatz.PAUSE_WITH_FADE"

        const val ACTION_CUSTOM_FAVORITE = "com.example.beatz.CUSTOM_FAVORITE"
        const val ACTION_CUSTOM_BOOKMARK = "com.example.beatz.CUSTOM_BOOKMARK"
        const val ACTION_CUSTOM_REWIND_10 = "com.example.beatz.CUSTOM_REWIND_10"
        const val ACTION_CUSTOM_FORWARD_10 = "com.example.beatz.CUSTOM_FORWARD_10"
        const val ACTION_CUSTOM_REPEAT = "com.example.beatz.CUSTOM_REPEAT"
        const val ACTION_CUSTOM_SHUFFLE = "com.example.beatz.CUSTOM_SHUFFLE"

        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.beatz.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.beatz.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.beatz.WIDGET_PREV"
        const val ACTION_WIDGET_EXTRA = "com.example.beatz.WIDGET_EXTRA"

        private const val SERVICE_PREFS = "beatz_service_state"
        private const val KEY_PAUSED_BY_DISCONNECT = "paused_by_disconnect"
        private const val COMPAT_CHANNEL_ID = "beatz_widget_compat"
        private const val COMPAT_NOTIFICATION_ID = 4109
        private const val WIDGET_TICK_MS = 2_000L
        private const val SAVE_EVERY_N_TICKS = 5
        private const val CROSSFADE_POLL_MS = 120L
        private const val CROSSFADE_PRELOAD_LEAD_MS = 2_500L
        private const val CROSSFADE_STEP_MS = 40L
    }

    private class DeckHolder(
        val id: String,
        val eqManager: BeatzEqualizerManager,
        @UnstableApi val balanceProcessor: StereoBalanceAudioProcessor
    ) {
        lateinit var player: ExoPlayer
    }

    private var mediaSession: MediaSession? = null
    private lateinit var deckA: DeckHolder
    private lateinit var deckB: DeckHolder
    private lateinit var activeDeck: DeckHolder
    private lateinit var standbyDeck: DeckHolder
    private var outgoingFadeDeck: DeckHolder? = null
    private val player: ExoPlayer
        get() = activeDeck.player
    private val mediaAudioAttributes: AudioAttributes by lazy {
        AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
    }

    // Cached DSP / EQ state mirrored across both decks
    private var lastEqEnabled = false
    private var lastEqBands: List<Float> = listOf(0f, 0f, 0f, 0f, 0f)
    private var lastBassBoost = 0
    private var lastVirtualizer = 0
    private var lastLoudnessMb = 0
    private var lastNormalizationEnabled = false
    private var lastPreampDb = 0f
    private var lastAudioBalance = 0f
    private var lastMonoEnabled = false
    private var lastReplayGainDb = 0f
    private var lastCrossfeedMode = CrossfeedMode.OFF

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val hydrationMutex = Mutex()
    private val persistScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var pauseOnDisconnect = true
    private var resumeOnConnect = false
    private var pausedByDisconnect = false
    private var prefsLoaded = false
    private var audioManager: AudioManager? = null

    private var fadeDurationMs = 0
    private var crossfadeMs = 0L
    private var crossfadeSwapSeq = 0L
    private var stopAfterTrack = false
    private var isSwappingDecks = false
    private var preloadedNextIndex = C.INDEX_UNSET
    private var preloadedMediaId: String? = null
    private var crossfadeMonitorJob: Job? = null
    private var crossfadeJob: Job? = null
    private var fadeJob: Job? = null
    private var widgetProgressJob: Job? = null
    private var deviceRouteDebounceJob: Job? = null
    private var autoSwitchEqByDevice = true
    private var lastAppliedDeviceKey: String? = null
    private var headsetDoubleAction = HeadsetAction.NEXT
    private var headsetTripleAction = HeadsetAction.PREVIOUS
    private var notificationActions = NotificationCustomAction.DEFAULT_SELECTION
    private var widgetExtraAction = WidgetExtraAction.FAVORITE
    private var widgetShowQueueName = true
    private var activeQueueId = -1L
    private var currentQueueName = ""
    private var consecutiveErrors = 0

    private var clickCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val headsetClickRunnable = Runnable {
        val taps = clickCount
        clickCount = 0
        serviceScope.launch {
            ensurePrefsLoaded()
            if (player.mediaItemCount == 0) {
                ensureQueueHydrated()
            }
            when (taps) {
                1 -> togglePlayPauseWithFade()
                2 -> executeHeadsetAction(headsetDoubleAction)
                else -> if (taps >= 3) executeHeadsetAction(headsetTripleAction)
            }
            pushWidgetUpdate()
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (pauseOnDisconnect && (player.isPlaying || crossfadeJob?.isActive == true)) {
                    setPausedByDisconnectFlag(true)
                    fadeJob?.cancel()
                    cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
                    player.pause()
                    player.volume = 1f
                    saveCurrentQueueState()
                    pushWidgetUpdate()
                }
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
            val hasSinkChange = addedDevices?.any { it.isSink } == true
            if (hasSinkChange) {
                scheduleDeviceRouteSync(notifyToast = true)
            }

            val isHeadsetConnected = addedDevices?.any { dev ->
                dev.isSink && when (dev.type) {
                    AudioDeviceInfo.TYPE_WIRED_HEADSET,
                    AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
                    AudioDeviceInfo.TYPE_USB_HEADSET,
                    AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
                    AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
                    AudioDeviceInfo.TYPE_BLE_HEADSET -> true
                    else -> false
                }
            } == true

            if (isHeadsetConnected && isPausedByDisconnect()) {
                serviceScope.launch {
                    ensurePrefsLoaded()
                    if (!resumeOnConnect || !isPausedByDisconnect()) return@launch
                    val ready = ensureQueueHydrated()
                    if (ready && player.mediaItemCount > 0) {
                        setPausedByDisconnectFlag(false)
                        playWithFade()
                        pushWidgetUpdate()
                    }
                }
            }
        }

        override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
            if (removedDevices?.any { it.isSink } == true) {
                scheduleDeviceRouteSync(notifyToast = true)
            }
        }
    }

    private val activePlayerListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            activeDeck.eqManager.attachToSession(audioSessionId)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                consecutiveErrors = 0
                activeDeck.eqManager.attachToSession(activeDeck.player.audioSessionId)
            }
            pushWidgetUpdate()
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (isPlaying) {
                setPausedByDisconnectFlag(false)
                @Suppress("OPT_IN_USAGE")
                activeDeck.balanceProcessor.setSpectrumEnabled(true)
                @Suppress("OPT_IN_USAGE")
                standbyDeck.balanceProcessor.setSpectrumEnabled(false)
                startWidgetProgressTicker()
                startCrossfadeMonitor()
            } else {
                @Suppress("OPT_IN_USAGE")
                deckA.balanceProcessor.setSpectrumEnabled(false)
                @Suppress("OPT_IN_USAGE")
                deckB.balanceProcessor.setSpectrumEnabled(false)
                LiveAudioSpectrum.clear()
                stopWidgetProgressTicker()
                stopCrossfadeMonitor()
                saveCurrentQueueState()
            }
            pushWidgetUpdate()
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            if (!playWhenReady && !isSwappingDecks && crossfadeJob?.isActive == true) {
                cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_SEEK && !isSwappingDecks) {
                cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
            }
            if (player.mediaItemCount > 0) {
                saveCurrentQueueState()
            }
            pushWidgetUpdate()
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (reason == Player.DISCONTINUITY_REASON_SEEK ||
                reason == Player.DISCONTINUITY_REASON_SEEK_ADJUSTMENT
            ) {
                if (!isSwappingDecks) {
                    cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
                }
                pushWidgetUpdate()
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
            val maxSkips = player.mediaItemCount.coerceAtMost(3)
            if (player.mediaItemCount > 1 && consecutiveErrors < maxSkips) {
                consecutiveErrors++
                player.seekToNextMediaItem()
                player.prepare()
                player.play()
            } else {
                consecutiveErrors = 0
                stopWidgetProgressTicker()
                stopCrossfadeMonitor()
                saveCurrentQueueState()
            }
            pushWidgetUpdate()
        }
    }

    private fun createDeck(id: String, handleAudioFocus: Boolean): DeckHolder {
        val eqMgr = BeatzEqualizerManager()
        @Suppress("OPT_IN_USAGE")
        val balanceProc = StereoBalanceAudioProcessor()
        val holder = DeckHolder(id = id, eqManager = eqMgr, balanceProcessor = balanceProc)
        @Suppress("OPT_IN_USAGE")
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(balanceProc))
                    .build()
            }
        }
        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(mediaAudioAttributes, handleAudioFocus)
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()
        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                holder.eqManager.attachToSession(audioSessionId)
                syncDeckDsp(holder)
            }
        })
        holder.player = exo
        return holder
    }

    private fun syncDeckDsp(deck: DeckHolder) {
        deck.eqManager.attachToSession(deck.player.audioSessionId)
        deck.eqManager.applyBands(
            enabled = lastEqEnabled,
            gainsDb = lastEqBands,
            bassStrength = lastBassBoost,
            virtualizerStrength = lastVirtualizer,
            loudnessGainMb = lastLoudnessMb
        )
        deck.eqManager.applyNormalization(lastNormalizationEnabled)
        @Suppress("OPT_IN_USAGE")
        deck.balanceProcessor.configureEffects(
            preampDb = lastPreampDb,
            balance = lastAudioBalance,
            mono = lastMonoEnabled
        )
        @Suppress("OPT_IN_USAGE")
        deck.balanceProcessor.configureReplayGain(lastReplayGainDb)
        @Suppress("OPT_IN_USAGE")
        deck.balanceProcessor.configureCrossfeed(lastCrossfeedMode)
    }

    private fun applyEqToBothDecks(
        enabled: Boolean,
        gainsDb: List<Float>,
        bassStrength: Int,
        virtualizerStrength: Int,
        loudnessGainMb: Int
    ) {
        lastEqEnabled = enabled
        lastEqBands = if (gainsDb.size == 5) gainsDb else listOf(0f, 0f, 0f, 0f, 0f)
        lastBassBoost = bassStrength.coerceIn(0, 1000)
        lastVirtualizer = virtualizerStrength.coerceIn(0, 1000)
        lastLoudnessMb = loudnessGainMb.coerceIn(0, 1000)
        if (::deckA.isInitialized) {
            deckA.eqManager.attachToSession(deckA.player.audioSessionId)
            deckA.eqManager.applyBands(lastEqEnabled, lastEqBands, lastBassBoost, lastVirtualizer, lastLoudnessMb)
        }
        if (::deckB.isInitialized) {
            deckB.eqManager.attachToSession(deckB.player.audioSessionId)
            deckB.eqManager.applyBands(lastEqEnabled, lastEqBands, lastBassBoost, lastVirtualizer, lastLoudnessMb)
        }
    }

    private fun applyNormalizationToBothDecks(enabled: Boolean) {
        lastNormalizationEnabled = enabled
        if (::deckA.isInitialized) {
            deckA.eqManager.attachToSession(deckA.player.audioSessionId)
            deckA.eqManager.applyNormalization(enabled)
        }
        if (::deckB.isInitialized) {
            deckB.eqManager.attachToSession(deckB.player.audioSessionId)
            deckB.eqManager.applyNormalization(enabled)
        }
    }

    private fun applyAudioPrecisionToBothDecks(preampDb: Float, balance: Float, mono: Boolean) {
        lastPreampDb = preampDb.coerceIn(-12f, 12f)
        lastAudioBalance = balance.coerceIn(-1f, 1f)
        lastMonoEnabled = mono
        if (::deckA.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckA.balanceProcessor.configureEffects(lastPreampDb, lastAudioBalance, lastMonoEnabled)
        }
        if (::deckB.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckB.balanceProcessor.configureEffects(lastPreampDb, lastAudioBalance, lastMonoEnabled)
        }
    }

    private fun applyReplayGainToBothDecks(gainDb: Float) {
        lastReplayGainDb = gainDb.coerceIn(-18f, 12f)
        if (::deckA.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckA.balanceProcessor.configureReplayGain(lastReplayGainDb)
        }
        if (::deckB.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckB.balanceProcessor.configureReplayGain(lastReplayGainDb)
        }
    }

    private fun applyCrossfeedToBothDecks(mode: CrossfeedMode) {
        lastCrossfeedMode = mode
        if (::deckA.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckA.balanceProcessor.configureCrossfeed(mode)
        }
        if (::deckB.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckB.balanceProcessor.configureCrossfeed(mode)
        }
    }

    override fun onCreate() {
        super.onCreate()
        deckA = createDeck("A", handleAudioFocus = true)
        deckB = createDeck("B", handleAudioFocus = false)
        activeDeck = deckA
        standbyDeck = deckB
        activeDeck.player.addListener(activePlayerListener)

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        audioManager = getSystemService(AudioManager::class.java)
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        pausedByDisconnect = getSharedPreferences(SERVICE_PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_PAUSED_BY_DISCONNECT, false)

        val appContainer = (application as BeatzApplication).container
        serviceScope.launch {
            ensurePrefsLoaded()
            updateCustomNotificationLayout()
            pushWidgetUpdate()
        }
        serviceScope.launch {
            appContainer.preferencesRepository.preferencesFlow
                .map { it.activeQueueId }
                .distinctUntilChanged()
                .collect { qId ->
                    activeQueueId = qId
                    val q = appContainer.repository.getQueueById(qId)
                    if (q != null) {
                        currentQueueName = q.name
                    }
                }
        }

        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(ACTION_APPLY_EQ, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_SKIP_SILENCE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_NORMALIZATION, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_HEADSET_PREFS, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_POWER_PREFS, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_CROSSFADE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_STOP_AFTER_TRACK, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CANCEL_CROSSFADE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_AUDIO_PRECISION, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_REPLAY_GAIN, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_CROSSFEED, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_SET_DEVICE_AUTO_SWITCH, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_PLAY_WITH_FADE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_PAUSE_WITH_FADE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_FAVORITE, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_BOOKMARK, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_REWIND_10, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_FORWARD_10, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_REPEAT, Bundle.EMPTY))
                    .add(SessionCommand(ACTION_CUSTOM_SHUFFLE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onMediaButtonEvent(
                session: MediaSession,
                controllerInfo: MediaSession.ControllerInfo,
                intent: Intent
            ): Boolean {
                val keyEvent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
                }
                if (keyEvent != null &&
                    keyEvent.action == KeyEvent.ACTION_DOWN &&
                    keyEvent.repeatCount == 0 &&
                    (keyEvent.keyCode == KeyEvent.KEYCODE_HEADSETHOOK ||
                        keyEvent.keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
                ) {
                    clickCount++
                    mainHandler.removeCallbacks(headsetClickRunnable)
                    mainHandler.postDelayed(headsetClickRunnable, 360L)
                    return true
                }
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_APPLY_EQ -> {
                        val enabled = args.getBoolean(EXTRA_EQ_ENABLED, false)
                        val gains = args.getFloatArray(EXTRA_EQ_BANDS)?.toList() ?: listOf(0f, 0f, 0f, 0f, 0f)
                        val bassStrength = args.getInt(EXTRA_BASS_BOOST, 0)
                        val virtualizerStrength = args.getInt(EXTRA_VIRTUALIZER, 0)
                        val loudnessMb = args.getInt(EXTRA_LOUDNESS_MB, 0)
                        applyEqToBothDecks(enabled, gains, bassStrength, virtualizerStrength, loudnessMb)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_SKIP_SILENCE -> {
                        val enabled = args.getBoolean(EXTRA_SKIP_SILENCE, false)
                        deckA.player.skipSilenceEnabled = enabled
                        deckB.player.skipSilenceEnabled = enabled
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_NORMALIZATION -> {
                        val enabled = args.getBoolean(EXTRA_NORMALIZATION, false)
                        applyNormalizationToBothDecks(enabled)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_HEADSET_PREFS -> {
                        pauseOnDisconnect = args.getBoolean(EXTRA_PAUSE_DISCONNECT, true)
                        resumeOnConnect = args.getBoolean(EXTRA_RESUME_CONNECT, false)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_POWER_PREFS -> {
                        fadeDurationMs = args.getInt(EXTRA_FADE_MS, fadeDurationMs).coerceIn(0, 1500)
                        args.getString(EXTRA_HEADSET_DOUBLE)?.let {
                            headsetDoubleAction = HeadsetAction.fromName(it, HeadsetAction.NEXT)
                        }
                        args.getString(EXTRA_HEADSET_TRIPLE)?.let {
                            headsetTripleAction = HeadsetAction.fromName(it, HeadsetAction.PREVIOUS)
                        }
                        args.getString(EXTRA_NOTIF_ACTIONS)?.let {
                            notificationActions = NotificationCustomAction.parseList(it)
                            updateCustomNotificationLayout()
                        }
                        args.getString(EXTRA_WIDGET_ACTION)?.let {
                            widgetExtraAction = WidgetExtraAction.fromName(it)
                        }
                        if (args.containsKey(EXTRA_WIDGET_SHOW_QUEUE)) {
                            widgetShowQueueName = args.getBoolean(EXTRA_WIDGET_SHOW_QUEUE, true)
                        }
                        args.getString(EXTRA_QUEUE_NAME)?.let {
                            currentQueueName = it
                        }
                        pushWidgetUpdate()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_CROSSFADE -> {
                        val nextMs = args.getInt(EXTRA_CROSSFADE_MS, 0).coerceIn(0, 8_000).toLong()
                        crossfadeMs = nextMs
                        if (nextMs <= 0L) {
                            cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
                            stopCrossfadeMonitor()
                        } else if (player.isPlaying) {
                            startCrossfadeMonitor()
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_STOP_AFTER_TRACK -> {
                        stopAfterTrack = args.getBoolean(EXTRA_STOP_AFTER_TRACK, false)
                        if (stopAfterTrack) {
                            // Clear standby preload so auto-crossfade never fires into the next track
                            cancelActiveCrossfade(stopOutgoing = false, resetActiveVolume = false)
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CANCEL_CROSSFADE -> {
                        cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_AUDIO_PRECISION -> {
                        val preampDb = args.getFloat(EXTRA_PREAMP_DB, 0f)
                        val balance = args.getFloat(EXTRA_AUDIO_BALANCE, 0f)
                        val mono = args.getBoolean(EXTRA_MONO_AUDIO, false)
                        applyAudioPrecisionToBothDecks(preampDb, balance, mono)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_REPLAY_GAIN -> {
                        val gainDb = args.getFloat(EXTRA_REPLAY_GAIN_DB, 0f)
                        applyReplayGainToBothDecks(gainDb)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_CROSSFEED -> {
                        val mode = CrossfeedMode.fromName(args.getString(EXTRA_CROSSFEED_MODE))
                        applyCrossfeedToBothDecks(mode)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_DEVICE_AUTO_SWITCH -> {
                        autoSwitchEqByDevice = args.getBoolean(EXTRA_AUTO_SWITCH_EQ, true)
                        if (autoSwitchEqByDevice) {
                            serviceScope.launch { applyActiveDeviceProfile(notifyToast = false) }
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_PLAY_WITH_FADE -> {
                        playWithFade()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_PAUSE_WITH_FADE -> {
                        pauseWithFade()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_FAVORITE -> {
                        toggleCurrentFavorite()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_BOOKMARK -> {
                        addQuickBookmark()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_REWIND_10 -> {
                        seekBy(-10_000L)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_FORWARD_10 -> {
                        seekBy(10_000L)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_REPEAT -> {
                        cycleRepeat()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_CUSTOM_SHUFFLE -> {
                        player.shuffleModeEnabled = !player.shuffleModeEnabled
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(callback)
            .build()
        updateCustomNotificationLayout()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        val isWidgetAction = action == ACTION_WIDGET_PLAY_PAUSE ||
            action == ACTION_WIDGET_NEXT ||
            action == ACTION_WIDGET_PREV ||
            action == ACTION_WIDGET_EXTRA

        if (isWidgetAction) {
            // Satisfy Android 12+ startForegroundService contract immediately when idle
            val promotedTemporarily = promoteBrieflyIfIdle()
            serviceScope.launch {
                ensurePrefsLoaded()
                val hydrated = ensureQueueHydrated()
                when (action) {
                    ACTION_WIDGET_PLAY_PAUSE -> {
                        if (hydrated && player.mediaItemCount > 0) {
                            togglePlayPauseWithFade()
                        }
                    }
                    ACTION_WIDGET_NEXT -> {
                        if (hydrated && player.mediaItemCount > 0) {
                            skipNext()
                        }
                    }
                    ACTION_WIDGET_PREV -> {
                        if (hydrated && player.mediaItemCount > 0) {
                            skipPrevious(playIfIdle = true)
                        }
                    }
                    ACTION_WIDGET_EXTRA -> {
                        if (hydrated) {
                            when (widgetExtraAction) {
                                WidgetExtraAction.FAVORITE -> toggleCurrentFavorite()
                                WidgetExtraAction.BOOKMARK -> addQuickBookmark()
                                WidgetExtraAction.SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled
                                WidgetExtraAction.REPEAT -> cycleRepeat()
                                WidgetExtraAction.NONE -> Unit
                            }
                        }
                    }
                }
                saveCurrentQueueState()
                pushWidgetUpdate()
                if (promotedTemporarily) {
                    releaseTemporaryForegroundIfNotPlaying()
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private suspend fun ensurePrefsLoaded() {
        if (prefsLoaded) return
        val appContainer = (application as BeatzApplication).container
        val prefs = appContainer.preferencesRepository.preferencesFlow.first()
        deckA.player.skipSilenceEnabled = prefs.skipSilenceEnabled
        deckB.player.skipSilenceEnabled = prefs.skipSilenceEnabled
        pauseOnDisconnect = prefs.pauseOnDisconnect
        resumeOnConnect = prefs.resumeOnConnect
        fadeDurationMs = prefs.fadeDurationMs
        crossfadeMs = prefs.crossfadeSeconds.coerceIn(0, 8) * 1_000L
        headsetDoubleAction = HeadsetAction.fromName(prefs.headsetDoubleClickAction, HeadsetAction.NEXT)
        headsetTripleAction = HeadsetAction.fromName(prefs.headsetTripleClickAction, HeadsetAction.PREVIOUS)
        notificationActions = NotificationCustomAction.parseList(prefs.notificationCustomActions)
        widgetExtraAction = WidgetExtraAction.fromName(prefs.widgetExtraAction)
        widgetShowQueueName = prefs.widgetShowQueueName
        activeQueueId = prefs.activeQueueId
        autoSwitchEqByDevice = prefs.autoSwitchEqByDevice
        val activeQueue = appContainer.repository.getQueueById(prefs.activeQueueId)
        currentQueueName = activeQueue?.name ?: ""
        applyNormalizationToBothDecks(prefs.volumeNormalizationEnabled)
        applyCrossfeedToBothDecks(CrossfeedMode.fromName(prefs.crossfeedMode))
        if (prefs.autoSwitchEqByDevice) {
            applyActiveDeviceProfile(notifyToast = false)
        } else {
            val device = AudioDeviceProfileCodec.resolveActiveOutputDevice(this)
            lastAppliedDeviceKey = device.key
            appContainer.preferencesRepository.setActiveAudioDevice(device.key, device.displayName)
            applyEqToBothDecks(
                enabled = prefs.eqEnabled,
                gainsDb = prefs.eqBandLevelsDb,
                bassStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength,
                loudnessGainMb = prefs.loudnessGainMb
            )
            applyAudioPrecisionToBothDecks(
                preampDb = prefs.preampDb,
                balance = prefs.audioBalance,
                mono = prefs.monoAudioEnabled
            )
        }
        prefsLoaded = true
    }

    private fun scheduleDeviceRouteSync(notifyToast: Boolean) {
        deviceRouteDebounceJob?.cancel()
        deviceRouteDebounceJob = serviceScope.launch {
            delay(350L)
            ensurePrefsLoaded()
            applyActiveDeviceProfile(notifyToast = notifyToast)
        }
    }

    private suspend fun applyActiveDeviceProfile(notifyToast: Boolean) {
        val appContainer = (application as BeatzApplication).container
        val prefs = appContainer.preferencesRepository.preferencesFlow.first()
        autoSwitchEqByDevice = prefs.autoSwitchEqByDevice
        val device = AudioDeviceProfileCodec.resolveActiveOutputDevice(this)
        val previousKey = lastAppliedDeviceKey

        if (!prefs.autoSwitchEqByDevice) {
            lastAppliedDeviceKey = device.key
            appContainer.preferencesRepository.setActiveAudioDevice(device.key, device.displayName)
            return
        }

        val profilesMap = AudioDeviceProfileCodec.parseMap(prefs.deviceAudioProfilesJson)
        val existing = profilesMap[device.key]
        val profile = if (existing != null) {
            existing.copy(
                displayName = existing.displayName.ifBlank { device.displayName },
                category = device.category
            ).sanitized()
        } else {
            AudioDeviceProfileCodec.defaultFor(device).sanitized()
        }

        applyEqToBothDecks(
            enabled = profile.eqEnabled,
            gainsDb = profile.bandsDb,
            bassStrength = profile.bassBoost,
            virtualizerStrength = profile.virtualizer,
            loudnessGainMb = profile.loudnessMb
        )
        applyAudioPrecisionToBothDecks(
            preampDb = profile.preampDb,
            balance = profile.balance,
            mono = profile.monoEnabled
        )
        appContainer.preferencesRepository.applyDeviceProfileAsActive(profile)
        lastAppliedDeviceKey = device.key

        if (notifyToast && previousKey != null && previousKey != device.key) {
            val badge = AudioDeviceProfileCodec.summaryBadge(profile)
            Toast.makeText(
                this,
                "EQ: ${profile.displayName} · $badge",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private suspend fun ensureQueueHydrated(): Boolean = hydrationMutex.withLock {
        if (player.mediaItemCount > 0) return@withLock true
        val container = (application as BeatzApplication).container
        val prefs = container.preferencesRepository.preferencesFlow.first()
        val queues = container.repository.queuesWithTracks.first()
        if (queues.isEmpty()) return@withLock false

        val targetQueue = queues.firstOrNull { it.queue.id == prefs.activeQueueId && it.tracks.isNotEmpty() }
            ?: queues.firstOrNull { it.tracks.isNotEmpty() }
            ?: return@withLock false

        if (targetQueue.queue.id != prefs.activeQueueId) {
            container.preferencesRepository.setActiveQueueId(targetQueue.queue.id)
        }
        activeQueueId = targetQueue.queue.id
        currentQueueName = targetQueue.queue.name

        val items = targetQueue.tracks.map { it.toMediaItem() }
        val safeIndex = targetQueue.queue.activeTrackIndex.coerceIn(0, items.lastIndex)
        val safePos = targetQueue.queue.lastPositionMs.coerceAtLeast(0L)
        player.setMediaItems(items, safeIndex, safePos)
        player.prepare()
        true
    }

    private fun promoteBrieflyIfIdle(): Boolean {
        if (player.isPlaying || player.playWhenReady) return false
        return runCatching {
            val manager = getSystemService(NotificationManager::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && manager != null) {
                val channel = NotificationChannel(
                    COMPAT_CHANNEL_ID,
                    "Widget Controls",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    setShowBadge(false)
                    setSound(null, null)
                }
                manager.createNotificationChannel(channel)
            }
            val notification: Notification = NotificationCompat.Builder(this, COMPAT_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_widget_note)
                .setContentTitle(
                    player.currentMediaItem?.mediaMetadata?.title?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Beatz"
                )
                .setContentText("Updating playback")
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setSilent(true)
                .build()
            val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            } else {
                0
            }
            ServiceCompat.startForeground(this, COMPAT_NOTIFICATION_ID, notification, fgsType)
            true
        }.getOrDefault(false)
    }

    private fun releaseTemporaryForegroundIfNotPlaying() {
        if (!player.playWhenReady && !player.isPlaying) {
            runCatching {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
            }
        } else {
            runCatching {
                getSystemService(NotificationManager::class.java)?.cancel(COMPAT_NOTIFICATION_ID)
            }
        }
    }

    private fun startWidgetProgressTicker() {
        widgetProgressJob?.cancel()
        widgetProgressJob = serviceScope.launch {
            var tick = 0
            while (player.isPlaying) {
                delay(WIDGET_TICK_MS)
                if (!player.isPlaying) break
                pushWidgetUpdate()
                tick++
                if (tick % SAVE_EVERY_N_TICKS == 0) {
                    saveCurrentQueueState()
                }
            }
        }
    }

    private fun stopWidgetProgressTicker() {
        widgetProgressJob?.cancel()
        widgetProgressJob = null
    }

    private fun startCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        if (crossfadeMs <= 0L) return
        crossfadeMonitorJob = serviceScope.launch {
            while (true) {
                delay(CROSSFADE_POLL_MS)
                val targetFadeMs = crossfadeMs
                if (targetFadeMs <= 0L) break
                val active = activeDeck.player
                if (!active.isPlaying) continue
                if (crossfadeJob?.isActive == true || isSwappingDecks) continue
                if (stopAfterTrack || active.repeatMode == Player.REPEAT_MODE_ONE) continue
                if (active.mediaItemCount <= 1 || active.volume < 0.95f) continue

                val dur = active.duration
                val pos = active.currentPosition
                if (dur <= 0L || dur <= targetFadeMs * 2L) continue

                val nextIdx = active.nextMediaItemIndex
                if (nextIdx == C.INDEX_UNSET || nextIdx !in 0 until active.mediaItemCount) {
                    if (preloadedNextIndex != C.INDEX_UNSET) {
                        clearStandbyPreload()
                    }
                    continue
                }

                val remaining = (dur - pos).coerceAtLeast(0L)
                val nextItem = active.getMediaItemAt(nextIdx)
                val nextMediaId = nextItem.mediaId

                if (remaining <= targetFadeMs + CROSSFADE_PRELOAD_LEAD_MS) {
                    if (preloadedNextIndex != nextIdx || preloadedMediaId != nextMediaId) {
                        preloadStandbyNextTrack(active, nextIdx, nextMediaId)
                    }
                } else if (preloadedNextIndex != C.INDEX_UNSET) {
                    clearStandbyPreload()
                }

                if (remaining in 1L..targetFadeMs &&
                    preloadedNextIndex == nextIdx &&
                    preloadedMediaId == nextMediaId
                ) {
                    startCrossfadeSwap(
                        outgoing = activeDeck,
                        incoming = standbyDeck,
                        durationMs = targetFadeMs
                    )
                }
            }
        }
    }

    private fun stopCrossfadeMonitor() {
        crossfadeMonitorJob?.cancel()
        crossfadeMonitorJob = null
    }

    private fun preloadStandbyNextTrack(active: ExoPlayer, nextIndex: Int, nextMediaId: String) {
        val standby = standbyDeck
        val count = active.mediaItemCount
        if (nextIndex !in 0 until count) return
        val items = ArrayList<MediaItem>(count)
        for (i in 0 until count) {
            items.add(active.getMediaItemAt(i))
        }
        standby.player.apply {
            setAudioAttributes(mediaAudioAttributes, false)
            repeatMode = active.repeatMode
            shuffleModeEnabled = active.shuffleModeEnabled
            skipSilenceEnabled = active.skipSilenceEnabled
            playbackParameters = active.playbackParameters
            volume = 0f
            playWhenReady = false
            setMediaItems(items, nextIndex, 0L)
            prepare()
        }
        syncDeckDsp(standby)
        preloadedNextIndex = nextIndex
        preloadedMediaId = nextMediaId
    }

    private fun clearStandbyPreload() {
        if (::standbyDeck.isInitialized && standbyDeck !== outgoingFadeDeck) {
            standbyDeck.player.pause()
            standbyDeck.player.clearMediaItems()
            standbyDeck.player.volume = 1f
        }
        preloadedNextIndex = C.INDEX_UNSET
        preloadedMediaId = null
    }

    private fun startCrossfadeSwap(outgoing: DeckHolder, incoming: DeckHolder, durationMs: Long) {
        if (isSwappingDecks || outgoing === incoming) return
        isSwappingDecks = true
        try {
            // Re-sync live playback flags that could have changed during preload window
            incoming.player.repeatMode = outgoing.player.repeatMode
            incoming.player.shuffleModeEnabled = outgoing.player.shuffleModeEnabled
            incoming.player.skipSilenceEnabled = outgoing.player.skipSilenceEnabled
            incoming.player.playbackParameters = outgoing.player.playbackParameters
            incoming.player.volume = 0f

            // Release audio focus on outgoing deck first so it never pauses itself mid-fade
            outgoing.player.setAudioAttributes(mediaAudioAttributes, false)
            outgoing.player.removeListener(activePlayerListener)

            incoming.player.setAudioAttributes(mediaAudioAttributes, true)
            @Suppress("OPT_IN_USAGE")
            outgoing.balanceProcessor.setSpectrumEnabled(false)
            @Suppress("OPT_IN_USAGE")
            incoming.balanceProcessor.setSpectrumEnabled(true)
            activeDeck = incoming
            standbyDeck = outgoing
            outgoingFadeDeck = outgoing
            preloadedNextIndex = C.INDEX_UNSET
            preloadedMediaId = null

            incoming.player.addListener(activePlayerListener)
            incoming.player.play()
            crossfadeSwapSeq++
            mediaSession?.let { session ->
                val nextExtras = Bundle(session.sessionExtras).apply {
                    putLong(EXTRA_CROSSFADE_SEQ, crossfadeSwapSeq)
                }
                session.setSessionExtras(nextExtras)
                session.player = incoming.player
            }
            consecutiveErrors = 0

            saveCurrentQueueState(activeQueueId, incoming.player.currentMediaItemIndex, 0L)
            startWidgetProgressTicker()
            pushWidgetUpdate()

            val startOutVol = outgoing.player.volume.coerceIn(0f, 1f)
            crossfadeJob?.cancel()
            crossfadeJob = serviceScope.launch {
                val steps = (durationMs / CROSSFADE_STEP_MS).coerceIn(10L, 200L).toInt()
                val stepDelay = (durationMs / steps).coerceAtLeast(20L)
                for (i in 1..steps) {
                    if (!outgoing.player.isPlaying && outgoing.player.playbackState == Player.STATE_ENDED) {
                        break
                    }
                    val t = (i.toFloat() / steps.toFloat()).coerceIn(0f, 1f)
                    val angle = t * (Math.PI / 2.0)
                    outgoing.player.volume = (startOutVol * cos(angle).toFloat()).coerceIn(0f, 1f)
                    incoming.player.volume = sin(angle).toFloat().coerceIn(0f, 1f)
                    delay(stepDelay)
                }
                finishOutgoingFade(outgoing, incoming)
            }
        } finally {
            isSwappingDecks = false
        }
    }

    private fun finishOutgoingFade(outgoing: DeckHolder, incoming: DeckHolder) {
        if (activeDeck === incoming) {
            incoming.player.volume = 1f
        }
        outgoing.player.pause()
        outgoing.player.clearMediaItems()
        outgoing.player.volume = 1f
        if (outgoingFadeDeck === outgoing) {
            outgoingFadeDeck = null
        }
        crossfadeJob = null
    }

    private fun cancelActiveCrossfade(stopOutgoing: Boolean = true, resetActiveVolume: Boolean = true) {
        if (stopOutgoing) {
            crossfadeJob?.cancel()
            crossfadeJob = null
            outgoingFadeDeck?.let { out ->
                out.player.pause()
                out.player.clearMediaItems()
                out.player.volume = 1f
            }
            outgoingFadeDeck = null
            clearStandbyPreload()
        } else {
            clearStandbyPreload()
        }
        if (resetActiveVolume && ::activeDeck.isInitialized) {
            activeDeck.player.volume = 1f
        }
    }

    private fun saveCurrentQueueState(
        queueId: Long = activeQueueId,
        index: Int = player.currentMediaItemIndex,
        positionMs: Long = player.currentPosition
    ) {
        if (queueId <= 0L || player.mediaItemCount == 0) return
        val repo = (application as BeatzApplication).container.repository
        val safeIdx = index.coerceAtLeast(0)
        val safePos = positionMs.coerceAtLeast(0L)
        persistScope.launch {
            runCatching { repo.saveQueuePlaybackState(queueId, safeIdx, safePos) }
        }
    }

    private fun isPausedByDisconnect(): Boolean = pausedByDisconnect

    private fun setPausedByDisconnectFlag(value: Boolean) {
        pausedByDisconnect = value
        getSharedPreferences(SERVICE_PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PAUSED_BY_DISCONNECT, value)
            .apply()
    }

    private fun updateCustomNotificationLayout() {
        val session = mediaSession ?: return
        val buttons = notificationActions.mapNotNull { action ->
            val (cmd, iconRes, label) = when (action) {
                NotificationCustomAction.FAVORITE -> Triple(ACTION_CUSTOM_FAVORITE, R.drawable.ic_action_fav, "Favorite")
                NotificationCustomAction.BOOKMARK -> Triple(ACTION_CUSTOM_BOOKMARK, R.drawable.ic_action_bookmark, "Bookmark")
                NotificationCustomAction.REWIND_10 -> Triple(ACTION_CUSTOM_REWIND_10, R.drawable.ic_action_rewind, "Rewind 10s")
                NotificationCustomAction.FORWARD_10 -> Triple(ACTION_CUSTOM_FORWARD_10, R.drawable.ic_action_forward, "Forward 10s")
                NotificationCustomAction.REPEAT -> Triple(ACTION_CUSTOM_REPEAT, R.drawable.ic_action_repeat, "Repeat")
                NotificationCustomAction.SHUFFLE -> Triple(ACTION_CUSTOM_SHUFFLE, R.drawable.ic_action_shuffle, "Shuffle")
            }
            CommandButton.Builder(CommandButton.ICON_UNDEFINED)
                .setDisplayName(label)
                .setCustomIconResId(iconRes)
                .setSessionCommand(SessionCommand(cmd, Bundle.EMPTY))
                .build()
        }
        session.setCustomLayout(buttons)
    }

    private fun togglePlayPauseWithFade() {
        if (player.mediaItemCount == 0) return
        if (player.isPlaying) pauseWithFade() else playWithFade()
    }

    private fun playWithFade() {
        fadeJob?.cancel()
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0, 0L)
        }
        val duration = fadeDurationMs
        if (duration <= 0) {
            player.volume = 1f
            player.play()
            return
        }
        player.volume = 0.05f
        player.play()
        fadeJob = serviceScope.launch {
            val steps = 12
            val stepDelay = (duration / steps).coerceAtLeast(15).toLong()
            for (i in 1..steps) {
                player.volume = (0.05f + 0.95f * (i.toFloat() / steps)).coerceIn(0f, 1f)
                delay(stepDelay)
            }
            player.volume = 1f
        }
    }

    private fun pauseWithFade() {
        fadeJob?.cancel()
        cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = false)
        val duration = fadeDurationMs
        if (duration <= 0 || !player.isPlaying) {
            player.pause()
            player.volume = 1f
            return
        }
        val startVol = player.volume.coerceIn(0.1f, 1f)
        fadeJob = serviceScope.launch {
            val steps = 10
            val stepDelay = (duration / steps).coerceAtLeast(15).toLong()
            for (i in 1..steps) {
                player.volume = (startVol * (1f - i.toFloat() / steps)).coerceIn(0f, 1f)
                delay(stepDelay)
            }
            player.pause()
            player.volume = 1f
        }
    }

    private fun executeHeadsetAction(action: HeadsetAction) {
        when (action) {
            HeadsetAction.NONE -> Unit
            HeadsetAction.PLAY_PAUSE -> togglePlayPauseWithFade()
            HeadsetAction.NEXT -> skipNext()
            HeadsetAction.PREVIOUS -> skipPrevious()
            HeadsetAction.SEEK_BACK_10 -> seekBy(-10_000L)
            HeadsetAction.SEEK_FWD_10 -> seekBy(10_000L)
            HeadsetAction.ADD_BOOKMARK -> addQuickBookmark()
            HeadsetAction.TOGGLE_FAVORITE -> toggleCurrentFavorite()
            HeadsetAction.NEXT_QUEUE -> switchToNextQueue()
        }
    }

    private fun skipNext() {
        cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
            player.play()
        }
    }

    private fun skipPrevious(playIfIdle: Boolean = false) {
        cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
        if (player.currentPosition > 3_500L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else if (player.mediaItemCount > 0) {
            player.seekTo(player.mediaItemCount - 1, 0L)
        }
        if (playIfIdle && !player.isPlaying && player.mediaItemCount > 0) {
            player.prepare()
            player.play()
        }
    }

    private fun seekBy(deltaMs: Long) {
        val dur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
        val target = (player.currentPosition + deltaMs).coerceIn(0L, dur)
        player.seekTo(target)
    }

    private fun cycleRepeat() {
        player.repeatMode = when (player.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    private fun toggleCurrentFavorite() {
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val repo = (application as BeatzApplication).container.repository
        serviceScope.launch(Dispatchers.IO) {
            val track = repo.getTrackById(trackId) ?: return@launch
            repo.setTrackFavorite(trackId, !track.isFavorite)
        }
    }

    private fun addQuickBookmark() {
        val trackId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: return
        val pos = player.currentPosition.coerceAtLeast(0L)
        val repo = (application as BeatzApplication).container.repository
        serviceScope.launch(Dispatchers.IO) {
            repo.addBookmark(trackId, pos, "Quick @ ${LrcParser.formatDuration(pos)}")
        }
    }

    private fun switchToNextQueue() {
        val container = (application as BeatzApplication).container
        serviceScope.launch {
            val queues = container.repository.queuesWithTracks.first()
            if (queues.size < 2) return@launch
            val prefs = container.preferencesRepository.preferencesFlow.first()
            val curIdx = queues.indexOfFirst { it.queue.id == prefs.activeQueueId }.coerceAtLeast(0)
            val nextQueue = queues[(curIdx + 1) % queues.size]
            saveCurrentQueueState()
            cancelActiveCrossfade(stopOutgoing = true, resetActiveVolume = true)
            container.preferencesRepository.setActiveQueueId(nextQueue.queue.id)
            activeQueueId = nextQueue.queue.id
            currentQueueName = nextQueue.queue.name
            val items = nextQueue.tracks.map { it.toMediaItem() }
            if (items.isNotEmpty()) {
                val idx = nextQueue.queue.activeTrackIndex.coerceIn(0, items.lastIndex)
                player.setMediaItems(items, idx, nextQueue.queue.lastPositionMs.coerceAtLeast(0L))
                player.prepare()
                player.play()
            } else {
                player.clearMediaItems()
                player.pause()
            }
            pushWidgetUpdate()
        }
    }

    private fun TrackEntity.toMediaItem(): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(displayTitle)
            .setArtist(displayArtist)
            .setAlbumTitle(displayAlbum)
        if (!artworkUri.isNullOrBlank()) {
            runCatching { Uri.parse(artworkUri) }.getOrNull()?.let { metaBuilder.setArtworkUri(it) }
        }
        val builder = MediaItem.Builder()
            .setMediaId(id.toString())
            .setUri(Uri.parse(effectiveSourceUri))
            .setMediaMetadata(metaBuilder.build())
        if (isCueSplit) {
            val clipBuilder = MediaItem.ClippingConfiguration.Builder()
                .setStartPositionMs(clipStartMs.coerceAtLeast(0L))
            if (clipEndMs != null && clipEndMs > clipStartMs) {
                clipBuilder.setEndPositionMs(clipEndMs)
            }
            builder.setClippingConfiguration(clipBuilder.build())
        }
        return builder.build()
    }

    private fun pushWidgetUpdate() {
        val meta = player.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Beatz Offline"
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Tap to open library"
        val artUri = meta?.artworkUri?.toString()
        val isPlaying = player.isPlaying
        val pos = player.currentPosition.coerceAtLeast(0L)
        val dur = player.duration.takeIf { it > 0L } ?: 0L
        val qName = currentQueueName
        val showQ = widgetShowQueueName
        val extra = widgetExtraAction
        serviceScope.launch {
            BeatzWidgetProvider.updateAllAsync(
                context = this@BeatzPlaybackService,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                queueName = qName,
                showQueueName = showQ,
                extraAction = extra,
                artworkUri = artUri,
                positionMs = pos,
                durationMs = dur
            )
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        saveCurrentQueueState()
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(headsetClickRunnable)
        deviceRouteDebounceJob?.cancel()
        stopWidgetProgressTicker()
        stopCrossfadeMonitor()
        fadeJob?.cancel()
        crossfadeJob?.cancel()
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback) }

        if (::activeDeck.isInitialized && player.mediaItemCount > 0) {
            val meta = player.currentMediaItem?.mediaMetadata
            val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Beatz Offline"
            val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Tap to resume"
            val artUri = meta?.artworkUri?.toString()
            val pos = player.currentPosition.coerceAtLeast(0L)
            val dur = player.duration.takeIf { it > 0L } ?: 0L
            saveCurrentQueueState(activeQueueId, player.currentMediaItemIndex, pos)
            BeatzWidgetProvider.updateAll(
                context = this,
                title = title,
                artist = artist,
                isPlaying = false,
                queueName = currentQueueName,
                showQueueName = widgetShowQueueName,
                extraAction = widgetExtraAction,
                artworkUri = artUri,
                positionMs = pos,
                durationMs = dur
            )
        }

        serviceScope.cancel()
        LiveAudioSpectrum.clear()
        if (::deckA.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckA.balanceProcessor.setSpectrumEnabled(false)
            deckA.eqManager.release()
            deckA.player.release()
        }
        if (::deckB.isInitialized) {
            @Suppress("OPT_IN_USAGE")
            deckB.balanceProcessor.setSpectrumEnabled(false)
            deckB.eqManager.release()
            deckB.player.release()
        }
        mediaSession?.run {
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
