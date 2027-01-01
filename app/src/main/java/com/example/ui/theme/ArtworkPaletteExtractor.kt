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
import kotlin.math.abs
import kotlin.math.max

/**
 * Multi-stop color palette extracted locally from album artwork.
 */
data class ArtworkPalette(
    val dominant: Color,
    val vibrant: Color,
    val muted: Color,
    val secondary: Color,
    val highlight: Color
) {
    companion object {
        fun fromFallback(primary: Color, secondary: Color): ArtworkPalette {
            val hsv = FloatArray(3)
            AndroidColor.colorToHSV(primary.toArgbInt(), hsv)
            val dom = hsv.copyOf().apply {
                this[1] = this[1].coerceIn(0.28f, 0.78f)
                this[2] = this[2].coerceIn(0.28f, 0.56f)
            }
            val mut = hsv.copyOf().apply {
                this[1] = (this[1] * 0.52f).coerceIn(0.14f, 0.42f)
                this[2] = this[2].coerceIn(0.36f, 0.66f)
            }
            val hi = hsv.copyOf().apply {
                this[1] = (this[1] * 0.72f).coerceIn(0.22f, 0.72f)
                this[2] = (this[2] + 0.24f).coerceIn(0.76f, 0.98f)
            }
            val sec = secondary
            return ArtworkPalette(
                dominant = Color(AndroidColor.HSVToColor(dom)),
                vibrant = primary,
                muted = Color(AndroidColor.HSVToColor(mut)),
                secondary = sec,
                highlight = Color(AndroidColor.HSVToColor(hi))
            )
        }
    }
}

private fun Color.toArgbInt(): Int {
    val a = (alpha * 255f).toInt().coerceIn(0, 255)
    val r = (red * 255f).toInt().coerceIn(0, 255)
    val g = (green * 255f).toInt().coerceIn(0, 255)
    val b = (blue * 255f).toInt().coerceIn(0, 255)
    return AndroidColor.argb(a, r, g, b)
}

/**
 * Lightweight, zero-dependency dominant/vibrant color extractor for local album artwork.
 * Samples a heavily downscaled bitmap (24x24) off the main thread and caches results in memory.
 */
object ArtworkPaletteExtractor {
    private val cache = LruCache<String, Int>(64)
    private val paletteCache = LruCache<String, ArtworkPalette>(64)

    suspend fun extractAccentColor(
        context: Context,
        artworkUri: String?,
        fallback: Color
    ): Color {
        if (artworkUri.isNullOrBlank()) return fallback
        cache.get(artworkUri)?.let { return Color(it) }
        return extractPalette(context, artworkUri, fallback, fallback).vibrant
    }

    suspend fun extractPalette(
        context: Context,
        artworkUri: String?,
        fallbackPrimary: Color,
        fallbackSecondary: Color
    ): ArtworkPalette {
        val fallbackPalette = ArtworkPalette.fromFallback(fallbackPrimary, fallbackSecondary)
        if (artworkUri.isNullOrBlank()) return fallbackPalette
        paletteCache.get(artworkUri)?.let { return it }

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
                } ?: return@withContext fallbackPalette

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

                // 12 hue buckets (30 degrees each) to capture both dominant & contrasting secondary hues
                val bucketCounts = IntArray(12)
                val bucketBestScore = FloatArray(12) { -1f }
                val bucketBestColor = IntArray(12)
                val bucketSumR = LongArray(12)
                val bucketSumG = LongArray(12)
                val bucketSumB = LongArray(12)

                var bestVibrantScore = -1f
                var bestVibrantColor = 0
                var foundVibrant = false
                var bestVibrantBucket = 0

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
                    val hue = hsv[0]
                    val sat = hsv[1]
                    val value = hsv[2]
                    val bucket = ((hue / 30f).toInt()).coerceIn(0, 11)
                    if (sat >= 0.14f && value >= 0.12f) {
                        bucketCounts[bucket]++
                        bucketSumR[bucket] += r
                        bucketSumG[bucket] += g
                        bucketSumB[bucket] += b
                        val bScore = sat * 1.2f + (1f - abs(value - 0.58f)) * 0.7f
                        if (bScore > bucketBestScore[bucket]) {
                            bucketBestScore[bucket] = bScore
                            bucketBestColor[bucket] = px
                        }
                    }

