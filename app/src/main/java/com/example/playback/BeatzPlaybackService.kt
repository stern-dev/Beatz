package com.example.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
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
import com.example.data.local.HeadsetAction
import com.example.data.local.NotificationCustomAction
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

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

        const val ACTION_SET_AUDIO_PRECISION = "com.example.beatz.SET_AUDIO_PRECISION"
        const val EXTRA_PREAMP_DB = "preamp_db"
        const val EXTRA_AUDIO_BALANCE = "audio_balance"
        const val EXTRA_MONO_AUDIO = "mono_audio"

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
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val eqManager = BeatzEqualizerManager()
    @UnstableApi
    private val balanceProcessor = StereoBalanceAudioProcessor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var pauseOnDisconnect = true
    private var resumeOnConnect = false
    private var pausedByDisconnect = false
    private var audioManager: AudioManager? = null

    private var fadeDurationMs = 0
    private var fadeJob: Job? = null
    private var headsetDoubleAction = HeadsetAction.NEXT
    private var headsetTripleAction = HeadsetAction.PREVIOUS
    private var notificationActions = NotificationCustomAction.DEFAULT_SELECTION
    private var widgetExtraAction = WidgetExtraAction.FAVORITE
    private var widgetShowQueueName = true
    private var currentQueueName = ""

    private var clickCount = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val headsetClickRunnable = Runnable {
        val taps = clickCount
        clickCount = 0
        when (taps) {
            1 -> togglePlayPauseWithFade()
            2 -> executeHeadsetAction(headsetDoubleAction)
            else -> if (taps >= 3) executeHeadsetAction(headsetTripleAction)
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (pauseOnDisconnect && player.isPlaying) {
                    pausedByDisconnect = true
                    fadeJob?.cancel()
                    player.pause()
                    player.volume = 1f
                    pushWidgetUpdate()
                }
            }
        }
    }

    private val audioDeviceCallback = object : AudioDeviceCallback() {
        override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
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

            if (isHeadsetConnected && resumeOnConnect && pausedByDisconnect && player.mediaItemCount > 0) {
                pausedByDisconnect = false
                playWithFade()
                pushWidgetUpdate()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        @Suppress("OPT_IN_USAGE")
        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: android.content.Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                    .setAudioProcessors(arrayOf(balanceProcessor))
                    .build()
            }
        }

        player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(false)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        ContextCompat.registerReceiver(
            this,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        audioManager = getSystemService(AudioManager::class.java)
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, mainHandler)

        player.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                eqManager.attachToSession(audioSessionId)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    eqManager.attachToSession(player.audioSessionId)
                }
                pushWidgetUpdate()
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                pushWidgetUpdate()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                pushWidgetUpdate()
            }
        })

        val appContainer = (application as BeatzApplication).container
        serviceScope.launch {
            val prefs = appContainer.preferencesRepository.preferencesFlow.first()
            player.skipSilenceEnabled = prefs.skipSilenceEnabled
            pauseOnDisconnect = prefs.pauseOnDisconnect
            resumeOnConnect = prefs.resumeOnConnect
            fadeDurationMs = prefs.fadeDurationMs
            headsetDoubleAction = HeadsetAction.fromName(prefs.headsetDoubleClickAction, HeadsetAction.NEXT)
            headsetTripleAction = HeadsetAction.fromName(prefs.headsetTripleClickAction, HeadsetAction.PREVIOUS)
            notificationActions = NotificationCustomAction.parseList(prefs.notificationCustomActions)
            widgetExtraAction = WidgetExtraAction.fromName(prefs.widgetExtraAction)
            widgetShowQueueName = prefs.widgetShowQueueName
            val activeQueue = appContainer.repository.getQueueById(prefs.activeQueueId)
            currentQueueName = activeQueue?.name ?: ""
            eqManager.attachToSession(player.audioSessionId)
            eqManager.applyBands(
                enabled = prefs.eqEnabled,
                gainsDb = prefs.eqBandLevelsDb,
                bassStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength,
                loudnessGainMb = prefs.loudnessGainMb
            )
            eqManager.applyNormalization(prefs.volumeNormalizationEnabled)
            @Suppress("OPT_IN_USAGE")
            balanceProcessor.configureEffects(
                preampDb = prefs.preampDb,
                balance = prefs.audioBalance,
                mono = prefs.monoAudioEnabled
            )
            updateCustomNotificationLayout()
            pushWidgetUpdate()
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
                    .add(SessionCommand(ACTION_SET_AUDIO_PRECISION, Bundle.EMPTY))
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
                        eqManager.attachToSession(player.audioSessionId)
                        eqManager.applyBands(enabled, gains, bassStrength, virtualizerStrength, loudnessMb)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_SKIP_SILENCE -> {
                        player.skipSilenceEnabled = args.getBoolean(EXTRA_SKIP_SILENCE, false)
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    ACTION_SET_NORMALIZATION -> {
                        val enabled = args.getBoolean(EXTRA_NORMALIZATION, false)
                        eqManager.attachToSession(player.audioSessionId)
                        eqManager.applyNormalization(enabled)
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
                    ACTION_SET_AUDIO_PRECISION -> {
                        val preampDb = args.getFloat(EXTRA_PREAMP_DB, 0f)
                        val balance = args.getFloat(EXTRA_AUDIO_BALANCE, 0f)
                        val mono = args.getBoolean(EXTRA_MONO_AUDIO, false)
                        @Suppress("OPT_IN_USAGE")
                        balanceProcessor.configureEffects(preampDb, balance, mono)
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
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                togglePlayPauseWithFade()
                pushWidgetUpdate()
            }
            ACTION_WIDGET_NEXT -> {
                skipNext()
                pushWidgetUpdate()
            }
            ACTION_WIDGET_PREV -> {
                skipPrevious()
                pushWidgetUpdate()
            }
            ACTION_WIDGET_EXTRA -> {
                when (widgetExtraAction) {
                    WidgetExtraAction.FAVORITE -> toggleCurrentFavorite()
                    WidgetExtraAction.BOOKMARK -> addQuickBookmark()
                    WidgetExtraAction.SHUFFLE -> player.shuffleModeEnabled = !player.shuffleModeEnabled
                    WidgetExtraAction.REPEAT -> cycleRepeat()
                    WidgetExtraAction.NONE -> Unit
                }
                pushWidgetUpdate()
            }
        }
        return super.onStartCommand(intent, flags, startId)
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
        if (player.hasNextMediaItem()) {
            player.seekToNextMediaItem()
            player.play()
        } else if (player.mediaItemCount > 0) {
            player.seekTo(0, 0L)
            player.play()
        }
    }

    private fun skipPrevious() {
        if (player.currentPosition > 3_500L) {
            player.seekTo(0L)
        } else if (player.hasPreviousMediaItem()) {
            player.seekToPreviousMediaItem()
        } else if (player.mediaItemCount > 0) {
            player.seekTo(player.mediaItemCount - 1, 0L)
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
            container.preferencesRepository.setActiveQueueId(nextQueue.queue.id)
            currentQueueName = nextQueue.queue.name
            val items = nextQueue.tracks.map { track ->
                val meta = androidx.media3.common.MediaMetadata.Builder()
                    .setTitle(track.displayTitle)
                    .setArtist(track.displayArtist)
                    .setAlbumTitle(track.displayAlbum)
                    .build()
                MediaItem.Builder()
                    .setMediaId(track.id.toString())
                    .setUri(android.net.Uri.parse(track.contentUri))
                    .setMediaMetadata(meta)
                    .build()
            }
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

    private fun pushWidgetUpdate() {
        val meta = player.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Beatz Offline"
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Tap to open library"
        BeatzWidgetProvider.updateAll(
            context = this,
            title = title,
            artist = artist,
            isPlaying = player.isPlaying,
            queueName = currentQueueName,
            showQueueName = widgetShowQueueName,
            extraAction = widgetExtraAction
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(headsetClickRunnable)
        fadeJob?.cancel()
        runCatching { unregisterReceiver(noisyReceiver) }
        runCatching { audioManager?.unregisterAudioDeviceCallback(audioDeviceCallback) }
        BeatzWidgetProvider.updateAll(this, "Beatz Offline", "Tap to open library", false)
        serviceScope.cancel()
        eqManager.release()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
