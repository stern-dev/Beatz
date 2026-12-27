package com.example.data.analytics

import com.example.data.local.PlayHistoryEntity
import com.example.data.local.TrackEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

enum class WrapPeriodType(val label: String) {
    MONTHLY("Monthly"),
    YEARLY("Yearly")
}

enum class TimeOfDayBucket(val label: String, val rangeHint: String) {
    MORNING("Morning", "5–11"),
    AFTERNOON("Afternoon", "12–16"),
    EVENING("Evening", "17–21"),
    LATE_NIGHT("Late Night", "22–4")
}

data class RhythmBar(
    val label: String,
    val value: Long,
    val isPeak: Boolean
)

data class RankedTrackStat(
    val track: TrackEntity,
    val playCount: Int,
    val minutes: Long
)

data class RankedArtistStat(
    val artist: String,
    val playCount: Int,
    val minutes: Long,
    val artworkUri: String?,
    val initials: String,
    val topTrack: TrackEntity?,
    val tracks: List<TrackEntity>
)

data class RankedAlbumStat(
    val album: String,
    val artist: String,
    val playCount: Int,
    val minutes: Long,
    val artworkUri: String?,
    val initials: String,
    val tracks: List<TrackEntity>
)

data class TimeBucketStat(
    val bucket: TimeOfDayBucket,
    val playCount: Int,
    val shareFraction: Float
)

data class WrapPeriodRef(
    val year: Int,
    val month: Int // 0-based Calendar.JANUARY..DECEMBER
)

data class WrapSummary(
    val periodType: WrapPeriodType,
    val year: Int,
    val month: Int,
    val periodTitle: String,
    val totalPlays: Int,
    val totalMinutes: Long,
    val activeDays: Int,
    val totalPeriodDays: Int,
    val longestStreakDays: Int,
    val peakTimeBucket: TimeOfDayBucket,
    val timeBuckets: List<TimeBucketStat>,
    val rhythmBars: List<RhythmBar>,
    val rhythmUnitLabel: String,
    val newDiscoveriesCount: Int,
    val returningFavoritesCount: Int,
    val topTracks: List<RankedTrackStat>,
    val topArtists: List<RankedArtistStat>,
    val topAlbums: List<RankedAlbumStat>,
    val listenerVibeTitle: String,
    val listenerVibeSubtitle: String,
    val topArtistSharePercent: Int
)

object WrapAnalytics {

