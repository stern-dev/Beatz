package com.example.ui.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import com.example.data.analytics.WrapSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Renders a crisp 1080x1350 Monthly/Yearly Wrap summary PNG card into cacheDir/shared_lyrics
 * (reusing the existing FileProvider cache-path) and opens the system share sheet.
 */
object WrapCardSharer {
    private const val CARD_WIDTH = 1080
    private const val CARD_HEIGHT = 1350

    suspend fun shareWrapCard(
        context: Context,
        summary: WrapSummary,
        includeVibe: Boolean,
        accentColor: Color,
        backgroundColor: Color,
        textColor: Color
    ): Result<Unit> {
        return try {
            val file = withContext(Dispatchers.IO) {
                renderWrapCardPng(
                    context = context,
                    summary = summary,
                    includeVibe = includeVibe,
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
                putExtra(
                    Intent.EXTRA_TEXT,
                    "My ${summary.periodTitle} Beatz Wrap: ${summary.totalMinutes} min • ${summary.totalPlays} plays"
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(sendIntent, "Share ${summary.periodTitle} Wrap").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    private fun renderWrapCardPng(
        context: Context,
        summary: WrapSummary,
        includeVibe: Boolean,
        accentArgb: Int,
        bgArgb: Int,
        textArgb: Int
    ): File {
        val bitmap = Bitmap.createBitmap(CARD_WIDTH, CARD_HEIGHT, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Deep themed backdrop gradient
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(),
                intArrayOf(
                    blendColor(bgArgb, accentArgb, 0.28f),
                    bgArgb,
                    blendColor(bgArgb, accentArgb, 0.16f)
                ),
                floatArrayOf(0f, 0.52f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, CARD_WIDTH.toFloat(), CARD_HEIGHT.toFloat(), bgPaint)

        // Soft glowing orbs
        canvas.drawCircle(
            CARD_WIDTH * 0.18f,
            CARD_HEIGHT * 0.16f,
            520f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    CARD_WIDTH * 0.18f,
                    CARD_HEIGHT * 0.16f,
                    520f,
                    withAlpha(accentArgb, 110),
                    android.graphics.Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )
        canvas.drawCircle(
            CARD_WIDTH * 0.88f,
            CARD_HEIGHT * 0.84f,
            480f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    CARD_WIDTH * 0.88f,
                    CARD_HEIGHT * 0.84f,
                    480f,
                    withAlpha(accentArgb, 85),
                    android.graphics.Color.TRANSPARENT,
                    Shader.TileMode.CLAMP
                )
            }
        )

        // Glass card container
        val cardRect = RectF(64f, 76f, CARD_WIDTH - 64f, CARD_HEIGHT - 76f)
        canvas.drawRoundRect(
            cardRect,
            54f,
            54f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(blendColor(bgArgb, textArgb, 0.06f), 205)
            }
        )
        canvas.drawRoundRect(
            cardRect,
            54f,
            54f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 3f
                color = withAlpha(textArgb, 50)
            }
        )

        // Header badge
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 30f
            letterSpacing = 0.14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(
            "${summary.periodType.label.uppercase()} WRAP",
            124f,
            174f,
            labelPaint
        )

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 68f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(summary.periodTitle, 124f, 256f, titlePaint)

        // Big Hero Minutes stat
        val heroNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 148f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText(summary.totalMinutes.toString(), 120f, 434f, heroNumPaint)

        val heroSubPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(textArgb, 185)
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText(
            "minutes listened  •  ${summary.totalPlays} plays  •  ${summary.longestStreakDays}d streak",
            124f,
            492f,
            heroSubPaint
        )

        // Optional Vibe pill
        var cursorY = 548f
        if (includeVibe) {
            val pillRect = RectF(124f, cursorY, 124f + 460f, cursorY + 72f)
            canvas.drawRoundRect(
                pillRect,
                36f,
                36f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = withAlpha(accentArgb, 52) }
            )
            canvas.drawRoundRect(
                pillRect,
                36f,
                36f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = 2f
                    color = withAlpha(accentArgb, 140)
                }
            )
            val vibePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textArgb
                textSize = 30f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            canvas.drawText("Vibe: ${summary.listenerVibeTitle}", 156f, cursorY + 46f, vibePaint)
            cursorY += 126f
        } else {
            cursorY += 40f
        }

        // Top Songs Section
        val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(textArgb, 165)
            textSize = 26f
            letterSpacing = 0.12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("TOP TRACKS", 124f, cursorY, sectionPaint)
        cursorY += 26f

        val rowTitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = textArgb
            textSize = 36f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rowMetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(textArgb, 168)
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val rankPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 38f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val maxRowW = (CARD_WIDTH - 340).toFloat()
        summary.topTracks.take(3).forEachIndexed { idx, stat ->
            cursorY += 54f
            canvas.drawText("0${idx + 1}", 124f, cursorY, rankPaint)
            val tName = TextUtils.ellipsize(stat.track.displayTitle, rowTitlePaint, maxRowW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(tName, 206f, cursorY - 6f, rowTitlePaint)
            val meta = "${stat.track.displayArtist}  •  ${stat.playCount} plays"
            val mEllip = TextUtils.ellipsize(meta, rowMetaPaint, maxRowW, TextUtils.TruncateAt.END).toString()
            canvas.drawText(mEllip, 206f, cursorY + 30f, rowMetaPaint)
            cursorY += 52f
        }

        // Bottom highlight split: Top Artist + Peak Window
        val footerTop = 1040f
        canvas.drawLine(
            124f,
            footerTop - 36f,
            CARD_WIDTH - 124f,
            footerTop - 36f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = withAlpha(accentArgb, 110)
                strokeWidth = 3f
            }
        )

        canvas.drawText("TOP ARTIST", 124f, footerTop + 6f, sectionPaint)
        val topArtistName = summary.topArtists.firstOrNull()?.artist ?: "—"
        canvas.drawText(
            TextUtils.ellipsize(topArtistName, rowTitlePaint, 430f, TextUtils.TruncateAt.END).toString(),
            124f,
            footerTop + 58f,
            rowTitlePaint
        )

        canvas.drawText("PEAK TIME", 580f, footerTop + 6f, sectionPaint)
        canvas.drawText(
            summary.peakTimeBucket.label,
            580f,
            footerTop + 58f,
            rowTitlePaint
        )

        // Subtle brand footer
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            textSize = 32f
            textAlign = Paint.Align.RIGHT
            letterSpacing = 0.10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val offlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = withAlpha(textArgb, 145)
            textSize = 26f
        }
        canvas.drawText("100% Offline • Local Listening Stats", 124f, CARD_HEIGHT - 128f, offlinePaint)
        canvas.drawText("BEATZ", CARD_WIDTH - 124f, CARD_HEIGHT - 128f, brandPaint)

        val outDir = File(context.cacheDir, "shared_lyrics").apply { mkdirs() }
        val outFile = File(outDir, "wrap_recap.png")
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
