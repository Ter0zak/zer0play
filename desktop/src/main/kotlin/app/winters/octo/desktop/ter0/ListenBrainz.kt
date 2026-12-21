package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.winters.octo.catalog.searchKey
import app.winters.octo.design.GlassField
import app.winters.octo.design.OctoIcons
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.pages.SettingRow
import app.winters.octo.desktop.pages.SettingsCard
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request

const val LISTEN_BRAINZ_CARD = "ListenBrainz (read only)"

@Composable
fun ListenBrainzCard() {
    SettingsCard(LISTEN_BRAINZ_CARD, OctoIcons.Wave) {
        SettingRow("ListenBrainz username", "Read public charts and listening history. Leave blank to disable. Navidrome handles scrobbling.") {
            Box(Modifier.width(260.dp)) {
                GlassField(Ter0Settings.listenBrainzUser, Ter0Settings::listenBrainz, Modifier.fillMaxWidth(), placeholder = "username")
            }
        }
    }
}

private val listenPace = RequestPace(1050)
private const val PAGE_SIZE = 1000

private fun JsonObject.word(key: String) = (this[key] as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { it.isNotEmpty() }
private fun JsonObject.list(key: String) = (this[key] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
private fun JsonObject.ids() = (this["artist_mbids"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull.identifier() }
private fun JsonObject.fields(name: String) = this[name] as? JsonObject ?: JsonObject(emptyMap())

private fun musicLink(kind: String, id: String?) = id?.let { "https://musicbrainz.org/$kind/$it" }
private fun chartRow(row: JsonObject, kind: String): ChartEntry? {
    val name = row.word(if (kind == "recording") "track_name" else "${kind}_name") ?: return null
    val id = row.word("${kind}_mbid").identifier()
    return ChartEntry(name, if (kind == "artist") "" else row.word("artist_name").orEmpty(),
        row.word("listen_count")?.toLongOrNull() ?: 0, musicLink(kind, id), id, row.ids(), row.word("release_mbid"))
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
                val artists = top("artists")
                val albums = top("releases")
                val songs = top("recordings")
                val charts = chartView(artists.list("artists").mapNotNull { chartRow(it, "artist") },
                    albums.list("releases").mapNotNull { chartRow(it, "release") },
                    songs.list("recordings").mapNotNull { chartRow(it, "recording") }, plays,
                    songs.word("total_recording_count")?.toLongOrNull(), artists.word("total_artist_count")?.toLongOrNull(), index, limit)
                if (plays == 0L || (charts.topArtists.isNotEmpty() && charts.topAlbums.isNotEmpty() && charts.topSongs.isNotEmpty())) {
                    return@withContext charts
                }
                // New imports can have a count but no computed charts. Aggregate
                // one page at a time without retaining the entire listening history.
                if (limit == 50) history.allTimeBrainz?.takeIf { it.plays == plays }?.let { return@withContext it }
                val totals = ListenTotals(index, null)
                onProgress(0, plays)
                try {
                    pages(0, Instant.now().epochSecond + 1, zone, totals::add) {
                        onProgress(totals.count, plays)
                    }
                } catch (_: IOException) {
                    return@withContext charts.copy(chartsPending = true)
                }
                if (totals.count == 0L) return@withContext charts.copy(chartsPending = true)
                if (totals.count < plays) return@withContext totals.view(limit).copy(
                    plays = plays, heardMs = plays * index.chartLibrary.averageDurationMs, chartsPending = true,
                )
                totals.view(limit).also { if (limit == 50) history.allTimeBrainz = it }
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

    private suspend fun listens(start: LocalDate, end: LocalDate, zone: ZoneId): Map<LocalDate, List<ListenCredit>> {
        val from = start.atStartOfDay(zone).toEpochSecond()
        val days = mutableMapOf<LocalDate, MutableList<ListenCredit>>()
        pages(from, end.atStartOfDay(zone).toEpochSecond(), zone, { day, credit ->
            days.getOrPut(day) { mutableListOf() }.add(credit)
        })
        return days
    }

    private suspend fun pages(
        from: Long, until: Long, zone: ZoneId,
        add: (LocalDate, ListenCredit) -> Unit, afterPage: () -> Unit = {},
    ) {
        var before = until
        while (before > from) {
            val payload = get("listens", params = mapOf("max_ts" to "$before", "count" to "$PAGE_SIZE"))
            if (payload["listens"] !is JsonArray) throw IOException("Missing ListenBrainz history.")
            val page = payload.list("listens")
            var oldest = before
            for (listen in page) {
                val at = listen.word("listened_at")?.toLongOrNull() ?: continue
                oldest = minOf(at, oldest)
                if (at in from until before) {
                    val day = Instant.ofEpochSecond(at).atZone(zone).toLocalDate()
                    add(day, creditOf(listen.fields("track_metadata")))
                }
            }
            afterPage()
            if (page.size < PAGE_SIZE || oldest <= from) break
            check(oldest < before) { "ListenBrainz history did not advance." }
            before = oldest
        }
    }
}

internal class ListenCredit(
    val title: String, val artist: String, val album: String?,
    val recording: String?, val release: String?, val ids: List<String>, val credits: Map<String?, String?>,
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
        recording, release, ids, credits)
}

// Aggregate all listens, including recordings with no local match. Never
// substitute the performer on the album cover for the recording credit.
private class ListenTotals(private val index: LibraryIndex, private val range: StatsRange?) {
    private val artists = LinkedHashMap<String, ChartEntry>()
    private val albums = LinkedHashMap<String, ChartEntry>()
    private val recordings = LinkedHashMap<String, ChartEntry>()
    private val names = index.artists.associate { it.musicBrainzId.identifier() to it.name }
    private val bars = LongArray(range?.bars?.size ?: 0)
    var count = 0L
        private set

    private fun MutableMap<String, ChartEntry>.increment(kind: String, name: String, id: String?, artist: String = "", ids: List<String> = emptyList(), release: String? = null) {
        val key = id ?: "name:${searchKey(name)}|${searchKey(artist)}|${ids.sorted()}"
        val before = this[key]
        this[key] = before?.copy(plays = before.plays + 1) ?: ChartEntry(name, artist, 1, musicLink(kind, id), id, ids, release)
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
        album?.let { albums.increment("release", it, release, artist, ids) }
        recordings.increment("recording", title, recording, artist, ids, release)
    }

    fun view(limit: Int): StatsView {
        // Imported listens often lack IDs. Resolve them after seeing every
        // credit so a second namesake cannot change the result by page order.
        fun Map<String, ChartEntry>.top(): List<ChartEntry> = values
            .groupBy { searchKey(it.name) to searchKey(it.artist) }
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
