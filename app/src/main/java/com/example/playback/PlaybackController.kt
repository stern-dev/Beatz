package com.example.playback

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.data.local.RepeatModeOption
import com.example.data.local.TrackEntity
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class PlaybackSnapshot(
    val isConnected: Boolean = false,
    val isPlaying: Boolean = false,
    val currentMediaId: String? = null,
    val currentIndex: Int = 0,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val playbackSpeed: Float = 1.0f,
    val playbackPitch: Float = 1.0f,
    val skipSilenceEnabled: Boolean = false,
    val crossfadeSeconds: Int = 0,
    val loopStartMs: Long? = null,
    val loopEndMs: Long? = null
)

class PlaybackController(private val context: Context) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var tickerJob: Job? = null

    private val _snapshot = MutableStateFlow(PlaybackSnapshot())
    val snapshot: StateFlow<PlaybackSnapshot> = _snapshot.asStateFlow()

    var onTrackTransition: ((previousIndex: Int, newIndex: Int, trackEndedNaturally: Boolean) -> Unit)? = null
    var onRepeatOneCycle: (() -> Unit)? = null
    var onTrackPlayed: ((trackId: Long) -> Unit)? = null
    var onPeriodicPositionSave: ((index: Int, positionMs: Long) -> Unit)? = null
    private var pendingStopAfterTrack = false
    private var tickCounter = 0
    private var lastAutoTransitionTimestamp = 0L
    private var lastCrossfadeSeq = -1L
    private var lastCountedMediaId: String? = null
    private var currentCrossfadeMs = 0L
    private var currentPitch = 1.0f
    private var currentSpeed = 1.0f
    private var currentFadeMs = 0

    fun connect() {
        if (controllerFuture != null) return
        val token = SessionToken(context, ComponentName(context, BeatzPlaybackService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { controller ->
                    mediaController = controller
                    controller.addListener(playerListener)
                    syncSnapshotFrom(controller)
                    startTicker()
                }
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    fun setStopAfterCurrentTrack(enabled: Boolean) {
        pendingStopAfterTrack = enabled
        mediaController?.let { controller ->
            val args = Bundle().apply {
                putBoolean(BeatzPlaybackService.EXTRA_STOP_AFTER_TRACK, enabled)
            }
            controller.sendCustomCommand(
                SessionCommand(BeatzPlaybackService.ACTION_SET_STOP_AFTER_TRACK, Bundle.EMPTY),
                args
            )
        }
    }

    private fun cancelCrossfadeIfActive() {
        if (currentCrossfadeMs <= 0L) return
        val controller = mediaController ?: return
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_CANCEL_CROSSFADE, Bundle.EMPTY),
            Bundle.EMPTY
        )
    }

    fun setQueueItems(
        tracks: List<TrackEntity>,
        startIndex: Int,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val controller = mediaController ?: return
        cancelCrossfadeIfActive()
        if (tracks.isEmpty()) {
            controller.clearMediaItems()
            controller.pause()
            _snapshot.update { it.copy(currentMediaId = null, currentIndex = 0, positionMs = 0L, durationMs = 0L, isPlaying = false) }
            return
        }
        val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
        val items = tracks.map { it.toMediaItem() }
        controller.setMediaItems(items, safeIndex, startPositionMs.coerceAtLeast(0L))
        controller.prepare()
        if (autoPlay) controller.play() else controller.pause()
        syncSnapshotFrom(controller)
    }

    fun updateCurrentItemMetadata(track: TrackEntity) {
        val controller = mediaController ?: return
        val idx = (0 until controller.mediaItemCount).firstOrNull {
            controller.getMediaItemAt(it).mediaId == track.id.toString()
        } ?: return
        controller.replaceMediaItem(idx, track.toMediaItem())
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            if (currentFadeMs > 0) {
                controller.sendCustomCommand(
                    SessionCommand(BeatzPlaybackService.ACTION_PAUSE_WITH_FADE, Bundle.EMPTY),
                    Bundle.EMPTY
                )
            } else {
                controller.pause()
            }
        } else {
            if (controller.playbackState == Player.STATE_ENDED) {
                controller.seekTo(0, 0L)
            }
            if (currentFadeMs > 0) {
                controller.sendCustomCommand(
                    SessionCommand(BeatzPlaybackService.ACTION_PLAY_WITH_FADE, Bundle.EMPTY),
                    Bundle.EMPTY
                )
            } else {
                controller.play()
            }
        }
        syncSnapshotFrom(controller)
    }

    fun pause() {
        val controller = mediaController ?: return
        cancelCrossfadeIfActive()
        if (currentFadeMs > 0 && controller.isPlaying) {
            controller.sendCustomCommand(
                SessionCommand(BeatzPlaybackService.ACTION_PAUSE_WITH_FADE, Bundle.EMPTY),
                Bundle.EMPTY
            )
        } else {
            controller.pause()
        }
        syncSnapshotFrom(controller)
    }

    fun playAtIndex(index: Int, positionMs: Long = 0L) {
        val controller = mediaController ?: return
        if (index in 0 until controller.mediaItemCount) {
            cancelCrossfadeIfActive()
            controller.seekTo(index, positionMs.coerceAtLeast(0L))
            controller.prepare()
            controller.play()
            syncSnapshotFrom(controller)
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        cancelCrossfadeIfActive()
        controller.seekTo(positionMs.coerceAtLeast(0L))
        _snapshot.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun seekBy(deltaMs: Long) {
        val controller = mediaController ?: return
        val dur = controller.duration.takeIf { it > 0L } ?: _snapshot.value.durationMs
        val target = (controller.currentPosition + deltaMs).coerceIn(0L, dur.coerceAtLeast(0L))
        seekTo(target)
    }

    fun cycleAbLoop(): String {
        val snap = _snapshot.value
        val pos = currentPositionMs().coerceAtLeast(0L)
        return when {
            snap.loopStartMs == null -> {
                _snapshot.update { it.copy(loopStartMs = pos, loopEndMs = null) }
                "A set"
            }
            snap.loopEndMs == null -> {
                if (pos > snap.loopStartMs + 1_000L) {
                    _snapshot.update { it.copy(loopEndMs = pos) }
                    "A–B active"
                } else {
                    _snapshot.update { it.copy(loopStartMs = null, loopEndMs = null) }
                    "Cleared (B must be after A)"
                }
            }
            else -> {
                _snapshot.update { it.copy(loopStartMs = null, loopEndMs = null) }
                "Loop cleared"
            }
        }
    }

    fun nudgeLoopStart(deltaMs: Long) {
        val snap = _snapshot.value
        val curA = snap.loopStartMs ?: return
        val maxA = (snap.loopEndMs?.minus(1_000L) ?: snap.durationMs).coerceAtLeast(0L)
        val nextA = (curA + deltaMs).coerceIn(0L, maxA)
        _snapshot.update { it.copy(loopStartMs = nextA) }
    }

    fun nudgeLoopEnd(deltaMs: Long) {
        val snap = _snapshot.value
        val curA = snap.loopStartMs ?: return
        val curB = snap.loopEndMs ?: return
        val dur = snap.durationMs.coerceAtLeast(curA + 1_000L)
        val nextB = (curB + deltaMs).coerceIn(curA + 1_000L, dur)
        _snapshot.update { it.copy(loopEndMs = nextB) }
    }

    fun clearAbLoop() {
        _snapshot.update { it.copy(loopStartMs = null, loopEndMs = null) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        cancelCrossfadeIfActive()
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
            controller.play()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(0, 0L)
            controller.play()
        }
        syncSnapshotFrom(controller)
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        cancelCrossfadeIfActive()
        if (controller.currentPosition > 3_500L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else if (controller.mediaItemCount > 0) {
            controller.seekTo(controller.mediaItemCount - 1, 0L)
        }
        syncSnapshotFrom(controller)
    }

    fun setShuffleEnabled(enabled: Boolean) {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = enabled
        _snapshot.update { it.copy(shuffleEnabled = enabled) }
    }

    fun setRepeatMode(mode: RepeatModeOption) {
        val controller = mediaController ?: return
        controller.repeatMode = when (mode) {
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
        }
        _snapshot.update { it.copy(repeatMode = mode) }
    }

    fun setPlaybackSpeed(speed: Float) {
        currentSpeed = speed.coerceIn(0.75f, 2.0f)
        mediaController?.setPlaybackParameters(PlaybackParameters(currentSpeed, currentPitch))
        _snapshot.update { it.copy(playbackSpeed = currentSpeed) }
    }

    fun setPlaybackPitch(pitch: Float) {
        currentPitch = pitch.coerceIn(0.75f, 1.5f)
        mediaController?.setPlaybackParameters(PlaybackParameters(currentSpeed, currentPitch))
        _snapshot.update { it.copy(playbackPitch = currentPitch) }
    }

    fun setPlaybackSpeedAndPitch(speed: Float, pitch: Float) {
        currentSpeed = speed.coerceIn(0.75f, 2.0f)
        currentPitch = pitch.coerceIn(0.75f, 1.5f)
        mediaController?.setPlaybackParameters(PlaybackParameters(currentSpeed, currentPitch))
        _snapshot.update { it.copy(playbackSpeed = currentSpeed, playbackPitch = currentPitch) }
    }

    fun setSkipSilence(enabled: Boolean) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(BeatzPlaybackService.EXTRA_SKIP_SILENCE, enabled)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_SKIP_SILENCE, Bundle.EMPTY),
            args
        )
        _snapshot.update { it.copy(skipSilenceEnabled = enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        val safe = seconds.coerceIn(0, 8)
        currentCrossfadeMs = safe * 1000L
        mediaController?.let { controller ->
            val args = Bundle().apply {
                putInt(BeatzPlaybackService.EXTRA_CROSSFADE_MS, currentCrossfadeMs.toInt())
            }
            controller.sendCustomCommand(
                SessionCommand(BeatzPlaybackService.ACTION_SET_CROSSFADE, Bundle.EMPTY),
                args
            )
            if (safe == 0) {
                runCatching { controller.volume = 1f }
            }
        }
        _snapshot.update { it.copy(crossfadeSeconds = safe) }
    }

    fun applyEqualizer(
        enabled: Boolean,
        bandsDb: List<Float>,
        bassBoostStrength: Int = 0,
        virtualizerStrength: Int = 0,
        loudnessGainMb: Int = 0
    ) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(BeatzPlaybackService.EXTRA_EQ_ENABLED, enabled)
            putFloatArray(BeatzPlaybackService.EXTRA_EQ_BANDS, bandsDb.take(5).toFloatArray())
            putInt(BeatzPlaybackService.EXTRA_BASS_BOOST, bassBoostStrength.coerceIn(0, 1000))
            putInt(BeatzPlaybackService.EXTRA_VIRTUALIZER, virtualizerStrength.coerceIn(0, 1000))
            putInt(BeatzPlaybackService.EXTRA_LOUDNESS_MB, loudnessGainMb.coerceIn(0, 1000))
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_APPLY_EQ, Bundle.EMPTY),
            args
        )
    }

    fun setVolumeNormalization(enabled: Boolean) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(BeatzPlaybackService.EXTRA_NORMALIZATION, enabled)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_NORMALIZATION, Bundle.EMPTY),
            args
        )
    }

    fun setHeadsetPreferences(pauseOnDisconnect: Boolean, resumeOnConnect: Boolean) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(BeatzPlaybackService.EXTRA_PAUSE_DISCONNECT, pauseOnDisconnect)
            putBoolean(BeatzPlaybackService.EXTRA_RESUME_CONNECT, resumeOnConnect)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_HEADSET_PREFS, Bundle.EMPTY),
            args
        )
    }

    fun setPowerPreferences(
        fadeDurationMs: Int? = null,
        headsetDoubleClick: String? = null,
        headsetTripleClick: String? = null,
        notificationActionsCsv: String? = null,
        widgetExtraAction: String? = null,
        widgetShowQueueName: Boolean? = null,
        queueName: String? = null
    ) {
        if (fadeDurationMs != null) {
            currentFadeMs = fadeDurationMs.coerceIn(0, 1500)
        }
        val controller = mediaController ?: return
        val args = Bundle().apply {
            fadeDurationMs?.let { putInt(BeatzPlaybackService.EXTRA_FADE_MS, it.coerceIn(0, 1500)) }
            headsetDoubleClick?.let { putString(BeatzPlaybackService.EXTRA_HEADSET_DOUBLE, it) }
            headsetTripleClick?.let { putString(BeatzPlaybackService.EXTRA_HEADSET_TRIPLE, it) }
            notificationActionsCsv?.let { putString(BeatzPlaybackService.EXTRA_NOTIF_ACTIONS, it) }
            widgetExtraAction?.let { putString(BeatzPlaybackService.EXTRA_WIDGET_ACTION, it) }
            widgetShowQueueName?.let { putBoolean(BeatzPlaybackService.EXTRA_WIDGET_SHOW_QUEUE, it) }
            queueName?.let { putString(BeatzPlaybackService.EXTRA_QUEUE_NAME, it) }
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_POWER_PREFS, Bundle.EMPTY),
            args
        )
    }

    fun setAudioPrecision(preampDb: Float, balance: Float, mono: Boolean) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putFloat(BeatzPlaybackService.EXTRA_PREAMP_DB, preampDb.coerceIn(-12f, 12f))
            putFloat(BeatzPlaybackService.EXTRA_AUDIO_BALANCE, balance.coerceIn(-1f, 1f))
            putBoolean(BeatzPlaybackService.EXTRA_MONO_AUDIO, mono)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_AUDIO_PRECISION, Bundle.EMPTY),
            args
        )
    }

    fun setReplayGainDb(gainDb: Float) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putFloat(BeatzPlaybackService.EXTRA_REPLAY_GAIN_DB, gainDb.coerceIn(-18f, 12f))
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_REPLAY_GAIN, Bundle.EMPTY),
            args
        )
    }

    fun setCrossfeedMode(mode: com.example.data.local.CrossfeedMode) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putString(BeatzPlaybackService.EXTRA_CROSSFEED_MODE, mode.name)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_CROSSFEED, Bundle.EMPTY),
            args
        )
    }

    fun setAutoSwitchEqByDevice(enabled: Boolean) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(BeatzPlaybackService.EXTRA_AUTO_SWITCH_EQ, enabled)
        }
        controller.sendCustomCommand(
            SessionCommand(BeatzPlaybackService.ACTION_SET_DEVICE_AUTO_SWITCH, Bundle.EMPTY),
            args
        )
    }

    fun setPlayerVolume(volume: Float) {
        runCatching {
            mediaController?.volume = volume.coerceIn(0f, 1f)
        }
    }

    fun currentPositionMs(): Long = mediaController?.currentPosition ?: _snapshot.value.positionMs
    fun currentMediaItemIndex(): Int = mediaController?.currentMediaItemIndex ?: _snapshot.value.currentIndex

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            mediaController?.let { syncSnapshotFrom(it) }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val controller = mediaController ?: return
            if (playbackState == Player.STATE_ENDED && pendingStopAfterTrack) {
                pendingStopAfterTrack = false
                controller.pause()
            }
            syncSnapshotFrom(controller)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val controller = mediaController ?: return
            // Clear A-B loop when changing tracks
            _snapshot.update { it.copy(loopStartMs = null, loopEndMs = null) }
            val crossfadeSeq = controller.sessionExtras.getLong(BeatzPlaybackService.EXTRA_CROSSFADE_SEQ, 0L)
            val isCrossfadeSwap = lastCrossfadeSeq >= 0L && crossfadeSeq > lastCrossfadeSeq
            if (crossfadeSeq > lastCrossfadeSeq) {
                lastCrossfadeSeq = crossfadeSeq
            }
            val autoAdvance = reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO ||
                (isCrossfadeSwap && reason != Player.MEDIA_ITEM_TRANSITION_REASON_SEEK)
            val isRepeatOne = reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT
            if (isRepeatOne) {
                onRepeatOneCycle?.invoke()
            }
            if (autoAdvance) {
                lastAutoTransitionTimestamp = System.currentTimeMillis()
            }
            if (autoAdvance && pendingStopAfterTrack) {
                pendingStopAfterTrack = false
                setStopAfterCurrentTrack(false)
                controller.pause()
                controller.seekTo(0L)
                runCatching { controller.volume = 1f }
                onTrackTransition?.invoke(_snapshot.value.currentIndex, controller.currentMediaItemIndex, true)
            } else {
                onTrackTransition?.invoke(_snapshot.value.currentIndex, controller.currentMediaItemIndex, autoAdvance)
            }
            lastCountedMediaId = null
            syncSnapshotFrom(controller)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            while (isActive) {
                val controller = mediaController
                if (controller != null) {
                    var pos = controller.currentPosition.coerceAtLeast(0L)
                    val dur = controller.duration.takeIf { it > 0L } ?: _snapshot.value.durationMs
                    val snap = _snapshot.value
                    val loopA = snap.loopStartMs
                    val loopB = snap.loopEndMs
                    if (controller.isPlaying && loopA != null && loopB != null && pos >= loopB) {
                        controller.seekTo(loopA)
                        pos = loopA
                    }
                    // True dual-deck equal-power crossfade now runs inside BeatzPlaybackService.

                    // Count play once when playing a track past 1 second
                    val currentId = controller.currentMediaItem?.mediaId
                    if (controller.isPlaying && currentId != null && currentId != lastCountedMediaId && pos >= 1_000L) {
                        lastCountedMediaId = currentId
                        currentId.toLongOrNull()?.let { onTrackPlayed?.invoke(it) }
                    }

                    _snapshot.update {
                        it.copy(
                            isConnected = true,
                            isPlaying = controller.isPlaying,
                            currentMediaId = currentId,
                            currentIndex = controller.currentMediaItemIndex,
                            positionMs = pos,
                            durationMs = dur
                        )
                    }
                    tickCounter++
                    if (controller.isPlaying && tickCounter % 8 == 0) {
                        onPeriodicPositionSave?.invoke(controller.currentMediaItemIndex, pos)
                    }
                }
                delay(200L)
            }
        }
    }

    private fun syncSnapshotFrom(controller: MediaController) {
        if (lastCrossfadeSeq < 0L) {
            lastCrossfadeSeq = controller.sessionExtras.getLong(BeatzPlaybackService.EXTRA_CROSSFADE_SEQ, 0L)
        }
        val repeat = when (controller.repeatMode) {
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
            Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
            else -> RepeatModeOption.OFF
        }
        _snapshot.update {
            it.copy(
                isConnected = true,
                isPlaying = controller.isPlaying,
                currentMediaId = controller.currentMediaItem?.mediaId,
                currentIndex = controller.currentMediaItemIndex,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.takeIf { d -> d > 0L } ?: 0L,
                shuffleEnabled = controller.shuffleModeEnabled,
                repeatMode = repeat,
                playbackSpeed = controller.playbackParameters.speed,
                playbackPitch = controller.playbackParameters.pitch
            )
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

    fun release() {
        tickerJob?.cancel()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controllerFuture = null
        mediaController = null
    }
}
