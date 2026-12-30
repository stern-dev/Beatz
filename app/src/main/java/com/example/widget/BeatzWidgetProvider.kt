package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.WidgetExtraAction
import com.example.playback.BeatzPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.min

class BeatzWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val title = prefs.getString(KEY_TITLE, "Beatz Offline") ?: "Beatz Offline"
        val artist = prefs.getString(KEY_ARTIST, "Tap to open library") ?: "Tap to open library"
        val isPlaying = prefs.getBoolean(KEY_PLAYING, false)
        val queueName = prefs.getString(KEY_QUEUE_NAME, "") ?: ""
        val showQueue = prefs.getBoolean(KEY_SHOW_QUEUE, true)
        val extraAction = WidgetExtraAction.fromName(
            prefs.getString(KEY_EXTRA_ACTION, WidgetExtraAction.FAVORITE.name)
        )
        val artworkUri = prefs.getString(KEY_ARTWORK_URI, null)
        val positionMs = prefs.getLong(KEY_POSITION_MS, 0L)
        val durationMs = prefs.getLong(KEY_DURATION_MS, 0L)
        val artworkBitmap = loadRoundedArtworkBitmap(context, artworkUri)

        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(
                widgetId,
                buildRemoteViews(
                    context = context,
                    title = title,
                    artist = artist,
                    isPlaying = isPlaying,
                    queueName = queueName,
                    showQueueName = showQueue,
                    extraAction = extraAction,
                    artworkBitmap = artworkBitmap,
                    positionMs = positionMs,
                    durationMs = durationMs
                )
            )
        }
    }

    companion object {
        private const val PREFS_NAME = "beatz_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_PLAYING = "is_playing"
        private const val KEY_QUEUE_NAME = "queue_name"
        private const val KEY_SHOW_QUEUE = "show_queue"
        private const val KEY_EXTRA_ACTION = "extra_action"
        private const val KEY_ARTWORK_URI = "artwork_uri"
        private const val KEY_POSITION_MS = "position_ms"
        private const val KEY_DURATION_MS = "duration_ms"

        private const val ARTWORK_SIZE_PX = 128
        private const val ARTWORK_CORNER_RADIUS_PX = 24f

        private val cacheLock = Any()
        private var cachedArtworkUri: String? = null
        private var cachedArtworkBitmap: Bitmap? = null

        suspend fun updateAllAsync(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            queueName: String? = null,
            showQueueName: Boolean? = null,
            extraAction: WidgetExtraAction? = null,
            artworkUri: String? = null,
            positionMs: Long = 0L,
            durationMs: Long = 0L
        ) {
            val bitmap = withContext(Dispatchers.IO) {
                loadRoundedArtworkBitmap(context.applicationContext, artworkUri)
            }
            updateAll(
                context = context,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                queueName = queueName,
                showQueueName = showQueueName,
                extraAction = extraAction,
                artworkUri = artworkUri,
                artworkBitmap = bitmap,
                positionMs = positionMs,
                durationMs = durationMs
            )
        }

        fun updateAll(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            queueName: String? = null,
            showQueueName: Boolean? = null,
            extraAction: WidgetExtraAction? = null,
            artworkUri: String? = null,
            artworkBitmap: Bitmap? = null,
            positionMs: Long = 0L,
            durationMs: Long = 0L
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val resolvedQueue = queueName ?: prefs.getString(KEY_QUEUE_NAME, "") ?: ""
            val resolvedShowQueue = showQueueName ?: prefs.getBoolean(KEY_SHOW_QUEUE, true)
            val resolvedExtra = extraAction ?: WidgetExtraAction.fromName(
                prefs.getString(KEY_EXTRA_ACTION, WidgetExtraAction.FAVORITE.name)
            )
            val safePosition = positionMs.coerceAtLeast(0L)
            val safeDuration = durationMs.coerceAtLeast(0L)
            prefs.edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putBoolean(KEY_PLAYING, isPlaying)
                .putString(KEY_QUEUE_NAME, resolvedQueue)
                .putBoolean(KEY_SHOW_QUEUE, resolvedShowQueue)
                .putString(KEY_EXTRA_ACTION, resolvedExtra.name)
                .putString(KEY_ARTWORK_URI, artworkUri)
                .putLong(KEY_POSITION_MS, safePosition)
                .putLong(KEY_DURATION_MS, safeDuration)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, BeatzWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val resolvedBitmap = artworkBitmap ?: cachedBitmapIfMatching(artworkUri)
            val views = buildRemoteViews(
                context = context,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                queueName = resolvedQueue,
                showQueueName = resolvedShowQueue,
                extraAction = resolvedExtra,
                artworkBitmap = resolvedBitmap,
                positionMs = safePosition,
                durationMs = safeDuration
            )
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun cachedBitmapIfMatching(uriString: String?): Bitmap? {
            if (uriString.isNullOrBlank()) return null
            return synchronized(cacheLock) {
                val bmp = cachedArtworkBitmap
                if (cachedArtworkUri == uriString && bmp != null && !bmp.isRecycled) bmp else null
            }
        }

        private fun loadRoundedArtworkBitmap(context: Context, uriString: String?): Bitmap? {
            if (uriString.isNullOrBlank()) {
                synchronized(cacheLock) {
                    cachedArtworkUri = null
                    cachedArtworkBitmap = null
                }
                return null
            }
            synchronized(cacheLock) {
                val existing = cachedArtworkBitmap
                if (cachedArtworkUri == uriString && existing != null && !existing.isRecycled) {
                    return existing
                }
            }

            val decoded = runCatching {
                val raw = decodeSampledBitmap(context, uriString, ARTWORK_SIZE_PX) ?: return@runCatching null
                val rounded = cropCenterRounded(raw, ARTWORK_SIZE_PX, ARTWORK_CORNER_RADIUS_PX)
                if (rounded !== raw) raw.recycle()
                rounded
            }.getOrNull()

            synchronized(cacheLock) {
                cachedArtworkUri = if (decoded != null) uriString else null
                cachedArtworkBitmap = decoded
            }
            return decoded
        }

        private fun decodeSampledBitmap(context: Context, uriString: String, targetSize: Int): Bitmap? {
            val uri = Uri.parse(uriString)
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            openStream(context, uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: return null

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sampleSize = 1
            val minSide = min(bounds.outWidth, bounds.outHeight)
            while (minSide / (sampleSize * 2) >= targetSize) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            return openStream(context, uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }

        private fun openStream(context: Context, uri: Uri) = when (uri.scheme) {
            "file" -> uri.path?.let { path ->
                val f = File(path)
                if (f.exists()) f.inputStream() else null
            }
            else -> runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()
        }

        private fun cropCenterRounded(source: Bitmap, sizePx: Int, radiusPx: Float): Bitmap {
            val output = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(output)
            val scale = max(
                sizePx.toFloat() / source.width.toFloat(),
                sizePx.toFloat() / source.height.toFloat()
            )
            val dx = (sizePx - source.width * scale) * 0.5f
            val dy = (sizePx - source.height * scale) * 0.5f
            val matrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(dx, dy)
            }
            val shader = BitmapShader(source, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply {
                setLocalMatrix(matrix)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.shader = shader
            }
            val rect = RectF(0f, 0f, sizePx.toFloat(), sizePx.toFloat())
            canvas.drawRoundRect(rect, radiusPx, radiusPx, paint)
            return output
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            queueName: String,
            showQueueName: Boolean,
            extraAction: WidgetExtraAction,
            artworkBitmap: Bitmap?,
            positionMs: Long,
            durationMs: Long
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_beatz_player)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )

            if (artworkBitmap != null && !artworkBitmap.isRecycled) {
                views.setViewPadding(R.id.widget_icon, 0, 0, 0, 0)
                views.setInt(R.id.widget_icon, "setBackgroundResource", 0)
                views.setImageViewBitmap(R.id.widget_icon, artworkBitmap)
            } else {
                val padPx = (10f * context.resources.displayMetrics.density).toInt()
                views.setViewPadding(R.id.widget_icon, padPx, padPx, padPx, padPx)
                views.setInt(
                    R.id.widget_icon,
                    "setBackgroundResource",
                    R.drawable.bg_widget_artwork_fallback
                )
                views.setImageViewResource(R.id.widget_icon, R.drawable.ic_widget_note)
            }

            val progress = if (durationMs > 0L) {
                ((positionMs.toFloat() / durationMs.toFloat()) * 1000f).toInt().coerceIn(0, 1000)
            } else {
                0
            }
            views.setProgressBar(R.id.widget_progress, 1000, progress, false)
            views.setViewVisibility(
                R.id.widget_progress,
                if (durationMs > 0L) View.VISIBLE else View.INVISIBLE
            )

            if (showQueueName && queueName.isNotBlank()) {
                views.setTextViewText(R.id.widget_queue_label, queueName)
                views.setViewVisibility(R.id.widget_queue_label, View.VISIBLE)
            } else {
                views.setViewVisibility(R.id.widget_queue_label, View.GONE)
            }

            if (extraAction == WidgetExtraAction.NONE) {
                views.setViewVisibility(R.id.widget_extra_action, View.GONE)
            } else {
                views.setViewVisibility(R.id.widget_extra_action, View.VISIBLE)
                val iconRes = when (extraAction) {
                    WidgetExtraAction.FAVORITE -> R.drawable.ic_action_fav
                    WidgetExtraAction.BOOKMARK -> R.drawable.ic_action_bookmark
                    WidgetExtraAction.SHUFFLE -> R.drawable.ic_action_shuffle
                    WidgetExtraAction.REPEAT -> R.drawable.ic_action_repeat
                    WidgetExtraAction.NONE -> R.drawable.ic_action_fav
                }
                views.setImageViewResource(R.id.widget_extra_action, iconRes)
                views.setOnClickPendingIntent(
                    R.id.widget_extra_action,
                    servicePendingIntent(context, 104, BeatzPlaybackService.ACTION_WIDGET_EXTRA)
                )
            }

            val openAppIntent = PendingIntent.getActivity(
                context,
                100,
                Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
                },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_text_container, openAppIntent)
            views.setOnClickPendingIntent(R.id.widget_icon, openAppIntent)

            views.setOnClickPendingIntent(
                R.id.widget_prev,
                servicePendingIntent(context, 101, BeatzPlaybackService.ACTION_WIDGET_PREV)
            )
            views.setOnClickPendingIntent(
                R.id.widget_play_pause,
                servicePendingIntent(context, 102, BeatzPlaybackService.ACTION_WIDGET_PLAY_PAUSE)
            )
            views.setOnClickPendingIntent(
                R.id.widget_next,
                servicePendingIntent(context, 103, BeatzPlaybackService.ACTION_WIDGET_NEXT)
            )
            return views
        }

        private fun servicePendingIntent(
            context: Context,
            requestCode: Int,
            action: String
        ): PendingIntent {
            val intent = Intent(context, BeatzPlaybackService::class.java).apply {
                this.action = action
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                PendingIntent.getForegroundService(context, requestCode, intent, flags)
            } else {
                PendingIntent.getService(context, requestCode, intent, flags)
            }
        }
    }
}
