package app.winters.octo.desktop.ter0

import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import app.winters.octo.design.scrollbar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuSeparator
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.OctoTooltip
import app.winters.octo.design.Space
import app.winters.octo.design.TooltipSide
import app.winters.octo.design.loadIcon
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.library.CoverOrder
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.library.SongColumn
import app.winters.octo.desktop.library.rememberFiltered
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.pages.HeaderIcon
import app.winters.octo.desktop.pages.ListHeader
import app.winters.octo.desktop.pages.WithLibrary
import app.winters.octo.desktop.pages.cardColumns
import app.winters.octo.desktop.pages.songsLine
import app.winters.octo.desktop.ui.DesignedCover
import app.winters.octo.desktop.ui.FailedLine
import app.winters.octo.desktop.ui.FilterBar
import app.winters.octo.desktop.ui.MediaCard
import app.winters.octo.desktop.ui.NoMatches
import app.winters.octo.desktop.ui.PageLoadingLine
import app.winters.octo.desktop.ui.PageSide
import app.winters.octo.desktop.ui.PageTitle
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.ui.ShelfCardWidth
import app.winters.octo.desktop.ui.SongTable
import app.winters.octo.desktop.ui.rememberListState
import app.winters.octo.desktop.ui.rememberShownFields
import app.winters.octo.desktop.ui.savePlaylistForm
import app.winters.octo.query.LibraryQuery
import app.winters.octo.ui.family.offlineCopiesAllowed
import coil3.compose.AsyncImage
import java.time.LocalDate
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first

