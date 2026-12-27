package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a polished 1080x1350 Lyric Quote PNG card into app cache and launches the system share sheet.
 * Uses FileProvider cache-path so zero storage permissions are needed.
 */
object LyricQuoteSharer {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350

    suspend fun shareLyricQuote(
        context: Context,
        quote: String,
        trackTitle: String,
        artist: String,
        accentColor: Color,
        backgroundColor: Color,
        textColor: Color
    ): Result<Unit> {
        return try {
            val file = withContext(Dispatchers.IO) {
                renderQuoteCardPng(
                    context = context,
                    quote = quote.trim(),
                    trackTitle = trackTitle.ifBlank { "Unknown Track" },
                    artist = artist.ifBlank { "Unknown Artist" },
                    accentArgb = accentColor.toArgb(),
                    bgArgb = backgroundColor.toArgb(),
                    textArgb = textColor.toArgb()
                )
            }

            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TEXT, "\"${quote.trim()}\" — $trackTitle ($artist)")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share Lyric Quote").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun renderQuoteCardPng(
        context: Context,
        quote: String,
        trackTitle: String,
        artist: String,
        accentArgb: Int,
        bgArgb: Int,
        textArgb: Int
    ): File {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Base dark/light gradient backdrop tinted by artwork/theme accent
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
                intArrayOf(
                    blendColor(bgArgb, accentArgb, 0.24f),
                    bgArgb,
                    blendColor(bgArgb, accentArgb, 0.14f)
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // Soft glowing ambient orbs
        val orbPaint1 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                CARD_WIDTH * 0.2f,
                CARD_HEIGHT * 0.22f,
                520f,
                withAlpha(accentArgb, 95),
                android.graphics.Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(CARD_WIDTH * 0.2f, CARD_HEIGHT * 0.22f, 520f, orbPaint1)

        val orbPaint2 = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = android.graphics.RadialGradient(
                CARD_WIDTH * 0.85f,
                CARD_HEIGHT * 0.82f,
                460f,
                withAlpha(accentArgb, 70),
                android.graphics.Color.TRANSPARENT,
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawCircle(CARD_WIDTH * 0.85f, CARD_HEIGHT * 0.82f, 460f, orbPaint2)

        // Frosted inner card frame
        val cardRect = RectF(76f, 108f, CARD_WIDTH - 76f, CARD_HEIGHT - 108f)
        val cardFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(blendColor(bgArgb, textArgb, 0.06f), 190)
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardFill)

        val cardBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3f
            color = withAlpha(textArgb, 48)
        }
        canvas.drawRoundRect(cardRect, 56f, 56f, cardBorder)

        // Decorative opening quote mark
        val quoteMarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accentArgb, 210)
            textSize = 180f
            typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        }
        canvas.drawText("“", 136f, 300f, quoteMarkPaint)

        // Main lyric quote text (auto-sizes slightly for longer passages)
        val maxTextWidth = CARD_WIDTH - 272
        val textSizePx = when {
            quote.length > 180 -> 46f
            quote.length > 110 -> 56f
            quote.length > 60 -> 66f
            else -> 76f
        }
        val quotePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = textSizePx
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val layout = StaticLayout.Builder
            .obtain(quote, 0, quote.length, quotePaint, maxTextWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(14f, 1.15f)
            .build()

        val textTop = (CARD_HEIGHT * 0.44f - layout.height / 2f).coerceIn(320f, 540f)
        canvas.save()
        canvas.translate(136f, textTop)
        layout.draw(canvas)
        canvas.restore()

        // Divider above track metadata
        val dividerY = CARD_HEIGHT - 306f
        val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accentArgb, 130)
            strokeWidth = 4f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(136f, dividerY, 276f, dividerY, dividerPaint)

        // Track title & artist footer
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 42f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titleEllipsized = android.text.TextUtils.ellipsize(
            trackTitle,
            titlePaint,
            maxTextWidth.toFloat(),
            android.text.TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(titleEllipsized, 136f, dividerY + 72f, titlePaint)

        val artistPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(textArgb, 178)
            textSize = 32f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val artistEllipsized = android.text.TextUtils.ellipsize(
            artist,
            artistPaint,
            (maxTextWidth - 160).toFloat(),
            android.text.TextUtils.TruncateAt.END
        ).toString()
        canvas.drawText(artistEllipsized, 136f, dividerY + 124f, artistPaint)

        // Subtle Beatz watermark
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(accentArgb, 220)
            textSize = 32f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.08f
        }
        canvas.drawText("BEATZ", CARD_WIDTH - 136f, dividerY + 124f, brandPaint)

        val outDir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
        val outFile = File(outDir, "lyric_quote.png")
        FileOutputStream(outFile).use { fos ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, fos)
        }
        bitmap.recycle()
        return outFile
    }

    private fun withAlpha(color: Int, alpha: Int): Int {
        return android.graphics.Color.argb(
            alpha.coerceIn(0, 255),
            android.graphics.Color.red(color),
            android.graphics.Color.green(color),
            android.graphics.Color.blue(color)
        )
    }

    private fun blendColor(base: Int, tint: Int, ratio: Float): Int {
        val inv = 1f - ratio
        return android.graphics.Color.rgb(
            (android.graphics.Color.red(base) * inv + android.graphics.Color.red(tint) * ratio).toInt(),
            (android.graphics.Color.green(base) * inv + android.graphics.Color.green(tint) * ratio).toInt(),
            (android.graphics.Color.blue(base) * inv + android.graphics.Color.blue(tint) * ratio).toInt()
        )
    }
}
