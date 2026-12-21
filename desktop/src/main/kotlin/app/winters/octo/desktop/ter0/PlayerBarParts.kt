package app.winters.octo.desktop.ter0

import androidx.compose.foundation.clickable
import androidx.compose.foundation.text.BasicText
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import app.winters.octo.catalog.SongIdentity
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.subsonic.ArtistRef
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import app.winters.octo.design.Corner
import app.winters.octo.design.hoverLift
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.LocalTabStops
import app.winters.octo.design.OctoColors
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.design.tabStop
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Song

internal fun songArtistLinks(song: Song, library: LibraryIndex?): List<ArtistRef> {
    val raw = song.displayArtist ?: song.artist.orEmpty()
    val structured = song.artists.filter { it.name.isNotBlank() }
    fun resolve(name: String): ArtistRef? = library?.artists
        ?.singleOrNull { SongIdentity.sameArtistName(it.name, name) }
        ?.let { ArtistRef(it.id, it.name) }
    val links = if (structured.isNotEmpty()) {
        structured.mapNotNull { credit -> credit.takeIf { it.id.isNotBlank() } ?: resolve(credit.name) }
    } else {
        val named = SongIdentity.parseArtists(raw)
        val full = resolve(raw)
        if (full != null) listOf(full)
        else (named.names + named.featured).mapNotNull(::resolve)
    }
    return links.distinctBy { it.id }.ifEmpty {
        listOfNotNull(song.artistId?.takeIf { it.isNotBlank() }?.let { ArtistRef(it, raw) })
    }
}

@Composable
internal fun SongArtistLine(
    song: Song, library: LibraryIndex?, style: TextStyle, color: Color,
    modifier: Modifier = Modifier, maxLines: Int = 1, open: (ArtistRef) -> Unit,
) {
    val display = song.displayArtist ?: song.artist.orEmpty()
    val links = remember(song, library) { songArtistLinks(song, library) }
    val label = buildAnnotatedString {
        if (links.isEmpty()) append(display)
        else links.forEachIndexed { index, credit ->
            if (index > 0) append(", ")
            withLink(LinkAnnotation.Clickable(credit.id,
                TextLinkStyles(hoveredStyle = SpanStyle(textDecoration = TextDecoration.Underline))) { open(credit) }) {
                append(if (links.size == 1) display.ifBlank { credit.name } else credit.name)
            }
        }
    }
    BasicText(label, modifier, style = style.copy(color = color), maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

// The player bar's second line: the artist and the album, each a link of its
// own ("QWER · 4th Mini Album 'CEREMONY'"). Octo showed the artist only, with
// the album reached through the title. Both shorten to fit, the album first.
@Composable
fun ArtistAlbumLine(app: AppState, song: Song, stacked: Boolean = false, menuModifier: Modifier = Modifier) {
    @Composable
    fun credits(modifier: Modifier) {
        SongArtistLine(song, app.library?.index, DesktopType.table, OctoColors.TextSecondary, modifier) { credit ->
            app.navigator.go(Page.Artist(credit.id, credit.name))
        }
    }
    val album = song.album?.takeIf(String::isNotBlank)
    // In the strip, the album has a line of its own, under the artist.
    if (stacked) {
        credits(menuModifier)
        if (album != null) Link(album, song.albumId, menuModifier, "open the album") { app.navigator.go(Page.Album(it)) }
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
        credits(menuModifier.weight(1f, fill = false))
        if (album != null) {
            Txt("·", DesktopType.table, OctoColors.TextMuted)
            Link(album, song.albumId, menuModifier.weight(1f, fill = false), "open the album") { app.navigator.go(Page.Album(it)) }
        }
    }
}

@Composable
private fun Link(text: String, id: String?, modifier: Modifier, what: String, open: (String) -> Unit) {
    if (id.isNullOrBlank()) {
        CutTxt(text, DesktopType.table, OctoColors.TextSecondary, modifier)
    } else {
        CutTxt(
            text,
            DesktopType.table,
            OctoColors.TextSecondary,
            modifier
                .hoverLift(Corner.ControlShape)
                .tabStop(LocalTabStops.current)
                .clickable(role = Role.Button) { open(id) }
                .semantics { contentDescription = "$text, $what" },
        )
    }
}
