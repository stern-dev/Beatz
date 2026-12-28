package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.local.WidgetExtraAction
import com.example.playback.BeatzPlaybackService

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
        val extraAction = WidgetExtraAction.fromName(prefs.getString(KEY_EXTRA_ACTION, WidgetExtraAction.FAVORITE.name))
        appWidgetIds.forEach { widgetId ->
            appWidgetManager.updateAppWidget(
                widgetId,
                buildRemoteViews(context, title, artist, isPlaying, queueName, showQueue, extraAction)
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

        fun updateAll(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            queueName: String? = null,
            showQueueName: Boolean? = null,
            extraAction: WidgetExtraAction? = null
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val resolvedQueue = queueName ?: prefs.getString(KEY_QUEUE_NAME, "") ?: ""
            val resolvedShowQueue = showQueueName ?: prefs.getBoolean(KEY_SHOW_QUEUE, true)
            val resolvedExtra = extraAction ?: WidgetExtraAction.fromName(
                prefs.getString(KEY_EXTRA_ACTION, WidgetExtraAction.FAVORITE.name)
            )
            prefs.edit()
                .putString(KEY_TITLE, title)
                .putString(KEY_ARTIST, artist)
                .putBoolean(KEY_PLAYING, isPlaying)
                .putString(KEY_QUEUE_NAME, resolvedQueue)
                .putBoolean(KEY_SHOW_QUEUE, resolvedShowQueue)
                .putString(KEY_EXTRA_ACTION, resolvedExtra.name)
                .apply()

            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, BeatzWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val views = buildRemoteViews(
                context = context,
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                queueName = resolvedQueue,
                showQueueName = resolvedShowQueue,
                extraAction = resolvedExtra
            )
            ids.forEach { manager.updateAppWidget(it, views) }
        }

        private fun buildRemoteViews(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            queueName: String,
            showQueueName: Boolean,
            extraAction: WidgetExtraAction
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_beatz_player)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, artist)
            views.setImageViewResource(
                R.id.widget_play_pause,
                if (isPlaying) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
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
