package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.winters.octo.design.GlassField
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.SwitchRow
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

const val ARTIST_COMMUNITY_SETTING = "Artist community data"
const val LISTEN_BRAINZ_CARD = "ListenBrainz (read only)"

@Composable
fun ListenBrainzCard() {
    SettingsCard(LISTEN_BRAINZ_CARD, OctoIcons.Wave) {
        SettingRow("ListenBrainz username", "Read public charts and listening history. Leave blank to disable profile reads. Navidrome handles scrobbling.") {
            Box(Modifier.width(260.dp)) {
                GlassField(Ter0Settings.listenBrainzUser, Ter0Settings::listenBrainz, Modifier.fillMaxWidth(), placeholder = "username")
            }
        }
        SwitchRow(ARTIST_COMMUNITY_SETTING, "Show ListenBrainz rankings and MusicBrainz artist details using public artist IDs.",
            Ter0Settings.artistCommunity, change = Ter0Settings::artistCommunity)
    }
}

internal val listenPace = RequestPace(1050)
private const val PAGE_SIZE = 1000

internal fun JsonObject.word(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
private fun JsonObject.list(key: String) = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
internal fun JsonObject.ids() = (this["artist_mbids"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull.identifier() }
private fun JsonObject.fields(name: String) = this[name] as? JsonObject ?: JsonObject(emptyMap())

private fun musicLink(kind: String, id: String?) = id?.let { "https://musicbrainz.org/$kind/$it" }
private fun chartRow(row: JsonObject, kind: String): ChartEntry? {
    val name = row.word(if (kind == "recording") "track_name" else "${kind}_name") ?: return null
    val id = row.word("${kind}_mbid").identifier()
    return ChartEntry(name, if (kind == "artist") "" else row.word("artist_name").orEmpty(),
        row.word("listen_count")?.toLongOrNull() ?: 0, musicLink(kind, id), id, row.ids(), row.word("release_mbid"), row.word("release_group_mbid").identifier())
}

// Only public GETs. A rolling ListenBrainz "month" is not our calendar
// month. Page actual listens for exact local dates and historical reviews.
internal class ListenBrainz(
    private val http: OkHttpClient, private val username: String,
    private val base: String = "https://api.listenbrainz.org/1/", private val pace: RequestPace = listenPace,
) {
    private suspend fun get(path: String, stats: Boolean = false, params: Map<String, String> = emptyMap()): JsonObject {
        require(username.isNotBlank() && username !in listOf(".", ".."))
        val url = base.toHttpUrl().newBuilder().apply {
            if (stats) addPathSegment("stats")
            addPathSegment("user").addPathSegment(username).addPathSegment(path)
            params.forEach { (k, v) -> addQueryParameter(k, v) }
        }.build()
        val request = Request.Builder().url(url).header("User-Agent", "zer0play/1.4 (https://github.com/Ter0zak/zer0play)").build()
        pace.waitTurn()
        val (response, body) = runInterruptible(Dispatchers.IO) {
            http.newCall(request).execute().use { it to if (it.code == 200) it.body.string() else "" }
        }
        pace.observe(response)
        return when (response.code) {
            204 -> JsonObject(emptyMap())
            404 -> throw IOException("No public ListenBrainz profile found.")
            429 -> throw IOException("ListenBrainz is busy. Try again later.")
            200 -> {
                val root = Json.parseToJsonElement(body) as? JsonObject
                root?.get("payload") as? JsonObject ?: throw IOException("Missing ListenBrainz data.")
            }
            else -> throw IOException("ListenBrainz returned HTTP ${response.code}.")
        }
    }

    suspend fun review(
        index: LibraryIndex, range: StatsRange?, zone: ZoneId = ZoneId.systemDefault(),
        limit: Int = 50, history: ReviewHistory = ReviewHistory(),
        onProgress: (Long, Long) -> Unit = { _, _ -> },
    ): StatsView =
        withContext(Dispatchers.Default) {
            if (range == null) {
                suspend fun top(kind: String) = get(kind, true, mapOf("range" to "all_time", "count" to "50"))
                val plays = get("listen-count").word("count")?.toLongOrNull() ?: error("Missing listen count")
                history.allTimeLock.withLock {
                    val saved = history.allTimeBrainz
                    if (plays > 0 && saved?.expected == plays && saved.totals.count == plays) {
                        return@withContext saved.totals.view(limit)
                    }
                    if (plays == 0L) {
                        history.allTimeBrainz = null
                        history.allTimeChartsMissingUntil = Instant.EPOCH
                        return@withContext chartView(emptyList(), emptyList(), emptyList(), 0, 0, 0, index, limit)
                    }
                    val charts = if (Instant.now() < history.allTimeChartsMissingUntil) {
                        chartView(emptyList(), emptyList(), emptyList(), plays, null, null, index, limit)
                    } else {
                        val artists = top("artists")
                        val albums = top("releases")
                        val songs = top("recordings")
                        chartView(artists.list("artists").mapNotNull { chartRow(it, "artist") },
                            albums.list("releases").mapNotNull { chartRow(it, "release") },
                            songs.list("recordings").mapNotNull { chartRow(it, "recording") }, plays,
                            songs.word("total_recording_count")?.toLongOrNull(), artists.word("total_artist_count")?.toLongOrNull(), index, limit)
                            .also {
                                if (artists.isEmpty() && albums.isEmpty() && songs.isEmpty()) {
                                    history.allTimeChartsMissingUntil = Instant.now().plusSeconds(300)
                                }
                            }
                    }
                    if (charts.topArtists.isNotEmpty() && charts.topAlbums.isNotEmpty() && charts.topSongs.isNotEmpty()) {
                        return@withContext charts
                    }
                    try {
                        historyReview(index, zone, limit, history, charts, onProgress)
                    } catch (_: IOException) {
                        if (saved != null && saved.totals.count > 0 && charts.topSongs.isEmpty()) {
                            saved.totals.view(limit).copy(plays = plays, heardMs = charts.heardMs, chartsPending = true)
                        } else charts.copy(chartsPending = true)
                    }
                }
            } else {
                val totals = ListenTotals(index, range)
                val days = history.brainz.read(range.start, range.end, LocalDate.now(zone), emptyList()) { start, end ->
                    listens(start, end, zone)
                }
                // Newest first, as in the original paginated response.
                for ((day, listens) in days.entries.reversed()) {
                    for (listen in listens) totals.add(day, listen)
                }
                totals.view(limit)
            }
        }

    private suspend fun historyReview(
        index: LibraryIndex, zone: ZoneId, limit: Int, history: ReviewHistory,
        charts: StatsView, onProgress: (Long, Long) -> Unit,
    ): StatsView {
        val plays = charts.plays
        val before = Instant.now().epochSecond + 1
        val saved = history.allTimeBrainz
        // Stage new listens separately. A deletion or backdated import makes
        // the count disagree, in which case the old totals cannot be extended.
        if (saved != null && plays > saved.expected && saved.newest > 0) {
            val extra = ListenTotals(index, null)
            var newest = saved.newest
            // Include one older listen so a normal append ends in a single request.
            val batch = minOf(PAGE_SIZE.toLong(), plays - saved.expected + 1).toInt()
            pages(saved.newest + 1, before, zone, { day, credit, at ->
                newest = maxOf(newest, at)
                extra.add(day, credit)
            }, pageSize = batch)
            if (extra.count == plays - saved.expected) {
                saved.totals.merge(extra)
                saved.newest = newest
                saved.expected = plays
            }
        }
        val state = saved?.takeIf { it.expected == plays } ?: AllTimeHistory(plays, ListenTotals(index, null))
            .also { history.allTimeBrainz = it }
        val totals = state.totals
        if (totals.count < plays) {
            onProgress(totals.count, plays)
            pages(0, state.oldest ?: before, zone, { day, credit, at ->
                totals.add(day, credit)
                state.newest = maxOf(state.newest, at)
                state.oldest = minOf(state.oldest ?: at, at)
            }) { onProgress(totals.count, plays) }
        }
        if (totals.count == 0L) return charts.copy(chartsPending = true)
        if (totals.count < plays) return totals.view(limit).copy(
            plays = plays, heardMs = plays * index.chartLibrary.averageDurationMs, chartsPending = true,
        )
        return totals.view(limit)
    }

    private suspend fun listens(start: LocalDate, end: LocalDate, zone: ZoneId): Map<LocalDate, List<ListenCredit>> {
        val from = start.atStartOfDay(zone).toEpochSecond()
        val days = mutableMapOf<LocalDate, MutableList<ListenCredit>>()
        pages(from, end.atStartOfDay(zone).toEpochSecond(), zone, { day, credit, _ ->
            days.getOrPut(day) { mutableListOf() }.add(credit)
        })
        return days
    }

    private suspend fun pages(
        from: Long, until: Long, zone: ZoneId,
        add: (LocalDate, ListenCredit, Long) -> Unit, pageSize: Int = PAGE_SIZE, afterPage: () -> Unit = {},
    ) {
        var before = until
        while (before > from) {
            val payload = get("listens", params = mapOf("max_ts" to "$before", "count" to "$pageSize"))
            if (payload["listens"] !is JsonArray) throw IOException("Missing ListenBrainz history.")
            val page = payload.list("listens")
            var oldest = before
            for (listen in page) {
                val at = listen.word("listened_at")?.toLongOrNull() ?: continue
                oldest = minOf(at, oldest)
                if (at in from until before) {
                    val day = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
                    add(day, creditOf(listen.fields("track_metadata")), at)
                }
            }
            afterPage()
            if (page.size < pageSize || oldest <= from) break
            check(oldest < before) { "ListenBrainz history did not advance." }
            before = oldest
        }
    }
}

// The page cursor and aggregate live only in this profile's in-memory cache.
internal class AllTimeHistory(var expected: Long, val totals: ListenTotals) {
    var newest = 0L
    var oldest: Long? = null
}

internal class ListenCredit(
    val title: String, val artist: String, val album: String?,
    val recording: String?, val release: String?, val ids: List<String>, val credits: Map<String?, String?>,
    val releaseGroup: String? = null,
)

private fun creditOf(metadata: JsonObject): ListenCredit {
    val mapping = metadata.fields("mbid_mapping")
    val submitted = metadata.fields("additional_info")
    val recording = (mapping.word("recording_mbid") ?: submitted.word("recording_mbid")).identifier()
    val release = (submitted.word("release_mbid") ?: mapping.word("release_mbid")).identifier()
    val artist = metadata.word("artist_name") ?: "Unknown artist"
    val credits = mapping.list("artists").associate { it.word("artist_mbid").identifier() to it.word("artist_credit_name") }
    val ids = mapping.ids().ifEmpty { credits.keys.filterNotNull() }.ifEmpty { submitted.ids() }.distinct()
    return ListenCredit(metadata.word("track_name") ?: "Unknown recording", artist, metadata.word("release_name"),
        recording, release, ids, credits,
        (submitted.word("release_group_mbid") ?: mapping.word("release_group_mbid")).identifier())
}

// Aggregate all listens, including recordings with no local match. Never
// substitute the performer on the album cover for the recording credit.
internal class ListenTotals(private val index: LibraryIndex, private val range: StatsRange?) {
    private val artists = LinkedHashMap<String, ChartEntry>()
    private val albums = LinkedHashMap<String, ChartEntry>()
    private val recordings = LinkedHashMap<String, ChartEntry>()
    private val names = index.artists.associate { it.musicBrainzId.identifier() to it.name }
    private val bars = LongArray(range?.bars?.size ?: 0)
    var count = 0L
        private set

    private fun MutableMap<String, ChartEntry>.increment(kind: String, name: String, id: String?, artist: String = "", ids: List<String> = emptyList(), release: String? = null, group: String? = null) {
        val key = id ?: "name:${chartKey(name)}|${chartKey(artist)}|${ids.sorted()}"
        val before = this[key]
        this[key] = before?.copy(plays = before.plays + 1, releaseGroupId = before.releaseGroupId ?: group)
            ?: ChartEntry(name, artist, 1, musicLink(kind, id), id, ids, release, group)
    }

    fun add(day: LocalDate, listen: ListenCredit) = with(listen) {
        val bar = range?.bars?.indexOfLast { it.second <= day } ?: -1
        if (bar >= 0) bars[bar]++
        count++
        if (ids.isEmpty()) artists.increment("artist", artist, null)
        for (id in ids) {
            val name = if (ids.size == 1) names[id] ?: artist else credits[id] ?: names[id] ?: artist
            artists.increment("artist", name, id)
        }
        album?.let { albums.increment("release", it, release, artist, ids, group = releaseGroup) }
        recordings.increment("recording", title, recording, artist, ids, release)
    }

    fun merge(newer: ListenTotals) {
        check(range == null && newer.range == null)
        fun MutableMap<String, ChartEntry>.include(rows: Map<String, ChartEntry>) {
            for ((key, row) in rows) this[key] = row.copy(plays = row.plays + (this[key]?.plays ?: 0L), releaseGroupId = row.releaseGroupId ?: this[key]?.releaseGroupId)
        }
        artists.include(newer.artists)
        albums.include(newer.albums)
        recordings.include(newer.recordings)
        count += newer.count
    }

    fun view(limit: Int): StatsView {
        // Imported listens often lack IDs. Resolve them after seeing every
        // credit so a second namesake cannot change the result by page order.
        fun Map<String, ChartEntry>.top(): List<ChartEntry> = values
            .groupBy { chartKey(it.name) to chartKey(it.artist) }
            .values.flatMap { rows ->
                val tagged = rows.filter { it.mbid != null }
                val credits = rows.map { it.artistIds }.filter { it.isNotEmpty() }.map { it.toSet() }.distinct()
                if (rows.size == 1 || tagged.size > 1 || credits.size > 1) rows
                else {
                    val best = tagged.singleOrNull() ?: rows.firstOrNull { it.artistIds.isNotEmpty() } ?: rows.first()
                    listOf(best.copy(plays = rows.sumOf { it.plays }))
                }
            }.sortedByDescending { it.plays }
        return chartView(artists.top(), albums.top(), recordings.top(), count, null, null, index, limit)
            .copy(bars = range?.bars.orEmpty().mapIndexed { i, pair -> pair.first to bars[i] }, barWord = range?.barWord.orEmpty())
    }
}
