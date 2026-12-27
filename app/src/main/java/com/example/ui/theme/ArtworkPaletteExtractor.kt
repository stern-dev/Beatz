package com.example.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream
import kotlin.math.max

/**
 * Lightweight, zero-dependency dominant/vibrant color extractor for local album artwork.
 * Samples a heavily downscaled bitmap (24x24) off the main thread and caches results in memory.
 */
object ArtworkPaletteExtractor {
    private val cache = LruCache<String, Int>(64)

    suspend fun extractAccentColor(
        context: Context,
        artworkUri: String?,
        fallback: Color
    ): Color {
        if (artworkUri.isNullOrBlank()) return fallback
        cache.get(artworkUri)?.let { return Color(it) }

        return withContext(Dispatchers.IO) {
            try {
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                openArtworkStream(context, artworkUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, boundsOpts)
                }

                val maxDim = max(boundsOpts.outWidth, boundsOpts.outHeight)
                var sampleSize = 1
                while (maxDim / sampleSize > 48) {
                    sampleSize *= 2
                }

                val decodeOpts = BitmapFactory.Options().apply {
                    inSampleSize = sampleSize
                    inPreferredConfig = android.graphics.Bitmap.Config.ARGB_8888
                }
                val bitmap = openArtworkStream(context, artworkUri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, decodeOpts)
                } ?: return@withContext fallback

                val scaled = try {
                    android.graphics.Bitmap.createScaledBitmap(bitmap, 24, 24, true)
                } catch (_: Throwable) {
                    bitmap
                }
                if (scaled !== bitmap) bitmap.recycle()

                val width = scaled.width
                val height = scaled.height
                val pixels = IntArray(width * height)
                scaled.getPixels(pixels, 0, width, 0, 0, width, height)
                scaled.recycle()

                var bestScore = -1f
                var bestColor = 0
                var foundVibrant = false

                var sumR = 0L
                var sumG = 0L
                var sumB = 0L
                var validCount = 0

                val hsv = FloatArray(3)
                for (px in pixels) {
                    val alpha = AndroidColor.alpha(px)
                    if (alpha < 128) continue
                    val r = AndroidColor.red(px)
                    val g = AndroidColor.green(px)
                    val b = AndroidColor.blue(px)
                    sumR += r
                    sumG += g
                    sumB += b
                    validCount++

                    AndroidColor.RGBToHSV(r, g, b, hsv)
                    val sat = hsv[1]
                    val value = hsv[2]
                    // Favor rich, balanced tones (not washed-out whites or muddy blacks)
                    if (sat < 0.22f || value < 0.20f || value > 0.96f) continue
                    val valueWeight = 1f - kotlin.math.abs(value - 0.62f)
                    val score = sat * 1.4f + valueWeight * 0.8f
                    if (score > bestScore) {
                        bestScore = score
                        bestColor = px
                        foundVibrant = true
                    }
                }

                val resultInt = when {
                    foundVibrant -> {
                        AndroidColor.colorToHSV(bestColor, hsv)
                        // Slightly clamp saturation and brightness for a refined ambient glow
                        hsv[1] = hsv[1].coerceIn(0.32f, 0.82f)
                        hsv[2] = hsv[2].coerceIn(0.45f, 0.88f)
                        AndroidColor.HSVToColor(hsv)
                    }
                    validCount > 0 -> {
                        val avg = AndroidColor.rgb(
                            (sumR / validCount).toInt(),
                            (sumG / validCount).toInt(),
                            (sumB / validCount).toInt()
                        )
                        AndroidColor.colorToHSV(avg, hsv)
                        hsv[1] = hsv[1].coerceAtLeast(0.18f)
                        hsv[2] = hsv[2].coerceIn(0.42f, 0.78f)
                        AndroidColor.HSVToColor(hsv)
                    }
                    else -> return@withContext fallback
                }

                cache.put(artworkUri, resultInt)
                Color(resultInt)
            } catch (_: Throwable) {
                fallback
            }
        }
    }

    private fun openArtworkStream(context: Context, uriString: String): InputStream? {
        return try {
            val uri = Uri.parse(uriString)
            when (uri.scheme) {
                "content", "android.resource" -> context.contentResolver.openInputStream(uri)
                "file" -> uri.path?.let { File(it).takeIf(File::exists)?.inputStream() }
                null -> File(uriString).takeIf(File::exists)?.inputStream()
                else -> context.contentResolver.openInputStream(uri)
            }
        } catch (_: Throwable) {
            null
        }
    }
}

@Composable
fun rememberArtworkAccentColor(
    artworkUri: String?,
    fallback: Color
): Color {
    val context = LocalContext.current
    var extracted by remember(artworkUri, fallback) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUri, fallback) {
        extracted = if (artworkUri.isNullOrBlank()) {
            fallback
        } else {
            ArtworkPaletteExtractor.extractAccentColor(context, artworkUri, fallback)
        }
    }

    val animated by animateColorAsState(
        targetValue = extracted,
        animationSpec = tween(durationMillis = 650),
        label = "artwork_accent_color"
    )
    return animated
}
