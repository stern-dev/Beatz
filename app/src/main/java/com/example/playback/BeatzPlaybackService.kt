package com.example.playback

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.BeatzApplication
import com.example.MainActivity
import com.example.widget.BeatzWidgetProvider
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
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

        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.beatz.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.beatz.WIDGET_NEXT"
        const val ACTION_WIDGET_PREV = "com.example.beatz.WIDGET_PREV"
    }

    private var mediaSession: MediaSession? = null
    private lateinit var player: ExoPlayer
    private val eqManager = BeatzEqualizerManager()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var pauseOnDisconnect = true
    private var resumeOnConnect = false
    private var pausedByDisconnect = false
    private var audioManager: AudioManager? = null

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (pauseOnDisconnect && player.isPlaying) {
                    pausedByDisconnect = true
                    player.pause()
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
                player.play()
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

        player = ExoPlayer.Builder(this)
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
        audioManager?.registerAudioDeviceCallback(audioDeviceCallback, Handler(Looper.getMainLooper()))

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

        // Apply persisted EQ & skip silence preferences right away
        val prefsRepo = (application as BeatzApplication).container.preferencesRepository
        serviceScope.launch {
            val prefs = prefsRepo.preferencesFlow.first()
            player.skipSilenceEnabled = prefs.skipSilenceEnabled
            pauseOnDisconnect = prefs.pauseOnDisconnect
            resumeOnConnect = prefs.resumeOnConnect
            eqManager.attachToSession(player.audioSessionId)
            eqManager.applyBands(
                enabled = prefs.eqEnabled,
                gainsDb = prefs.eqBandLevelsDb,
                bassStrength = prefs.bassBoostStrength,
                virtualizerStrength = prefs.virtualizerStrength,
                loudnessGainMb = prefs.loudnessGainMb
            )
            eqManager.applyNormalization(prefs.volumeNormalizationEnabled)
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
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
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
                        val enabled = args.getBoolean(EXTRA_SKIP_SILENCE, false)
                        player.skipSilenceEnabled = enabled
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
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityIntent)
            .setCallback(callback)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_WIDGET_PLAY_PAUSE -> {
                if (player.mediaItemCount > 0) {
                    if (player.isPlaying) {
                        player.pause()
                    } else {
                        if (player.playbackState == Player.STATE_ENDED) {
                            player.seekTo(0, 0L)
                        }
                        player.play()
                    }
                }
                pushWidgetUpdate()
            }
            ACTION_WIDGET_NEXT -> {
                if (player.hasNextMediaItem()) {
                    player.seekToNextMediaItem()
                    player.play()
                } else if (player.mediaItemCount > 0) {
                    player.seekTo(0, 0L)
                    player.play()
                }
                pushWidgetUpdate()
            }
            ACTION_WIDGET_PREV -> {
                if (player.currentPosition > 3_500L) {
                    player.seekTo(0L)
                } else if (player.hasPreviousMediaItem()) {
                    player.seekToPreviousMediaItem()
                } else if (player.mediaItemCount > 0) {
                    player.seekTo(player.mediaItemCount - 1, 0L)
                }
                pushWidgetUpdate()
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    private fun pushWidgetUpdate() {
        val meta = player.currentMediaItem?.mediaMetadata
        val title = meta?.title?.toString()?.takeIf { it.isNotBlank() } ?: "Beatz Offline"
        val artist = meta?.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Tap to open library"
        BeatzWidgetProvider.updateAll(
            context = this,
            title = title,
            artist = artist,
            isPlaying = player.isPlaying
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
