package com.example.data.import

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.local.TrackEntity
import com.example.data.repository.BeatzRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private data class DemoTrackSpec(
    val fileName: String,
    val title: String,
    val artist: String,
    val album: String,
    val folderPath: String,
    val folderName: String,
    val durationSec: Int,
    val bpm: Int,
    val baseFreqs: List<Double>,
    val melodyOffsets: List<Double>,
    val style: SynthStyle,
    val artworkResName: String,
    val lrc: String
)

private enum class SynthStyle {
    AMBIENT_PULSE,
    LOFI_FOCUS,
    HI_ENERGY,
    WARM_CHORD,
    NIGHT_DRIVE
}

/**
 * Generates real 16-bit mono/stereo PCM WAV loops offline so users can test
 * playback, scrubbing, 5-band EQ, speed, sleep timer, multi-queue state memory,
 * and synced .lrc lyrics immediately without importing files or needing network.
 */
class DemoTrackSeeder(
    private val context: Context,
    private val repository: BeatzRepository
) {
    private val demoDir = File(context.filesDir, "demo_tracks").apply { mkdirs() }
    private val sampleRate = 22050

    suspend fun seedDemoTracks(): Int = withContext(Dispatchers.IO) {
        val queues = repository.ensureDefaultQueues()
        val mainQueue = queues.firstOrNull { it.name.equals("Main", ignoreCase = true) } ?: queues.first()
        val focusQueue = queues.firstOrNull { it.name.equals("Focus", ignoreCase = true) }
        val workoutQueue = queues.firstOrNull { it.name.equals("Workout", ignoreCase = true) }

        val specs = buildSpecs()
        val idsByFile = mutableMapOf<String, Long>()

        for (spec in specs) {
            val wavFile = File(demoDir, spec.fileName)
            if (!wavFile.exists() || wavFile.length() < 1024L) {
                writeSynthesizedWav(wavFile, spec)
            }
            val artworkUri = "android.resource://${context.packageName}/drawable/${spec.artworkResName}"
            val track = TrackEntity(
                contentUri = Uri.fromFile(wavFile).toString(),
                fileName = spec.fileName,
                folderPath = spec.folderPath,
                folderName = spec.folderName,
                durationMs = spec.durationSec * 1000L,
                title = spec.title,
                artist = spec.artist,
                album = spec.album,
                artworkUri = artworkUri,
                isDemo = true
            )
            val id = repository.upsertImportedTrack(track, rawLrc = spec.lrc)
            if (id > 0L) idsByFile[spec.fileName] = id
        }

        // Seed queues cleanly if they are currently empty
        if (repository.getQueueTrackIds(mainQueue.id).isEmpty()) {
            repository.replaceQueueTracks(
                queueId = mainQueue.id,
                trackIds = listOfNotNull(
                    idsByFile["midnight_sonar.wav"],
                    idsByFile["emerald_horizon.wav"],
                    idsByFile["deep_prism.wav"],
                    idsByFile["kinetic_sprint.wav"],
                    idsByFile["night_relay.wav"]
                ),
                activeIndex = 0,
                positionMs = 0L
            )
        }
        if (focusQueue != null && repository.getQueueTrackIds(focusQueue.id).isEmpty()) {
            repository.replaceQueueTracks(
                queueId = focusQueue.id,
                trackIds = listOfNotNull(
                    idsByFile["deep_prism.wav"],
                    idsByFile["emerald_horizon.wav"]
                ),
                activeIndex = 0,
                positionMs = 4_200L
            )
        }
        if (workoutQueue != null && repository.getQueueTrackIds(workoutQueue.id).isEmpty()) {
            repository.replaceQueueTracks(
                queueId = workoutQueue.id,
                trackIds = listOfNotNull(
                    idsByFile["kinetic_sprint.wav"],
                    idsByFile["night_relay.wav"]
                ),
                activeIndex = 0,
                positionMs = 0L
            )
        }

        idsByFile.size
    }

    private fun writeSynthesizedWav(file: File, spec: DemoTrackSpec) {
        val totalSamples = spec.durationSec * sampleRate
        val numChannels = 2
        val bytesPerSample = 2
        val dataSize = totalSamples * numChannels * bytesPerSample
        val pcmBuffer = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)

        val beatDuration = 60.0 / spec.bpm.toDouble()
        val twoPi = 2.0 * PI

        for (i in 0 until totalSamples) {
            val t = i.toDouble() / sampleRate.toDouble()
            val barIdx = ((t / (beatDuration * 4.0)).toInt()) % spec.baseFreqs.size
            val stepIdx = ((t / (beatDuration * 0.5)).toInt()) % spec.melodyOffsets.size
            val beatPhase = (t % beatDuration) / beatDuration
            val stepPhase = (t % (beatDuration * 0.5)) / (beatDuration * 0.5)

            val root = spec.baseFreqs[barIdx]
            val melody = root * spec.melodyOffsets[stepIdx]

            var left = 0.0
            var right = 0.0

            when (spec.style) {
                SynthStyle.AMBIENT_PULSE -> {
                    val pad = 0.24 * (sin(twoPi * root * t) + 0.6 * sin(twoPi * root * 1.5 * t))
                    val shimmer = 0.14 * sin(twoPi * melody * 2.0 * t) * exp(-stepPhase * 3.8)
                    val subKick = 0.28 * sin(twoPi * (52.0 + 48.0 * exp(-beatPhase * 12.0)) * t) * exp(-beatPhase * 6.5)
                    val pan = 0.5 + 0.22 * sin(twoPi * 0.25 * t)
                    left = (pad + subKick + shimmer * pan)
                    right = (pad + subKick + shimmer * (1.0 - pan))
                }
                SynthStyle.LOFI_FOCUS -> {
                    val chord = 0.22 * (
                        sin(twoPi * root * t) +
                            0.55 * sin(twoPi * root * 1.2 * t) +
                            0.45 * sin(twoPi * root * 1.5 * t)
                        )
                    val pluck = 0.18 * sin(twoPi * melody * t) * exp(-stepPhase * 5.0)
                    val gentleBreath = 0.78 + 0.22 * sin(twoPi * 0.2 * t)
                    left = (chord * gentleBreath + pluck * 0.85)
                    right = (chord * gentleBreath + pluck * 0.45)
                }
                SynthStyle.HI_ENERGY -> {
                    val kickEnv = exp(-beatPhase * 10.5)
                    val kick = 0.42 * sin(twoPi * (48.0 + 110.0 * exp(-beatPhase * 18.0)) * t) * kickEnv
                    val bassEnv = exp(-((t % (beatDuration * 0.5)) / (beatDuration * 0.5)) * 4.5)
                    val bass = 0.24 * sin(twoPi * (root * 0.5) * t) * bassEnv
                    val arp = 0.18 * (sin(twoPi * melody * 2.0 * t) + 0.35 * sin(twoPi * melody * 4.0 * t)) * exp(-stepPhase * 4.2)
                    val stereoSwing = sin(twoPi * 1.2 * t) * 0.18
                    left = kick + bass + arp * (0.75 + stereoSwing)
                    right = kick + bass + arp * (0.75 - stereoSwing)
                }
                SynthStyle.WARM_CHORD -> {
                    val padL = 0.20 * (sin(twoPi * root * t) + 0.5 * sin(twoPi * root * 1.25 * t) + 0.35 * sin(twoPi * root * 1.875 * t))
                    val padR = 0.20 * (sin(twoPi * (root + 0.4) * t) + 0.5 * sin(twoPi * root * 1.25 * t) + 0.35 * sin(twoPi * root * 1.5 * t))
                    val bell = 0.12 * sin(twoPi * melody * 2.0 * t) * exp(-beatPhase * 3.0)
                    left = padL + bell
                    right = padR + bell * 0.7
                }
                SynthStyle.NIGHT_DRIVE -> {
                    val kick = 0.36 * sin(twoPi * (46.0 + 85.0 * exp(-beatPhase * 15.0)) * t) * exp(-beatPhase * 8.5)
                    val sawApprox = (
                        sin(twoPi * root * t) +
                            0.5 * sin(twoPi * root * 2.0 * t) +
                            0.25 * sin(twoPi * root * 3.0 * t)
                        ) * 0.16 * exp(-stepPhase * 3.0)
                    val lead = 0.16 * sin(twoPi * melody * t) * (0.6 + 0.4 * sin(twoPi * 3.5 * t))
                    left = kick + sawApprox + lead * 0.9
                    right = kick + sawApprox * 0.8 + lead * 0.65
                }
            }

            // Smooth fade-in and fade-out to avoid clicks
            val fadeIn = (t / 0.35).coerceIn(0.0, 1.0)
            val fadeOut = ((spec.durationSec - t) / 0.6).coerceIn(0.0, 1.0)
            val gain = fadeIn * fadeOut * 0.85

            val sLeft = (left * gain).coerceIn(-0.98, 0.98)
            val sRight = (right * gain).coerceIn(-0.98, 0.98)

            pcmBuffer.putShort((sLeft * 32767.0).toInt().toShort())
            pcmBuffer.putShort((sRight * 32767.0).toInt().toShort())
        }

        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(36 + dataSize)
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(numChannels.toShort())
            putInt(sampleRate)
            putInt(sampleRate * numChannels * bytesPerSample)
            putShort((numChannels * bytesPerSample).toShort())
            putShort((bytesPerSample * 8).toShort())
            put("data".toByteArray())
            putInt(dataSize)
        }

        FileOutputStream(file).use { out ->
            out.write(header.array())
            out.write(pcmBuffer.array())
        }
    }

    private fun buildSpecs(): List<DemoTrackSpec> = listOf(
        DemoTrackSpec(
            fileName = "midnight_sonar.wav",
            title = "Midnight Sonar",
            artist = "Beatz Studio",
            album = "Obsidian Sessions",
            folderPath = "Demo/Ambient",
            folderName = "Ambient",
            durationSec = 36,
            bpm = 96,
            baseFreqs = listOf(110.0, 98.0, 130.81, 87.31),
            melodyOffsets = listOf(1.0, 1.5, 1.2, 2.0, 1.5, 1.33, 1.2, 1.0),
            style = SynthStyle.AMBIENT_PULSE,
            artworkResName = "img_cover_midnight",
            lrc = """
                [00:00.00]♪ Sub-bass pulse fading in
                [00:04.50]Midnight sonar across obsidian glass
                [00:09.00]Green light rings reflect the quiet room
                [00:14.00]Zero cloud, zero noise — pure local sound
                [00:19.00]Switch queues anytime, your place stays saved
                [00:24.50]Tap any lyric line to jump straight there
                [00:30.00]Let the echo drift into stillness
            """.trimIndent()
        ),
        DemoTrackSpec(
            fileName = "deep_prism.wav",
            title = "Deep Prism",
            artist = "Kairo Offline",
            album = "Focus Architecture",
            folderPath = "Demo/Focus",
            folderName = "Focus",
            durationSec = 42,
            bpm = 78,
            baseFreqs = listOf(146.83, 110.0, 130.81, 98.0),
            melodyOffsets = listOf(1.0, 1.2, 1.5, 1.8, 1.5, 1.2, 1.33, 1.0),
            style = SynthStyle.LOFI_FOCUS,
            artworkResName = "img_cover_focus",
            lrc = """
                [00:00.00]Clear desk, sharp light, steady breath
                [00:06.00]Chords suspended through frosted emerald glass
                [00:12.00]No alerts breaking the flow state
                [00:18.50]Test the 5-band EQ for warmer mids
                [00:25.00]Adjust playback speed between 0.75x and 2.0x
                [00:32.00]Quiet focus carried into every bar
                [00:38.00]♪ Ambient tail resolving
            """.trimIndent()
        ),
        DemoTrackSpec(
            fileName = "kinetic_sprint.wav",
            title = "Kinetic Sprint",
            artist = "Volt Runner",
            album = "Pulse Cardio",
            folderPath = "Demo/Workout",
            folderName = "Workout",
            durationSec = 32,
            bpm = 132,
            baseFreqs = listOf(110.0, 110.0, 130.81, 98.0),
            melodyOffsets = listOf(1.0, 1.0, 1.5, 1.2, 1.5, 2.0, 1.5, 1.2),
            style = SynthStyle.HI_ENERGY,
            artworkResName = "img_cover_pulse",
            lrc = """
                [00:00.00]Lock in the stride — 132 BPM
                [00:04.00]Bass boost hits clean at 60Hz
                [00:08.50]Diagonal energy slicing through the dark
                [00:13.00]Hold the pace on the next interval
                [00:17.50]Every queue remembers its exact second
                [00:22.00]Push through the final climb
                [00:27.00]Cool down and breathe
            """.trimIndent()
        ),
        DemoTrackSpec(
            fileName = "emerald_horizon.wav",
            title = "Emerald Horizon",
            artist = "Beatz Studio",
            album = "Obsidian Sessions",
            folderPath = "Demo/Ambient",
            folderName = "Ambient",
            durationSec = 38,
            bpm = 84,
            baseFreqs = listOf(130.81, 110.0, 98.0, 146.83),
            melodyOffsets = listOf(1.5, 1.2, 1.0, 1.5, 1.8, 1.5, 1.2, 1.0),
            style = SynthStyle.WARM_CHORD,
            artworkResName = "img_hero_studio",
            lrc = """
                [00:00.00]Warm analog harmonics rising slow
                [00:06.50]Folders grouped cleanly by directory path
                [00:13.00]Edit titles and artists locally anytime
                [00:19.50]No files overwritten on your storage
                [00:26.00]Set a sleep timer for effortless drift
                [00:32.50]♪ Horizon fading softly
            """.trimIndent()
        ),
        DemoTrackSpec(
            fileName = "night_relay.wav",
            title = "Night Relay",
            artist = "Volt Runner",
            album = "Pulse Cardio",
            folderPath = "Demo/Workout",
            folderName = "Workout",
            durationSec = 34,
            bpm = 124,
            baseFreqs = listOf(82.41, 98.0, 110.0, 92.50),
            melodyOffsets = listOf(1.0, 1.5, 2.0, 1.5, 1.2, 1.5, 1.33, 1.0),
            style = SynthStyle.NIGHT_DRIVE,
            artworkResName = "img_cover_pulse",
            lrc = """
                [00:00.00]Ignition synth locked to the grid
                [00:05.00]Neon green reflections passing fast
                [00:10.50]Keep the beat alive in background mode
                [00:16.00]Control tracks right from the lock screen
                [00:22.00]Drop custom .lrc files beside your tracks
                [00:28.50]End of relay loop
            """.trimIndent()
        )
    )
}
