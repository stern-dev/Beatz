package com.example.data.power

import com.example.data.local.SmartPlaylistEntity
import com.example.data.local.TrackEntity
import org.json.JSONArray
import org.json.JSONObject

enum class SmartRuleCategory(val label: String) {
    PLAY_COUNT("Play Count"),
    DATE_ADDED("Date Added"),
    RATING("Rating"),
    LIBRARY("Library & Tags")
}

enum class SmartRuleField(
    val label: String,
    val needsValue: Boolean,
    val category: SmartRuleCategory,
    val placeholder: String = "",
    val isNumeric: Boolean = false,
    val isRatingStars: Boolean = false
) {
    // Play Count
    NEVER_PLAYED("Never Played", false, SmartRuleCategory.PLAY_COUNT),
    PLAY_COUNT_AT_LEAST("Plays ≥", true, SmartRuleCategory.PLAY_COUNT, "e.g. 5", isNumeric = true),
    PLAY_COUNT_AT_MOST("Plays ≤", true, SmartRuleCategory.PLAY_COUNT, "e.g. 2", isNumeric = true),
    PLAY_COUNT_EXACT("Plays =", true, SmartRuleCategory.PLAY_COUNT, "e.g. 3", isNumeric = true),

    // Date Added
    ADDED_WITHIN_DAYS("Added ≤ N Days Ago", true, SmartRuleCategory.DATE_ADDED, "e.g. 14", isNumeric = true),
    ADDED_OLDER_THAN_DAYS("Added > N Days Ago", true, SmartRuleCategory.DATE_ADDED, "e.g. 60", isNumeric = true),
    ADDED_LAST_30_DAYS("Added in Last 30 Days", false, SmartRuleCategory.DATE_ADDED),

    // Rating (1–5 stars, 0 = unrated)
    RATING_AT_LEAST("Rating ≥", true, SmartRuleCategory.RATING, "1–5", isNumeric = true, isRatingStars = true),
    RATING_AT_MOST("Rating ≤", true, SmartRuleCategory.RATING, "1–5", isNumeric = true, isRatingStars = true),
    RATING_EXACT("Rating =", true, SmartRuleCategory.RATING, "1–5", isNumeric = true, isRatingStars = true),
    UNRATED("Unrated Songs", false, SmartRuleCategory.RATING),

    // Library & Tags
    FAVORITES_ONLY("Favorites Only", false, SmartRuleCategory.LIBRARY),
    NO_LYRICS("Missing Lyrics", false, SmartRuleCategory.LIBRARY),
    LONG_TRACKS_5M("Long Tracks (> 5 min)", false, SmartRuleCategory.LIBRARY),
    GENRE_CONTAINS("Genre Contains", true, SmartRuleCategory.LIBRARY, "e.g. Rock"),
    ARTIST_CONTAINS("Artist Contains", true, SmartRuleCategory.LIBRARY, "e.g. Daft Punk"),
    ALBUM_CONTAINS("Album Contains", true, SmartRuleCategory.LIBRARY, "e.g. Discovery"),
    YEAR_EQUALS("Year Equals", true, SmartRuleCategory.LIBRARY, "e.g. 2024", isNumeric = true);

    companion object {
        fun fromName(name: String?): SmartRuleField? =
            entries.firstOrNull { it.name == name }
    }
}

enum class SmartPlaylistSort(val label: String) {
    DEFAULT("Default"),
    HIGHEST_RATED("Highest Rated"),
    MOST_PLAYED("Most Played"),
    LEAST_PLAYED("Least Played"),
    NEWEST_ADDED("Newest Added"),
    OLDEST_ADDED("Oldest Added"),
    TITLE_AZ("Title A–Z"),
    DURATION_DESC("Longest First");

