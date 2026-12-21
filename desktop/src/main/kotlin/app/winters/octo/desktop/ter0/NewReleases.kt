package app.winters.octo.desktop.ter0

import app.winters.octo.subsonic.albumDates
import app.winters.octo.desktop.library.LibraryState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.pages.SwitchRow
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.AlbumCard
import app.winters.octo.desktop.AppState
import app.winters.octo.design.OctoIcons
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.subsonic.Album
import java.time.Month
import java.time.format.TextStyle
import java.util.Locale

// Home's New releases: the newest albums of the artists you hearted (or of
// the whole library, while none is), by their full release date. Navidrome
// reads the whole date from the files' DATE tag (and ORIGINALDATE) and
// sends it; Octo showed only the year.

// When an album came out: this edition's date, else the first edition's,
// else its year; month and day 0 where the tags don't say.
fun releasedOn(album: Album): Triple<Int, Int, Int> {
    val date = album.releaseDate?.takeIf { (it.year ?: 0) > 0 } ?: album.originalReleaseDate?.takeIf { (it.year ?: 0) > 0 }
    val fromApi = if (date != null) Triple(date.year ?: 0, date.month ?: 0, date.day ?: 0) else Triple(album.year ?: 0, 0, 0)
    // Only the year: Navidrome's own record may know more (an album with just a DATE tag).
    if (fromApi.second in 1..12) return fromApi
    return AlbumDates.of(album.id)?.takeIf { native ->
        fromApi.first <= 0 || (native.first == fromApi.first && native.second in 1..12)
    } ?: fromApi
}

// Navidrome's own dates for the albums (NavidromeNative.albumDates), read
// once signed in and again when the library is read.
object AlbumDates {
    var dates by mutableStateOf<Map<String, String>>(emptyMap())
        private set

    fun of(id: String): Triple<Int, Int, Int>? = dates[id]?.let(::parseDate)

    @Composable
    fun Follow(app: AppState) {
        if (!Brand.NEW_RELEASES) return
        val client = app.connection?.client
        val ready = app.library?.state?.collectAsState()?.value is LibraryState.Ready
        LaunchedEffect(client) { dates = emptyMap() }
        LaunchedEffect(client, ready) {
            client?.albumDates()?.let { dates = it }
        }
    }
}

// "2026-12-08", "2021-04", "2021" (or with dots) as year, month, day (0 where unsaid).
fun parseDate(text: String): Triple<Int, Int, Int>? {
    val parts = text.trim().split('-', '.', '/').map { it.trim().toIntOrNull() ?: return null }
    if (parts.isEmpty() || parts[0] <= 0) return null
    return Triple(parts[0], parts.getOrElse(1) { 0 }, parts.getOrElse(2) { 0 })
}

// The date in words, as much as is known: "May 27, 2024", "Apr 2021", "2021".
fun releaseText(album: Album, locale: Locale = Locale.US): String? {
    val (year, month, day) = releasedOn(album)
    if (year <= 0) return null
    if (month !in 1..12) return "$year"
    val name = Month.of(month).getDisplayName(TextStyle.SHORT, locale)
    return if (day in 1..31) "$name $day, $year" else "$name $year"
}

// The shelf's title and its albums, newest first; null when nothing has a date.
fun newReleases(index: LibraryIndex, count: Int = 20): Pair<String, List<Album>>? {
    val hearted = index.artists.filter { !it.starred.isNullOrBlank() }.mapTo(HashSet()) { it.id }
    fun byHearted(album: Album) = album.artistId in hearted || album.artists.any { it.id in hearted }
    val dated = index.albums.filter { releasedOn(it).first > 0 }
    val theirs = dated.filter(::byHearted)
    val (title, albums) = if (theirs.isNotEmpty()) "New from artists you love" to theirs else "New releases" to dated
    if (albums.isEmpty()) return null
    val newest = albums.sortedWith(compareByDescending<Album> { releasedOn(it).first }.thenByDescending { releasedOn(it).second }.thenByDescending { releasedOn(it).third })
    return title to newest.take(count)
}

// A play count, small, for Home's Most played: "103 plays".
fun playsText(plays: Long): String? = when {
    plays <= 0 -> null
    plays == 1L -> "1 play"
    else -> "$plays plays"
}

const val NEW_RELEASES_SETTING = "New releases on Home"

// Settings > Home: the shelf on or off.
@Composable
fun NewReleasesCard() {
    SettingsCard("New releases", OctoIcons.Album) {
        SwitchRow(NEW_RELEASES_SETTING, "The newest albums of the artists you hearted (or of all your music), by release date, at the top of Home.", Ter0Settings.newReleases) { Ter0Settings.newReleases(it) }
    }
}

// The shelf: one row of cards at first, every album after Show more.
@Composable
fun NewReleasesShelf(app: AppState, title: String, albums: List<Album>) {
    var all by remember { mutableStateOf(false) }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fit = (maxWidth / ShelfCardWidth).toInt().coerceAtLeast(1)
        val width = maxWidth / fit
        val shown = if (all) albums else albums.take(fit)
        Column(Modifier.fillMaxWidth()) {
            SectionTitle(title, action = when {
                albums.size <= fit -> null
                all -> "Show fewer"
                else -> "Show more"
            }) { all = !all }
            shown.chunked(fit).forEach { row ->
                Row {
                    row.forEach { album -> key(album.id) { Box(Modifier.width(width)) { AlbumCard(app, album, detail = releaseText(album)) } } }
                }
            }
        }
    }
}

