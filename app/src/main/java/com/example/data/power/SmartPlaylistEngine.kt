package com.example.data.power

import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import org.json.JSONArray
import org.json.JSONObject

enum class SmartRuleField(val label: String, val needsValue: Boolean, val placeholder: String = "") {
    NEVER_PLAYED("Never Played", false),
    NO_LYRICS("Missing Lyrics", false),
    FAVORITES_ONLY("Favorites Only", false),
    ADDED_LAST_30_DAYS("Added in Last 30 Days", false),
    LONG_TRACKS_5M("Long Tracks (> 5 min)", false),
    PLAY_COUNT_AT_LEAST("Play Count ≥", true, "e.g. 5"),
    GENRE_CONTAINS("Genre Contains", true, "e.g. Rock"),
    ARTIST_CONTAINS("Artist Contains", true, "e.g. Daft Punk"),
    ALBUM_CONTAINS("Album Contains", true, "e.g. Discovery"),
    YEAR_EQUALS("Year Equals", true, "e.g. 2024");

    companion object {
        fun fromName(name: String?): SmartRuleField? =
            entries.firstOrNull { it.name == name }
    }
}

data class SmartRule(
    val field: SmartRuleField,
    val value: String = ""
) {
    fun summary(): String = when {
        !field.needsValue -> field.label
        value.isBlank() -> field.label
        else -> "${field.label}: ${value.trim()}"
    }
}

object SmartPlaylistEngine {
    private const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
    private const val FIVE_MINUTES_MS = 5L * 60L * 1000L

    fun encodeRules(rules: List<SmartRule>): String {
        val array = JSONArray()
        rules.forEach { rule ->
            val obj = JSONObject()
            obj.put("field", rule.field.name)
            obj.put("value", rule.value)
            array.put(obj)
        }
        return array.toString()
    }

    fun decodeRules(rulesJson: String): List<SmartRule> {
        if (rulesJson.isBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(rulesJson)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val field = SmartRuleField.fromName(obj.optString("field")) ?: continue
                    add(SmartRule(field = field, value = obj.optString("value", "")))
                }
            }
        }.getOrDefault(emptyList())
    }

    fun evaluate(
        smartPlaylist: SmartPlaylistEntity,
        tracks: List<TrackEntity>,
        lyricsTrackIds: Set<Long>,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackEntity> {
        val rules = decodeRules(smartPlaylist.rulesJson)
        if (rules.isEmpty()) return emptyList()
        return tracks.filter { track ->
            if (smartPlaylist.matchAll) {
                rules.all { matchesRule(it, track, lyricsTrackIds, nowMs) }
            } else {
                rules.any { matchesRule(it, track, lyricsTrackIds, nowMs) }
            }
        }
    }

    private fun matchesRule(
        rule: SmartRule,
        track: TrackEntity,
        lyricsTrackIds: Set<Long>,
        nowMs: Long
    ): Boolean {
        val q = rule.value.trim().lowercase()
        return when (rule.field) {
            SmartRuleField.NEVER_PLAYED -> track.playCount == 0
            SmartRuleField.NO_LYRICS -> track.id !in lyricsTrackIds
            SmartRuleField.FAVORITES_ONLY -> track.isFavorite
            SmartRuleField.ADDED_LAST_30_DAYS -> (nowMs - track.dateAdded) in 0L..THIRTY_DAYS_MS
            SmartRuleField.LONG_TRACKS_5M -> track.durationMs >= FIVE_MINUTES_MS
            SmartRuleField.PLAY_COUNT_AT_LEAST -> {
                val threshold = q.toIntOrNull() ?: 1
                track.playCount >= threshold
            }
            SmartRuleField.GENRE_CONTAINS -> q.isNotEmpty() && track.displayGenre.lowercase().contains(q)
            SmartRuleField.ARTIST_CONTAINS -> q.isNotEmpty() && (
                track.displayArtist.lowercase().contains(q) ||
                    track.displayAlbumArtist.lowercase().contains(q)
                )
            SmartRuleField.ALBUM_CONTAINS -> q.isNotEmpty() && track.displayAlbum.lowercase().contains(q)
            SmartRuleField.YEAR_EQUALS -> {
                val y = q.toIntOrNull()
                y != null && track.displayYear == y
            }
        }
    }
}
