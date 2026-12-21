package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.ui.MediaCard
import app.winters.octo.desktop.pages.ArtistCard
import app.winters.octo.desktop.pages.ArtistPicture
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.subsonic.SubsonicException
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Column
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.compose.runtime.produceState
import app.winters.octo.subsonic.Artist
import app.winters.octo.design.OctoColors
import app.winters.octo.design.DesktopType
import app.winters.octo.design.Txt
import androidx.compose.runtime.getValue
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.winters.octo.design.GlazeSegments
import app.winters.octo.design.Space
import app.winters.octo.design.TextAction
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.pages.GroupTitle
import app.winters.octo.subsonic.Song
import java.net.URLEncoder
import kotlinx.serialization.Serializable

// How an artist's Popular songs are picked: Last.fm's ranking (what
// Navidrome's top songs give), the listener's own plays, or both together.
@Serializable
enum class PopularMix(val label: String) { Mixed("Mixed"), Personal("Yours"), Community("Last.fm"), ListenBrainz("ListenBrainz") }

// Up to `count` songs: Community keeps Last.fm's order; Personal ranks the
// artist's songs by plays here; Mixed gives each song half its place in
// Last.fm's ranking and half its plays against the most played, so a song
// both love comes first.
fun popularSongs(mix: PopularMix, community: List<Song>, own: List<Song>, count: Int = 10): List<Song> {
    val played = own.filter { (it.playCount ?: 0L) > 0L }.sortedByDescending { it.playCount ?: 0L }
    return when (mix) {
        PopularMix.Community, PopularMix.ListenBrainz -> community.take(count)
        PopularMix.Personal -> played.take(count)
        PopularMix.Mixed -> {
            if (community.isEmpty()) return played.take(count)
            val most = (own.maxOfOrNull { it.playCount ?: 0L } ?: 0L).coerceAtLeast(1L).toDouble()
            val byId = LinkedHashMap<String, Song>()
            own.forEach { byId[it.id] = it }
            community.forEach { byId.putIfAbsent(it.id, it) }
            val rank = community.withIndex().associate { (at, song) -> song.id to (community.size - at).toDouble() / community.size }
            byId.values
                .map { song -> song to (rank[song.id] ?: 0.0) * 0.5 + ((song.playCount ?: 0L) / most) * 0.5 }
                .filter { it.second > 0.0 }
                .sortedByDescending { it.second }
                .take(count)
                .map { it.first }
        }
    }
}

// Popular's title, with the way it picks beside it.
@Composable
fun PopularTitle(action: String?, mix: PopularMix, listenBrainz: Boolean, onAction: () -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.L)) {
        Box(Modifier.weight(1f)) { GroupTitle("Popular", action = action, onAction = onAction) }
        val choices = if (listenBrainz) PopularMix.entries else PopularMix.entries - PopularMix.ListenBrainz
        GlazeSegments(choices, mix, { it.label }, { Ter0Settings.popularMix(it) })
    }
}

// Where to read more of an artist, each opened in the browser.
fun artistLinks(name: String, lastFm: String?, musicBrainz: String?): List<Pair<String, String>> {
    val q = URLEncoder.encode(name, Charsets.UTF_8)
    return buildList {
        add("Last.fm" to (lastFm?.takeIf(String::isNotBlank) ?: "https://www.last.fm/music/$q"))
        musicBrainz?.takeIf(String::isNotBlank)?.let { add("MusicBrainz" to "https://musicbrainz.org/artist/$it") }
        add("Spotify" to "https://open.spotify.com/search/${q.replace("+", "%20")}/artists")
    }
}

@Composable
fun ArtistLinks(app: AppState, links: List<Pair<String, String>>) {
    Row(horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        links.forEach { (label, url) -> TextAction(label, { app.openUrl(url) }) }
    }
}

internal fun fanRecommendations(artist: Artist, similar: List<Artist>, local: List<Artist>): List<Pair<Artist, Boolean>> {
    val byId = local.associateBy { it.id }
    val byMbid = local.filter { it.musicBrainzId.artistMbid() != null }.groupBy { it.musicBrainzId.artistMbid() }
    val byName = local.groupBy { chartKey(it.name) }
    return similar.mapNotNull { suggestion ->
        val mbid = suggestion.musicBrainzId.artistMbid()
        val match = byId[suggestion.id] ?: mbid?.let { byMbid[it]?.singleOrNull() }
            ?: byName[chartKey(suggestion.name)]?.singleOrNull()?.takeIf {
                val localMbid = it.musicBrainzId.artistMbid()
                mbid == null || localMbid == null || mbid == localMbid
            }
        val resolved = match ?: suggestion
        val resolvedMbid = resolved.musicBrainzId.artistMbid()
        val ownMbid = artist.musicBrainzId.artistMbid()
        val self = resolved.id == artist.id || (ownMbid != null && ownMbid == resolvedMbid) ||
            (chartKey(resolved.name) == chartKey(artist.name) && (resolvedMbid == null || ownMbid == null))
        if (self) null else resolved to (match != null)
    }.distinctBy { (artist, inside) ->
        if (inside) "local:" + artist.id else artist.musicBrainzId.artistMbid() ?: chartKey(artist.name)
    }
}

private data class FanPortrait(val cover: String?, val url: String? = null)

private val fanPortraitReads = Semaphore(3)

// A matching library artist opens their local page. Outside artists open on Last.fm.
@Composable
fun FanCard(app: AppState, artist: Artist, inLibrary: Boolean) {
    if (inLibrary) {
        val connection = app.connection
        val key = connection?.client?.primaryUrl?.toString().orEmpty() to artist.id
        val revision = app.artistPictureChanges[key] ?: 0
        val portrait by produceState<FanPortrait?>(null, connection, artist.id, revision) {
            val client = connection?.client ?: return@produceState
            value = withContext(Dispatchers.IO) {
                fanPortraitReads.withPermit {
                    withTimeoutOrNull(8_000) {
                        try {
                            val cover = client.artist(artist.id).coverArt?.takeIf(String::isNotBlank)
                            val url = if (cover == null) client.artistInfo(artist.id, similar = 0).largeImageUrl
                                ?.takeIf(String::isNotBlank) else null
                            FanPortrait(cover, url)
                        } catch (_: SubsonicException) {
                            null
                        }
                    }
                }
            }
        }
        val found = portrait
        ArtistCard(app, artist, picture = found?.let { result ->
            { modifier, shape ->
                ArtistPicture(artist.name, result.cover ?: artist.coverArt.takeIf { result.url == null },
                    result.url, modifier, shape, ShelfCardWidth)
            }
        })
        return
    }
    val q = URLEncoder.encode(artist.name, Charsets.UTF_8)
    Box(Modifier.alpha(0.45f)) {
        MediaCard(artist.name, "Not in your library", artist.coverArt, onOpen = { app.openUrl("https://www.last.fm/music/$q") }, round = true)
    }
}