    fun currentPeriod(): WrapPeriodRef {
        val cal = Calendar.getInstance()
        return WrapPeriodRef(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH)
        )
    }

    fun formatPeriodTitle(periodType: WrapPeriodType, year: Int, month: Int): String {
        return if (periodType == WrapPeriodType.YEARLY) {
            year.toString()
        } else {
            val cal = Calendar.getInstance().apply {
                set(Calendar.DAY_OF_MONTH, 1)
                set(Calendar.YEAR, year)
                set(Calendar.MONTH, month)
            }
            SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(cal.time)
        }
    }

    fun latestActivePeriod(
        history: List<PlayHistoryEntity>,
        periodType: WrapPeriodType
    ): WrapPeriodRef? {
        val latest = history.maxByOrNull { it.playedAt } ?: return null
        val cal = Calendar.getInstance().apply { timeInMillis = latest.playedAt }
        return WrapPeriodRef(
            year = cal.get(Calendar.YEAR),
            month = if (periodType == WrapPeriodType.YEARLY) Calendar.JANUARY else cal.get(Calendar.MONTH)
        )
    }

    fun canStepNext(periodType: WrapPeriodType, year: Int, month: Int): Boolean {
        val now = currentPeriod()
        return if (periodType == WrapPeriodType.YEARLY) {
            year < now.year
        } else {
            year < now.year || (year == now.year && month < now.month)
        }
    }

    fun stepPeriod(periodType: WrapPeriodType, year: Int, month: Int, delta: Int): WrapPeriodRef {
        val cal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
        }
        if (periodType == WrapPeriodType.YEARLY) {
            cal.add(Calendar.YEAR, delta)
        } else {
            cal.add(Calendar.MONTH, delta)
        }
        return WrapPeriodRef(
            year = cal.get(Calendar.YEAR),
            month = cal.get(Calendar.MONTH)
        )
    }

    fun computeWrapSummary(
        tracks: List<TrackEntity>,
        allHistory: List<PlayHistoryEntity>,
        periodType: WrapPeriodType,
        year: Int,
        month: Int
    ): WrapSummary {
        val trackMap = tracks.associateBy { it.id }
        val title = formatPeriodTitle(periodType, year, month)

        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.MONTH, if (periodType == WrapPeriodType.YEARLY) Calendar.JANUARY else month)
        val startMs = cal.timeInMillis

        val totalPeriodDays = if (periodType == WrapPeriodType.YEARLY) {
            cal.getActualMaximum(Calendar.DAY_OF_YEAR)
        } else {
            cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        }

        if (periodType == WrapPeriodType.YEARLY) {
            cal.add(Calendar.YEAR, 1)
        } else {
            cal.add(Calendar.MONTH, 1)
        }
        val endMs = cal.timeInMillis

        val periodHistory = allHistory.filter { entry ->
            entry.playedAt in startMs until endMs && trackMap.containsKey(entry.trackId)
        }

        if (periodHistory.isEmpty()) {
            return WrapSummary(
                periodType = periodType,
                year = year,
                month = month,
                periodTitle = title,
                totalPlays = 0,
                totalMinutes = 0L,
                activeDays = 0,
                totalPeriodDays = totalPeriodDays,
                longestStreakDays = 0,
                peakTimeBucket = TimeOfDayBucket.EVENING,
                timeBuckets = TimeOfDayBucket.entries.map { TimeBucketStat(it, 0, 0f) },
                rhythmBars = emptyList(),
                rhythmUnitLabel = if (periodType == WrapPeriodType.YEARLY) "min / month" else "plays / day",
                newDiscoveriesCount = 0,
                returningFavoritesCount = 0,
                topTracks = emptyList(),
                topArtists = emptyList(),
                topAlbums = emptyList(),
                listenerVibeTitle = "Fresh Slate",
                listenerVibeSubtitle = "Hit play to start building your listening story.",
                topArtistSharePercent = 0
            )
        }

        val totalPlays = periodHistory.size
        val totalDurationMs = periodHistory.sumOf { entry ->
            if (entry.durationMs > 0L) entry.durationMs else (trackMap[entry.trackId]?.durationMs ?: 0L)
        }
        val totalMinutes = if (totalDurationMs > 0L) {
            (totalDurationMs / 60_000.0).roundToLong().coerceAtLeast(1L)
        } else 0L

        // Active days & longest consecutive streak within period
        val dayKeys = periodHistory.map { entry ->
            val dCal = Calendar.getInstance().apply { timeInMillis = entry.playedAt }
            dCal.get(Calendar.YEAR) * 1000 + dCal.get(Calendar.DAY_OF_YEAR)
        }.distinct().sorted()
        val activeDays = dayKeys.size
        val longestStreak = computeLongestStreak(dayKeys)

        // Time of day distribution
        val bucketCounts = mutableMapOf<TimeOfDayBucket, Int>()
        TimeOfDayBucket.entries.forEach { bucketCounts[it] = 0 }
        periodHistory.forEach { entry ->
            val hCal = Calendar.getInstance().apply { timeInMillis = entry.playedAt }
            val hour = hCal.get(Calendar.HOUR_OF_DAY)
            val bucket = when (hour) {
                in 5..11 -> TimeOfDayBucket.MORNING
                in 12..16 -> TimeOfDayBucket.AFTERNOON
                in 17..21 -> TimeOfDayBucket.EVENING
                else -> TimeOfDayBucket.LATE_NIGHT
            }
            bucketCounts[bucket] = (bucketCounts[bucket] ?: 0) + 1
        }
        val peakTimeBucket = TimeOfDayBucket.entries.maxByOrNull { bucketCounts[it] ?: 0 } ?: TimeOfDayBucket.EVENING
        val maxBucket = (bucketCounts.values.maxOrNull() ?: 1).coerceAtLeast(1)
        val timeBuckets = TimeOfDayBucket.entries.map { bucket ->
            val count = bucketCounts[bucket] ?: 0
            TimeBucketStat(
                bucket = bucket,
                playCount = count,
                shareFraction = count.toFloat() / maxBucket.toFloat()
            )
        }

        // Rhythm bars (days of month or months of year)
        val rhythmBars = if (periodType == WrapPeriodType.YEARLY) {
            val monthMinutes = LongArray(12)
            val monthPlays = IntArray(12)
            periodHistory.forEach { entry ->
                val mCal = Calendar.getInstance().apply { timeInMillis = entry.playedAt }
                val m = mCal.get(Calendar.MONTH).coerceIn(0, 11)
                monthPlays[m]++
                val dur = if (entry.durationMs > 0L) entry.durationMs else (trackMap[entry.trackId]?.durationMs ?: 0L)
                monthMinutes[m] += dur
            }
            val useMinutes = monthMinutes.sum() >= 60_000L
            val values = (0..11).map { m ->
                if (useMinutes) (monthMinutes[m] / 60_000.0).roundToLong() else monthPlays[m].toLong()
            }
            val peakVal = values.maxOrNull() ?: 0L
            val shortMonths = arrayOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")
            values.mapIndexed { m, v ->
                RhythmBar(
                    label = shortMonths[m],
                    value = v,
                    isPeak = peakVal > 0L && v == peakVal
                )
            }
        } else {
            val dayCounts = LongArray(totalPeriodDays)
            periodHistory.forEach { entry ->
                val dCal = Calendar.getInstance().apply { timeInMillis = entry.playedAt }
                val dayIdx = (dCal.get(Calendar.DAY_OF_MONTH) - 1).coerceIn(0, totalPeriodDays - 1)
                dayCounts[dayIdx]++
            }
            val peakVal = dayCounts.maxOrNull() ?: 0L
            dayCounts.mapIndexed { idx, v ->
                val dayNum = idx + 1
                val label = when {
                    dayNum == 1 || dayNum == totalPeriodDays || dayNum % 5 == 0 -> dayNum.toString()
                    else -> ""
                }
                RhythmBar(
                    label = label,
                    value = v,
                    isPeak = peakVal > 0L && v == peakVal
                )
            }
        }

        val rhythmUnitLabel = if (periodType == WrapPeriodType.YEARLY) {
            if (totalDurationMs >= 60_000L) "min / month" else "plays / month"
        } else {
            "plays / day"
        }

        // First-time discoveries vs returning favorites
        val earliestByTrack = allHistory.groupBy { it.trackId }.mapValues { (_, list) ->
            list.minOf { it.playedAt }
        }
        val uniqueTrackIds = periodHistory.map { it.trackId }.distinct()
        var newDiscoveries = 0
        var returningFavorites = 0
        uniqueTrackIds.forEach { tid ->
            val firstEver = earliestByTrack[tid] ?: Long.MAX_VALUE
            if (firstEver >= startMs) newDiscoveries++ else returningFavorites++
        }

        // Top tracks
        val topTracks = periodHistory
            .groupBy { it.trackId }
            .mapNotNull { (tid, list) ->
                val t = trackMap[tid] ?: return@mapNotNull null
                val durSum = list.sumOf { if (it.durationMs > 0L) it.durationMs else t.durationMs }
                RankedTrackStat(
                    track = t,
                    playCount = list.size,
                    minutes = (durSum / 60_000.0).roundToLong().coerceAtLeast(if (durSum > 0L) 1L else 0L)
                )
            }
            .sortedWith(compareByDescending<RankedTrackStat> { it.playCount }.thenByDescending { it.minutes })
            .take(5)

        // Top artists
        val topArtists = periodHistory
            .groupBy { trackMap[it.trackId]?.displayArtist ?: "Unknown Artist" }
            .map { (artistName, list) ->
                val durSum = list.sumOf { entry ->
                    if (entry.durationMs > 0L) entry.durationMs else (trackMap[entry.trackId]?.durationMs ?: 0L)
                }
                val artistTracks = list.mapNotNull { trackMap[it.trackId] }.distinctBy { it.id }
                val topArtistTrack = list.groupBy { it.trackId }
                    .maxByOrNull { it.value.size }
                    ?.key?.let { trackMap[it] }
                val rep = artistTracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: artistTracks.firstOrNull()
                RankedArtistStat(
                    artist = artistName,
                    playCount = list.size,
                    minutes = (durSum / 60_000.0).roundToLong().coerceAtLeast(if (durSum > 0L) 1L else 0L),
                    artworkUri = rep?.artworkUri,
                    initials = rep?.initials ?: artistName.take(2).uppercase(),
                    topTrack = topArtistTrack,
                    tracks = artistTracks
                )
            }
            .sortedWith(compareByDescending<RankedArtistStat> { it.playCount }.thenByDescending { it.minutes })
            .take(5)

        val topArtistSharePercent = if (topArtists.isNotEmpty() && totalPlays > 0) {
            ((topArtists.first().playCount * 100f) / totalPlays).toInt().coerceIn(1, 100)
        } else 0

        // Top albums
        val topAlbums = periodHistory
            .groupBy { trackMap[it.trackId]?.displayAlbum ?: "Local Audio" }
            .map { (albumName, list) ->
                val durSum = list.sumOf { entry ->
                    if (entry.durationMs > 0L) entry.durationMs else (trackMap[entry.trackId]?.durationMs ?: 0L)
                }
                val albumTracks = list.mapNotNull { trackMap[it.trackId] }.distinctBy { it.id }
                val distinctArtists = albumTracks.map { it.displayArtist }.distinct()
                val rep = albumTracks.firstOrNull { !it.artworkUri.isNullOrBlank() } ?: albumTracks.firstOrNull()
                RankedAlbumStat(
                    album = albumName,
                    artist = if (distinctArtists.size == 1) distinctArtists.first() else "${distinctArtists.size} artists",
                    playCount = list.size,
                    minutes = (durSum / 60_000.0).roundToLong().coerceAtLeast(if (durSum > 0L) 1L else 0L),
                    artworkUri = rep?.artworkUri,
                    initials = rep?.initials ?: albumName.take(2).uppercase(),
                    tracks = albumTracks
                )
            }
            .sortedWith(compareByDescending<RankedAlbumStat> { it.playCount }.thenByDescending { it.minutes })
            .take(5)

        // Tailored listener vibe persona
        val discoveryRatio = if (uniqueTrackIds.isNotEmpty()) {
            newDiscoveries.toFloat() / uniqueTrackIds.size.toFloat()
        } else 0f
        val topTrackReplayRatio = if (topTracks.isNotEmpty() && totalPlays > 0) {
            topTracks.first().playCount.toFloat() / totalPlays.toFloat()
        } else 0f

        val (vibeTitle, vibeSubtitle) = when {
            longestStreak >= 7 -> "Daily Devotee" to "You kept a $longestStreak-day streak rolling."
            topTrackReplayRatio >= 0.45f && totalPlays >= 4 -> "Replay Champion" to "When a song hits, you lock it on repeat."
            peakTimeBucket == TimeOfDayBucket.LATE_NIGHT -> "Night Owl" to "Most of your listening happened after dark."
            peakTimeBucket == TimeOfDayBucket.MORNING -> "Sunrise Listener" to "You kicked off your mornings with sound."
            peakTimeBucket == TimeOfDayBucket.EVENING -> "Golden Hour Fan" to "Evenings were your prime listening window."
            discoveryRatio >= 0.65f && uniqueTrackIds.size >= 4 -> "Deep Explorer" to "You kept discovering fresh favorites."
            else -> "Curated Listener" to "A balanced mix of replays and fresh tracks."
        }

        return WrapSummary(
            periodType = periodType,
            year = year,
            month = month,
            periodTitle = title,
            totalPlays = totalPlays,
            totalMinutes = totalMinutes,
            activeDays = activeDays,
            totalPeriodDays = totalPeriodDays,
            longestStreakDays = longestStreak,
            peakTimeBucket = peakTimeBucket,
            timeBuckets = timeBuckets,
            rhythmBars = rhythmBars,
            rhythmUnitLabel = rhythmUnitLabel,
            newDiscoveriesCount = newDiscoveries,
            returningFavoritesCount = returningFavorites,
            topTracks = topTracks,
            topArtists = topArtists,
            topAlbums = topAlbums,
            listenerVibeTitle = vibeTitle,
            listenerVibeSubtitle = vibeSubtitle,
            topArtistSharePercent = topArtistSharePercent
        )
    }

    private fun computeLongestStreak(sortedDayKeys: List<Int>): Int {
        if (sortedDayKeys.isEmpty()) return 0
        var best = 1
        var current = 1
        for (i in 1 until sortedDayKeys.size) {
            val prev = sortedDayKeys[i - 1]
            val curr = sortedDayKeys[i]
            val isConsecutive = if (prev / 1000 == curr / 1000) {
                curr - prev == 1
            } else {
                // Year boundary check (Dec 31 -> Jan 1)
                val prevCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, prev / 1000)
                    set(Calendar.DAY_OF_YEAR, prev % 1000)
                }
                val currCal = Calendar.getInstance().apply {
                    set(Calendar.YEAR, curr / 1000)
                    set(Calendar.DAY_OF_YEAR, curr % 1000)
                }
                prevCal.add(Calendar.DAY_OF_YEAR, 1)
                prevCal.get(Calendar.YEAR) == currCal.get(Calendar.YEAR) &&
                    prevCal.get(Calendar.DAY_OF_YEAR) == currCal.get(Calendar.DAY_OF_YEAR)
            }
            if (isConsecutive) {
                current++
                if (current > best) best = current
            } else {
                current = 1
            }
        }
        return best
    }
}