                    // Favor rich, balanced tones (not washed-out whites or muddy blacks)
                    if (sat < 0.22f || value < 0.20f || value > 0.96f) continue
                    val valueWeight = 1f - abs(value - 0.62f)
                    val score = sat * 1.4f + valueWeight * 0.8f
                    if (score > bestVibrantScore) {
                        bestVibrantScore = score
                        bestVibrantColor = px
                        bestVibrantBucket = bucket
                        foundVibrant = true
                    }
                }

                if (validCount == 0) return@withContext fallbackPalette

                val avgColor = AndroidColor.rgb(
                    (sumR / validCount).toInt(),
                    (sumG / validCount).toInt(),
                    (sumB / validCount).toInt()
                )

                val vibrantInt = if (foundVibrant) {
                    AndroidColor.colorToHSV(bestVibrantColor, hsv)
                    hsv[1] = hsv[1].coerceIn(0.38f, 0.86f)
                    hsv[2] = hsv[2].coerceIn(0.52f, 0.92f)
                    AndroidColor.HSVToColor(hsv)
                } else {
                    AndroidColor.colorToHSV(avgColor, hsv)
                    hsv[1] = hsv[1].coerceAtLeast(0.22f)
                    hsv[2] = hsv[2].coerceIn(0.48f, 0.82f)
                    AndroidColor.HSVToColor(hsv)
                }

                // Dominant tone from highest-population hue bucket (or average cover tone)
                val domBucket = bucketCounts.indices.maxByOrNull { bucketCounts[it] } ?: bestVibrantBucket
                val dominantInt = if (bucketCounts[domBucket] > 0) {
                    val count = bucketCounts[domBucket]
                    val domAvg = AndroidColor.rgb(
                        (bucketSumR[domBucket] / count).toInt(),
                        (bucketSumG[domBucket] / count).toInt(),
                        (bucketSumB[domBucket] / count).toInt()
                    )
                    AndroidColor.colorToHSV(domAvg, hsv)
                    hsv[1] = hsv[1].coerceIn(0.32f, 0.84f)
                    hsv[2] = hsv[2].coerceIn(0.28f, 0.56f)
                    AndroidColor.HSVToColor(hsv)
                } else {
                    AndroidColor.colorToHSV(avgColor, hsv)
                    hsv[1] = hsv[1].coerceIn(0.20f, 0.68f)
                    hsv[2] = hsv[2].coerceIn(0.26f, 0.52f)
                    AndroidColor.HSVToColor(hsv)
                }

                // Secondary hue separated by >= 2 buckets (60+ degrees) for distinct Dual-Tone covers
                val vibHue = FloatArray(3).also { AndroidColor.colorToHSV(vibrantInt, it) }
                var bestSecBucket = -1
                var bestSecWeight = -1f
                for (b in 0 until 12) {
                    if (bucketCounts[b] < 3) continue
                    val dist = minOf(abs(b - bestVibrantBucket), 12 - abs(b - bestVibrantBucket))
                    if (dist < 2) continue
                    val weight = bucketCounts[b] * (0.7f + bucketBestScore[b].coerceAtLeast(0f))
                    if (weight > bestSecWeight) {
                        bestSecWeight = weight
                        bestSecBucket = b
                    }
                }
                val secondaryInt = if (bestSecBucket >= 0 && bucketBestColor[bestSecBucket] != 0) {
                    AndroidColor.colorToHSV(bucketBestColor[bestSecBucket], hsv)
                    hsv[1] = hsv[1].coerceIn(0.40f, 0.88f)
                    hsv[2] = hsv[2].coerceIn(0.44f, 0.82f)
                    AndroidColor.HSVToColor(hsv)
                } else {
                    // Analogous hue shift derived directly from the cover art when cover is monochromatic
                    hsv[0] = (vibHue[0] + 42f) % 360f
                    hsv[1] = (vibHue[1] * 0.95f).coerceIn(0.36f, 0.82f)
                    hsv[2] = (vibHue[2] * 0.72f).coerceIn(0.36f, 0.68f)
                    AndroidColor.HSVToColor(hsv)
                }

                // Muted atmospheric mid/base tone from the artwork
                AndroidColor.colorToHSV(vibrantInt, hsv)
                hsv[1] = (hsv[1] * 0.48f).coerceIn(0.16f, 0.44f)
                hsv[2] = hsv[2].coerceIn(0.42f, 0.72f)
                val mutedInt = AndroidColor.HSVToColor(hsv)

                // Crisp lifted highlight derived from the vibrant cover color
                AndroidColor.colorToHSV(vibrantInt, hsv)
                hsv[1] = (hsv[1] * 0.62f).coerceIn(0.18f, 0.68f)
                hsv[2] = (hsv[2] + 0.24f).coerceIn(0.84f, 0.99f)
                val highlightInt = AndroidColor.HSVToColor(hsv)

                val palette = ArtworkPalette(
                    dominant = Color(dominantInt),
                    vibrant = Color(vibrantInt),
                    muted = Color(mutedInt),
                    secondary = Color(secondaryInt),
                    highlight = Color(highlightInt)
                )
                cache.put(artworkUri, vibrantInt)
                paletteCache.put(artworkUri, palette)
                palette
            } catch (_: Throwable) {
                fallbackPalette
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

@Composable
fun rememberArtworkPalette(
    artworkUri: String?,
    fallbackPrimary: Color,
    fallbackSecondary: Color
): ArtworkPalette {
    val context = LocalContext.current
    val fallback = remember(fallbackPrimary, fallbackSecondary) {
        ArtworkPalette.fromFallback(fallbackPrimary, fallbackSecondary)
    }
    var palette by remember(artworkUri, fallback) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUri, fallback) {
        palette = if (artworkUri.isNullOrBlank()) {
            fallback
        } else {
            ArtworkPaletteExtractor.extractPalette(context, artworkUri, fallbackPrimary, fallbackSecondary)
        }
    }
    return palette
}