    companion object {
        fun fromName(name: String?): SmartPlaylistSort =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

data class SmartRule(
    val field: SmartRuleField,
    val value: String = ""
) {
    fun summary(): String = when {
        !field.needsValue -> field.label
        value.isBlank() -> field.label
        field.isRatingStars -> "${field.label} ${value.trim()}★"
        field == SmartRuleField.ADDED_WITHIN_DAYS -> "Added in last ${value.trim()} day(s)"
        field == SmartRuleField.ADDED_OLDER_THAN_DAYS -> "Added over ${value.trim()} day(s) ago"
        else -> "${field.label} ${value.trim()}"
    }
}

data class SmartPlaylistConfig(
    val rules: List<SmartRule> = emptyList(),
    val sortOrder: SmartPlaylistSort = SmartPlaylistSort.DEFAULT,
    val trackLimit: Int? = null
) {
    fun metaSummary(): String = buildList {
        if (sortOrder != SmartPlaylistSort.DEFAULT) add(sortOrder.label)
        if (trackLimit != null && trackLimit > 0) add("Top $trackLimit")
    }.joinToString(" • ")
}

object SmartPlaylistEngine {
    private const val DAY_MS = 24L * 60L * 60L * 1000L
    private const val THIRTY_DAYS_MS = 30L * DAY_MS
    private const val FIVE_MINUTES_MS = 5L * 60L * 1000L

    fun encodeConfig(config: SmartPlaylistConfig): String {
        val rulesArray = JSONArray()
        config.rules.forEach { rule ->
            val obj = JSONObject()
            obj.put("field", rule.field.name)
            obj.put("value", rule.value)
            rulesArray.put(obj)
        }
        return JSONObject().apply {
            put("rules", rulesArray)
            put("sort", config.sortOrder.name)
            if (config.trackLimit != null && config.trackLimit > 0) {
                put("limit", config.trackLimit)
            }
        }.toString()
    }

    fun decodeConfig(rulesJson: String): SmartPlaylistConfig {
        val trimmed = rulesJson.trim()
        if (trimmed.isBlank()) return SmartPlaylistConfig()
        return runCatching {
            if (trimmed.startsWith("[")) {
                SmartPlaylistConfig(rules = parseRulesArray(JSONArray(trimmed)))
            } else {
                val root = JSONObject(trimmed)
                val rulesArr = root.optJSONArray("rules") ?: JSONArray()
                val sort = SmartPlaylistSort.fromName(root.optString("sort"))
                val limitRaw = root.optInt("limit", 0)
                SmartPlaylistConfig(
                    rules = parseRulesArray(rulesArr),
                    sortOrder = sort,
                    trackLimit = limitRaw.takeIf { it > 0 }
                )
            }
        }.getOrDefault(SmartPlaylistConfig())
    }

    fun encodeRules(rules: List<SmartRule>): String =
        encodeConfig(SmartPlaylistConfig(rules = rules))

    fun decodeRules(rulesJson: String): List<SmartRule> =
        decodeConfig(rulesJson).rules

    private fun parseRulesArray(array: JSONArray): List<SmartRule> = buildList {
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val field = SmartRuleField.fromName(obj.optString("field")) ?: continue
            add(SmartRule(field = field, value = obj.optString("value", "")))
        }
    }

    fun evaluate(
        smartPlaylist: SmartPlaylistEntity,
        tracks: List<TrackEntity>,
        lyricsTrackIds: Set<Long>,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackEntity> {
        val config = decodeConfig(smartPlaylist.rulesJson)
        return evaluateConfig(config, smartPlaylist.matchAll, tracks, lyricsTrackIds, nowMs)
    }

    fun evaluateConfig(
        config: SmartPlaylistConfig,
        matchAll: Boolean,
        tracks: List<TrackEntity>,
        lyricsTrackIds: Set<Long>,
        nowMs: Long = System.currentTimeMillis()
    ): List<TrackEntity> {
        if (config.rules.isEmpty()) return emptyList()
        val matched = tracks.filter { track ->
            if (matchAll) {
                config.rules.all { matchesRule(it, track, lyricsTrackIds, nowMs) }
            } else {
                config.rules.any { matchesRule(it, track, lyricsTrackIds, nowMs) }
            }
        }
        val sorted = when (config.sortOrder) {
            SmartPlaylistSort.DEFAULT -> matched
            SmartPlaylistSort.HIGHEST_RATED -> matched.sortedWith(
                compareByDescending<TrackEntity> { it.rating }.thenBy { it.displayTitle.lowercase() }
            )
            SmartPlaylistSort.MOST_PLAYED -> matched.sortedWith(
                compareByDescending<TrackEntity> { it.playCount }.thenBy { it.displayTitle.lowercase() }
            )
            SmartPlaylistSort.LEAST_PLAYED -> matched.sortedWith(
                compareBy<TrackEntity> { it.playCount }.thenBy { it.displayTitle.lowercase() }
            )
            SmartPlaylistSort.NEWEST_ADDED -> matched.sortedByDescending { it.dateAdded }
            SmartPlaylistSort.OLDEST_ADDED -> matched.sortedBy { it.dateAdded }
            SmartPlaylistSort.TITLE_AZ -> matched.sortedBy { it.displayTitle.lowercase() }
            SmartPlaylistSort.DURATION_DESC -> matched.sortedByDescending { it.durationMs }
        }
        val limit = config.trackLimit
        return if (limit != null && limit > 0) sorted.take(limit) else sorted
    }

    private fun matchesRule(
        rule: SmartRule,
        track: TrackEntity,
        lyricsTrackIds: Set<Long>,
        nowMs: Long
    ): Boolean {
        val q = rule.value.trim().lowercase()
        val ageMs = (nowMs - track.dateAdded).coerceAtLeast(0L)
        return when (rule.field) {
            SmartRuleField.NEVER_PLAYED -> track.playCount == 0
            SmartRuleField.PLAY_COUNT_AT_LEAST -> {
                val threshold = q.toIntOrNull()?.coerceAtLeast(0) ?: 1
                track.playCount >= threshold
            }
            SmartRuleField.PLAY_COUNT_AT_MOST -> {
                val threshold = q.toIntOrNull()?.coerceAtLeast(0) ?: return false
                track.playCount <= threshold
            }
            SmartRuleField.PLAY_COUNT_EXACT -> {
                val exact = q.toIntOrNull()?.coerceAtLeast(0) ?: return false
                track.playCount == exact
            }
            SmartRuleField.ADDED_WITHIN_DAYS -> {
                val days = q.toLongOrNull()?.coerceAtLeast(1L) ?: return false
                ageMs <= days * DAY_MS
            }
            SmartRuleField.ADDED_OLDER_THAN_DAYS -> {
                val days = q.toLongOrNull()?.coerceAtLeast(0L) ?: return false
                ageMs > days * DAY_MS
            }
            SmartRuleField.ADDED_LAST_30_DAYS -> ageMs in 0L..THIRTY_DAYS_MS
            SmartRuleField.RATING_AT_LEAST -> {
                val stars = q.toIntOrNull()?.coerceIn(1, 5) ?: return false
                track.rating >= stars
            }
            SmartRuleField.RATING_AT_MOST -> {
                val stars = q.toIntOrNull()?.coerceIn(1, 5) ?: return false
                track.rating in 1..stars
            }
            SmartRuleField.RATING_EXACT -> {
                val stars = q.toIntOrNull()?.coerceIn(1, 5) ?: return false
                track.rating == stars
            }
            SmartRuleField.UNRATED -> track.rating == 0
            SmartRuleField.NO_LYRICS -> track.id !in lyricsTrackIds
            SmartRuleField.FAVORITES_ONLY -> track.isFavorite
            SmartRuleField.LONG_TRACKS_5M -> track.durationMs >= FIVE_MINUTES_MS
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
