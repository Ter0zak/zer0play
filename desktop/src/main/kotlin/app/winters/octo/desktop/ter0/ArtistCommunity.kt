package app.winters.octo.desktop.ter0

import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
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

    private suspend fun get(url: String, pace: RequestPace) = withTimeoutOrNull(8_000) {
        try {
            pace.waitTurn()
            val request = Request.Builder().url(url)
                .header("User-Agent", "zer0play/1.4 (https://github.com/Ter0zak/zer0play)")
                .header("Accept", "application/json")
                .build()
            val (response, body) = runInterruptible(Dispatchers.IO) {
                http.newCall(request).execute().use { it to if (it.isSuccessful) it.body.string() else null }
            }
            pace.observe(response)
            body?.let(Json::parseToJsonElement)
        } catch (_: IOException) {
            null
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    suspend fun recordings(mbid: String): List<ChartEntry> {
        val rows = get("https://api.listenbrainz.org/1/popularity/top-recordings-for-artist/$mbid", listenPace) as? JsonArray
        return rows.orEmpty().filterIsInstance<JsonObject>().mapNotNull { row ->
            val title = row.word("recording_name") ?: return@mapNotNull null
            val recording = row.word("recording_mbid").artistMbid() ?: return@mapNotNull null
            ChartEntry(title, row.word("artist_name").orEmpty(), row.word("total_listen_count")?.toLongOrNull() ?: 0,
                "https://musicbrainz.org/recording/$recording", recording, row.ids().ifEmpty { listOf(mbid) }, row.word("release_mbid"))
        }.distinctBy { it.mbid }.take(10)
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