@Composable
fun MixesShelf(app: AppState, index: LibraryIndex) {
    if (!Brand.HOME_MIXES || !Sonic.offered) return
    val day by produceState(LocalDate.now()) {
        while (true) {
            delay(60_000)
            value = LocalDate.now()
        }
    }
    val options = Ter0Settings.profileVersion to Ter0Settings.mixHistory
    val interaction = remember { MutableInteractionSource() }
    val hovering by interaction.collectIsHoveredAsState()
    val mixes by key(index, day, options) {
        produceState(emptyList<Mix>()) {
            app.mixStore.cards(app, index, day) { next ->
                // Keep the click target still until the pointer leaves.
                if (value.isNotEmpty()) snapshotFlow { hovering }.first { !it }
                value = next
            }
        }
    }
    if (mixes.isEmpty()) return
    val visit = app.navigator.current
    var expanded by remember(visit) { mutableStateOf(app.navigator.tabOf(visit) == "all-mixes") }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val fit = (maxWidth / ShelfCardWidth).toInt().coerceAtLeast(1)
        val width = maxWidth / fit
        Column(Modifier.fillMaxWidth().hoverable(interaction)) {
            val action = when {
                mixes.size <= fit -> null
                expanded -> "Show fewer"
                else -> "See all"
            }
            SectionTitle("Your mixes", action = action) {
                expanded = !expanded
                app.navigator.keepTab(visit, if (expanded) "all-mixes" else "")
            }
            val shown = if (expanded) mixes else mixes.take(fit)
            shown.chunked(fit).forEach { row ->
                Row {
                    row.forEach { mix ->
                        key(mix.id) {
                            Box(Modifier.width(width)) {
                                fun open(play: Boolean) {
                                    mix.visited = true
                                    mix.playOnOpen = play
                                    app.navigator.go(Page.MixDetail(mix))
                                }
                                MediaCard(mix.title, mix.sub, null, onOpen = { open(false) }, onPlayCover = { open(true) },
                                    picture = { modifier, shape -> MixCover(app, mix, modifier, shape) })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MixCover(app: AppState, mix: Mix, modifier: Modifier, shape: Shape) {
    if (mix.kind != MixKind.Artist) {
        val order = CoverOrder(mix.id, mix.title, null, null, mix.seeds.mapNotNull { it.coverArt }.distinct().take(4))
        DesignedCover(app, order, modifier, shape)
        return
    }
    val photos = Ter0Settings.mixPhotos
    val url by produceState<String?>(null, mix, photos) {
        value = null
        if (photos) value = mixPhoto(app.http, mix)
    }
    Box(modifier.clip(shape)) {
        Cover(mix.coverArt, Modifier.fillMaxSize(), shape = shape, placeholder = OctoIcons.Artist)
        url?.let { AsyncImage(it, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) }
    }
}

internal val MixesIcon: ImageVector get() = OctoIcons.AudioMuse

@Composable
fun MixesPage(app: AppState, visit: Visit) {
    val list = rememberListState(app.navigator, visit)
    val day by produceState(LocalDate.now()) {
        while (true) {
            delay(60_000)
            value = LocalDate.now()
        }
    }
    var refresh by remember { mutableStateOf(0) }
    val options = Ter0Settings.profileVersion to Ter0Settings.mixHistory
    WithLibrary(app) { index ->
        val mixes by key(index, day, options, refresh) {
            produceState<List<Mix>?>(null) {
                app.mixStore.cards(app, index, day) { next ->
                    value = next
                }
                if (value == null) value = emptyList()
            }
        }
        val items = mixes
        if (items == null) {
            PageLoadingLine("Loading mixes…")
            return@WithLibrary
        }
        if (items.isEmpty()) {
            Column(Modifier.fillMaxSize().padding(horizontal = PageSide)) {
                PageTitle("Mixes", trailing = {
                    HeaderIcon(RefreshIcon, "Refresh mixes", { refresh++ })
                })
                FailedLine("No mixes available yet.", { refresh++ })
            }
            return@WithLibrary
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val fit = cardColumns(maxWidth)
            val rows = items.chunked(fit)
            LazyColumn(
                state = list,
                modifier = Modifier.fillMaxSize().scrollbar(list),
                contentPadding = PaddingValues(horizontal = PageSide, vertical = Space.L),
            ) {
                item(key = "title") {
                    PageTitle(
                        "Mixes",
                        detail = "${items.size} mixes",
                        trailing = { HeaderIcon(RefreshIcon, "Refresh mixes", { refresh++ }) },
                    )
                }
                items(rows, key = { row -> row.joinToString(",") { it.id } }) { row ->
                    Row(Modifier.fillMaxWidth()) {
                        row.forEach { mix ->
                            key(mix.id) {
                                Box(Modifier.weight(1f)) {
                                    fun open(play: Boolean) {
                                        mix.visited = true
                                        mix.playOnOpen = play
                                        app.navigator.go(Page.MixDetail(mix))
                                    }
                                    MediaCard(
                                        mix.title,
                                        mix.sub,
                                        null,
                                        onOpen = { open(false) },
                                        onPlayCover = { open(true) },
                                        picture = { modifier, shape -> MixCover(app, mix, modifier, shape) },
                                    )
                                }
                            }
                        }
                        repeat(fit - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MixPage(app: AppState, visit: Visit, mix: Mix) {
    val list = rememberListState(app.navigator, visit)
    val query = app.navigator.filterOf(visit)
    val filter: (LibraryQuery) -> Unit = { app.navigator.keepFilter(visit, it) }
    val fields = rememberShownFields(app)
    WithLibrary(app) { index ->
        var request by remember(mix) { mutableStateOf(0) }
        var loading by remember(mix) { mutableStateOf(true) }
        var failed by remember(mix) { mutableStateOf(false) }
        val retry: () -> Unit = { request++ }
        LaunchedEffect(visit, index, request, Ter0Settings.skipTagged) {
            val play = mix.playOnOpen
            mix.playOnOpen = false
            loading = true
            failed = false
            val safe = mix.tracks.map { it.song }.mixSongs(index).filter { index.hasSong(it.id) }
            if (safe.size != mix.tracks.size) mix.tracks = mix.tracks.filter { row -> safe.any { it.id == row.song.id } }
            if (mix.tracks.isEmpty() || request > 0) {
                val revision = mix.revision + if (request > 0) 1 else 0
                val result = app.generate(mix, index, revision)
                if (result.isEmpty()) {
                    failed = true
                    if (mix.tracks.isNotEmpty()) app.notice = "No new matches. Kept your previous mix."
                } else {
                    mix.tracks = result
                    mix.revision = revision
                }
            }
            loading = false
            if (play && !failed && app.navigator.current == visit) {
                app.play(mix.tracks.map { it.song }.mixSongs(index), source = mix.title)
            }
        }
        val tracks = remember(mix.tracks, index, Ter0Settings.skipTagged) {
            val songs = mix.tracks.map { it.song }.mixSongs(index)
            songs.filter { index.hasSong(it.id) }.associateBy { it.id }
        }
        if (tracks.isEmpty()) {
            if (failed || !loading) Box(Modifier.padding(horizontal = PageSide)) {
                FailedLine("No eligible AudioMuse matches for ${mix.title}.", retry)
            } else PageLoadingLine("Making ${mix.title}…")
            return@WithLibrary
        }
        val all = remember(tracks) { tracks.values.toList() }
        val filtered = rememberFiltered(all, query, fields) ?: return@WithLibrary PageLoadingLine()
        val songs = filtered.songs
        SongTable(app, songs,
            listOf(SongColumn.Number, SongColumn.Title, SongColumn.Artist, SongColumn.Album, SongColumn.Plays, SongColumn.Rating, SongColumn.Favourite, SongColumn.Length),
            list, id = "mix",
            menuFooter = { song, close ->
                mix.tracks.firstOrNull { it.song.id == song.id }?.why?.let { why ->
                    MenuSeparator()
                    OctoTooltip(why, side = TooltipSide.Right) {
                        MenuRow("Why this song?", close, OctoIcons.Info, more = true)
                    }
                }
            },
            empty = { NoMatches { filter(query.cleared()) } },
        ) {
            item(key = "mix-head") {
                ListHeader(mix.title, null,
                    songsLine(songs.size, songs.sumOf { it.duration }) + if (loading) " · Refreshing…" else " · ${mix.day}",
                    onPlay = { app.play(songs, source = mix.title) },
                    onShuffle = { app.play(songs, shuffle = true, source = mix.title) },
                    playable = songs.isNotEmpty(),
                    picture = { MixCover(app, mix, it, Corner.ArtLShape) },
                    tint = rememberCoverTint(mix.coverArt ?: mix.seeds.firstOrNull()?.coverArt),
                    subtitle = { CutTxt("Based on " + mix.seeds.joinToString(" · ") { it.title }, DesktopType.meta, OctoColors.TextSecondary) },
                    extras = {
                        val offlineAllowed = app.connection?.family != true || offlineCopiesAllowed(app.family.me)
                        val downloadable = remember(all) { all.filter { !it.isExternal } }
                        if (offlineAllowed && downloadable.isNotEmpty()) {
                            val kept = downloadable.all { app.offline.isKeptByHand(it.id) }
                            HeaderIcon(
                                if (kept) OctoIcons.Downloaded else OctoIcons.Download,
                                if (kept) "Remove downloads" else "Download mix",
                                { app.offline.keep(downloadable, !kept) },
                                active = kept,
                            )
                        }
                        HeaderIcon(RefreshIcon, "Refresh mix", retry, enabled = !loading)
                        HeaderIcon(OctoIcons.AddToPlaylist, "Save as playlist", {
                            savePlaylistForm(app, "${mix.title} · ${mix.day}") { name ->
                                app.createPlaylist(name, all) { if (it != null) app.notice = "Saved as $name" }
                            }
                        })
                    },
                    control = { FilterBar(app, query, filter, all, oneLine = true) },
                )
            }
        }
    }
}
