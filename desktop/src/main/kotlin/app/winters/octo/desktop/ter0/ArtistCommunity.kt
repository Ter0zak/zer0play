package app.winters.octo.desktop.ter0

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.OkHttpClient
import okhttp3.Request

private val artistMbidPattern = Regex("[0-9a-f]{8}(?:-[0-9a-f]{4}){3}-[0-9a-f]{12}")

internal fun String?.artistMbid(): String? = identifier()?.takeIf(artistMbidPattern::matches)

internal data class ArtistMetadata(val description: String?, val details: List<String>)

internal object ArtistCommunity {
    private val http = OkHttpClient.Builder()
        .callTimeout(6, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()
    private val musicBrainzPace = RequestPace(1100)

    private suspend fun get(url: String, pace: RequestPace, json: JsonObject? = null) = withTimeoutOrNull(24_000) {
        val request = Request.Builder().url(url)
            .header("User-Agent", "zer0play/1.4 (https://github.com/Ter0zak/zer0play)")
            .header("Accept", "application/json")
            .apply { if (json != null) post(json.toString().toRequestBody("application/json".toMediaType())) }
            .build()
        repeat(3) { attempt ->
            if (attempt > 0) delay(attempt * 1000L)
            pace.waitTurn()
            val result = try {
                runInterruptible(Dispatchers.IO) {
                    http.newCall(request).execute().use { it to if (it.isSuccessful) it.body.string() else null }
                }
            } catch (_: IOException) {
                return@repeat
            }
            val (response, body) = result
            pace.observe(response)
            if (body != null) {
                return@withTimeoutOrNull try {
                    Json.parseToJsonElement(body)
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            if (response.code != 408 && response.code != 429 && response.code !in 500..599) return@withTimeoutOrNull null
        }
        null
    }

    suspend fun recordings(mbid: String, name: String): List<ChartEntry>? {
        // The artist-wide popularity endpoint requires authorization. Get
        // recording IDs from MusicBrainz, then request their public counts.
        val recordings = linkedMapOf<String, String>()
        for (offset in 0 until 300 step 100) {
            val page = get("https://musicbrainz.org/ws/2/recording?artist=$mbid&limit=100&offset=$offset&fmt=json",
                musicBrainzPace) as? JsonObject ?: return null
            val rows = page["recordings"] as? JsonArray ?: return null
            for (row in rows.filterIsInstance<JsonObject>()) {
                val id = row.word("id").artistMbid() ?: continue
                val title = row.word("title") ?: continue
                recordings[id] = title
            }
            if (rows.size < 100 || offset + rows.size >= (page.word("recording-count")?.toIntOrNull() ?: Int.MAX_VALUE)) break
        }
        if (recordings.isEmpty()) return emptyList()
        val body = JsonObject(mapOf("recording_mbids" to JsonArray(recordings.keys.map(::JsonPrimitive))))
        val counts = get("https://api.listenbrainz.org/1/popularity/recording", listenPace, body) as? JsonArray ?: return null
        return counts.filterIsInstance<JsonObject>().mapNotNull { row ->
            val recording = row.word("recording_mbid").artistMbid() ?: return@mapNotNull null
            val title = recordings[recording] ?: return@mapNotNull null
            val plays = row.word("total_listen_count")?.toLongOrNull()?.takeIf { it > 0 } ?: return@mapNotNull null
            ChartEntry(title, name, plays, "https://musicbrainz.org/recording/$recording", recording, listOf(mbid))
        }.sortedByDescending { it.plays }.take(10)
    }

    suspend fun metadata(mbid: String): ArtistMetadata? {
        val artist = get("https://musicbrainz.org/ws/2/artist/$mbid?inc=genres&fmt=json", musicBrainzPace) as? JsonObject ?: return null
        val area = (artist["area"] as? JsonObject)?.word("name") ?: artist.word("country")
        val began = (artist["life-span"] as? JsonObject)?.word("begin")?.take(4)?.toIntOrNull()
        val genres = (artist["genres"] as? JsonArray).orEmpty().filterIsInstance<JsonObject>()
            .sortedByDescending { it.word("count")?.toIntOrNull() ?: 0 }
            .mapNotNull { it.word("name") }.take(3)
        val type = artist.word("type")
        val details = listOfNotNull(type, area, began?.let { if (type == "Person") "Born $it" else "Since $it" }) + genres
        return ArtistMetadata(artist.word("disambiguation"), details).takeIf { it.description != null || it.details.isNotEmpty() }
    }
}
