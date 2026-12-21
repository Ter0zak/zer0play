package app.winters.octo.desktop.ter0

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.IntrinsicSize
import app.winters.octo.design.IconSize
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.IconAction
import java.util.Locale
import java.time.format.TextStyle
import java.time.Instant
import app.winters.octo.desktop.ui.PageLoadingLine
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.foundation.border
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntRect
import app.winters.octo.design.Glyph
import app.winters.octo.desktop.ui.windowRect
import java.time.Month
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.winters.octo.design.Corner
import app.winters.octo.design.CutTxt
import app.winters.octo.design.DesktopType
import app.winters.octo.design.GlazeSegments
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.Space
import app.winters.octo.design.Txt
import app.winters.octo.design.scrollbar
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.library.Cover
import app.winters.octo.desktop.listening.LoggedPlay
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.pages.NothingHere
import app.winters.octo.desktop.pages.PlayAndShuffle
import app.winters.octo.desktop.pages.WithLibrary
import app.winters.octo.desktop.ui.AlbumMenu
import app.winters.octo.desktop.ui.ArtistMenu
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.PageHeader
import app.winters.octo.desktop.ui.PageSide
import app.winters.octo.desktop.ui.SectionTitle
import app.winters.octo.desktop.ui.SongMenu
import app.winters.octo.desktop.ui.onRightClick
import app.winters.octo.desktop.ui.rememberListState
import app.winters.octo.subsonic.Song
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import app.winters.octo.subsonic.ArtistRef
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable

// The Stats page: what was played most, all time (Navidrome's play counts,
// every device, Symfonium too) or in a recent stretch (the plays logged on
// this computer, which start when ter0music first played).

@Serializable
enum class StatsPeriod(val label: String) {
    AllTime("All time"),
    Year("Year"),
    Month("Month"),
    Week("Last 7 days"),
    // Kept so a saved choice still reads; shown as Year.
    Review("Year"),
}

// The periods offered, in order.
val ShownPeriods = listOf(StatsPeriod.Week, StatsPeriod.Month, StatsPeriod.Year, StatsPeriod.AllTime)

// Where the Stats page counts from.
@Serializable
enum class StatsSource(val label: String) { Library("Local"), LastFm("Last.fm"), ListenBrainz("ListenBrainz") }

// A stretch of days: from `start` up to (not including) `end`, its name,
// and its bars (a day each for a week or month, a month each for a year).
data class StatsRange(val start: LocalDate, val end: LocalDate, val title: String, val bars: List<Pair<String, LocalDate>>, val barWord: String) {
    fun fromMs(zone: ZoneId) = start.atStartOfDay(zone).toInstant().toEpochMilli()
    fun toMs(zone: ZoneId) = end.atStartOfDay(zone).toInstant().toEpochMilli()
}

// The stretch a period covers, `back` months or years before this one; null for all time.
fun statsRange(period: StatsPeriod, back: Int = 0, today: LocalDate = LocalDate.now(), locale: Locale = Locale.getDefault()): StatsRange? = when (period) {
    StatsPeriod.AllTime -> null
    StatsPeriod.Week -> {
        val start = today.minusDays(6)
        StatsRange(start, today.plusDays(1), "Last 7 days", (0..6).map { d -> start.plusDays(d.toLong()).let { it.dayOfWeek.getDisplayName(TextStyle.SHORT, locale) to it } }, "day")
    }
    StatsPeriod.Month -> {
        val start = today.withDayOfMonth(1).minusMonths(back.toLong())
        val end = start.plusMonths(1)
        val days = start.lengthOfMonth()
        StatsRange(start, end, "${start.month.getDisplayName(TextStyle.FULL, locale)} ${start.year}", (0 until days).map { d -> "${d + 1}" to start.plusDays(d.toLong()) }, "day")
    }
    StatsPeriod.Year, StatsPeriod.Review -> {
        val start = today.withDayOfYear(1).minusYears(back.toLong())
        StatsRange(start, start.plusYears(1), "${start.year}", (0 until 12).map { m -> start.plusMonths(m.toLong()).let { it.month.getDisplayName(TextStyle.SHORT, locale) to it } }, "month")
    }
}

// Where a stretch begins, in milliseconds; null for all time.
fun StatsPeriod.from(today: LocalDate = LocalDate.now(), zone: ZoneId = ZoneId.systemDefault()): Long? = statsRange(this, 0, today)?.fromMs(zone)

// One line of a top list: what it is, under it, its picture, how many
// plays, and the page it opens (an artist, an album) or the song it plays.
class StatItem(val title: String, val sub: String?, val coverArt: String?, val plays: Long, val open: Page? = null, val song: Song? = null, val url: String? = null, val mbid: String? = null)

data class StatsView(
    val plays: Long,
    val heardMs: Long,
    val songs: Int,
    val artists: Int,
    val topSongs: List<StatItem>,
    val topArtists: List<StatItem>,
    val topAlbums: List<StatItem>,
    // Plays in each bar of the stretch (days or months), with its label.
    val bars: List<Pair<String, Long>> = emptyList(),
    val barWord: String = "day",
    val chartsPending: Boolean = false,
)

private fun plays(n: Long) = if (n == 1L) "1 play" else "$n plays"

// Album membership belongs to the artist page. Each credited recording
// artist gets the listen once, while the track and total still count once.
internal fun Song.recordingArtists(): List<ArtistRef> =
    artists.ifEmpty { listOf(ArtistRef(artistId.orEmpty(), artist.orEmpty())) }.distinctBy { it.id.ifBlank { it.name } }

// The top `count` of each, from songs and how many times each was played.
private fun statsOf(counted: List<Pair<Song, Long>>, heardMs: Long, artistName: (String) -> String?, count: Int, artistPicture: (String) -> String? = { null }): StatsView {
    val played = counted.filter { it.second > 0 }
    val byArtist = played.flatMap { (song, n) -> song.recordingArtists().map { Triple(it, song, n) } }
        .groupBy { it.first.id.ifBlank { it.first.name } }
    val byAlbum = played.filter { !it.first.albumId.isNullOrBlank() }.groupBy { it.first.albumId!! }
    return StatsView(
        plays = played.sumOf { it.second },
        heardMs = heardMs,
        songs = played.size,
        artists = byArtist.size,
        topSongs = played.sortedByDescending { it.second }.take(count).map { (song, n) ->
            StatItem(song.title, listOfNotNull(song.displayArtist ?: song.artist, plays(n)).joinToString(" · "), song.coverArt, n, song = song)
        },
        topArtists = byArtist.values.sortedByDescending { list -> list.sumOf { it.third } }.take(count).map { list ->
            val first = list.first().first
            val id = first.id.ifBlank { null }
            val n = list.sumOf { it.third }
            val name = id?.let(artistName) ?: first.name
            StatItem(name, plays(n), id?.let(artistPicture) ?: list.maxByOrNull { it.third }?.second?.coverArt, n, open = id?.let { Page.Artist(it, name) })
        },
        topAlbums = byAlbum.entries.sortedByDescending { (_, list) -> list.sumOf { it.second } }.take(count).map { (id, list) ->
            val first = list.first().first
            val n = list.sumOf { it.second }
            StatItem(first.album.orEmpty(), listOfNotNull(first.artist, plays(n)).joinToString(" · "), first.coverArt, n, open = Page.Album(id))
        },
    )
}

// All time, from Navidrome's play counts on the library's songs.
fun allTimeStats(songs: List<Song>, artistName: (String) -> String? = { null }, count: Int = 10, artistPicture: (String) -> String? = { null }): StatsView {
    val counted = songs.map { it to (it.playCount ?: 0L) }
    val heard = counted.sumOf { (song, n) -> n * song.duration * 1000L }
    return statsOf(counted, heard, artistName, count, artistPicture)
}

// A stretch, from the plays logged on this computer since `from`; each
// song as the library has it now, or as the log kept it.
fun periodStats(log: List<LoggedPlay>, from: Long, library: Map<String, Song>, artistName: (String) -> String? = { null }, count: Int = 10, artistPicture: (String) -> String? = { null }, to: Long = Long.MAX_VALUE): StatsView {
    val inside = log.filter { it.at in from until to }
    val counted = inside.groupBy { it.song.id }.map { (id, list) ->
        val kept = list.last().song
        val song = library[id] ?: Song(id, kept.title, artist = kept.artist, artistId = kept.artistId, album = kept.album, albumId = kept.albumId, coverArt = kept.coverArt, duration = kept.duration)
        song to list.size.toLong()
    }
    return statsOf(counted, inside.sumOf { it.heardMs }, artistName, count, artistPicture)
}

// Hours and minutes in words: "86 h 12 min", "45 min".
fun listenedText(ms: Long): String {
    val minutes = ms / 60_000
    return if (minutes >= 60) "${minutes / 60} h ${minutes % 60} min" else "$minutes min"
}

// Plays in each bar of a stretch, from this computer's log.
fun localBars(log: List<LoggedPlay>, range: StatsRange, zone: ZoneId = ZoneId.systemDefault()): List<Pair<String, Long>> {
    val starts = range.bars.map { it.second }
    val counts = LongArray(starts.size)
    log.forEach { play ->
        val day = Instant.ofEpochMilli(play.at).atZone(zone).toLocalDate()
        if (day >= range.start && day < range.end) {
            val at = starts.indexOfLast { it <= day }
            if (at >= 0) counts[at]++
        }
    }
    return range.bars.mapIndexed { at, (label, _) -> label to counts[at] }
}

@Composable
fun StatsPage(app: AppState, visit: Visit) {
    val list = rememberListState(app.navigator, visit)
    val period = Ter0Settings.statsPeriod.let { if (it == StatsPeriod.Review) StatsPeriod.Year else it }
    // How many months or years back (the arrows).
    var back by remember(period) { mutableStateOf(0) }
    val range = remember(period, back) { statsRange(period, back) }
    val sources = buildList {
        add(StatsSource.Library)
        if (Ter0Settings.lastFmUser.isNotBlank() && Ter0Settings.lastFmKey.isNotBlank()) add(StatsSource.LastFm)
        if (Ter0Settings.listenBrainzUser.isNotBlank()) add(StatsSource.ListenBrainz)
    }
    val source = Ter0Settings.statsSource.takeIf { it in sources } ?: StatsSource.Library
    val remote = source != StatsSource.Library
    val lastFm = Ter0Settings.lastFmUser.trim()
    val brainz = Ter0Settings.listenBrainzUser.trim()
    val profiles = listOf(lastFm, brainz, Ter0Settings.profileVersion.toString())
    // The lists shown whole (their top 50), by a click on their title.
    var open by remember { mutableStateOf(emptySet<String>()) }
    fun toggle(key: String) { open = if (key in open) open - key else open + key }
    var problem by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var lastNonce by remember { mutableIntStateOf(0) }
    val pointer = LocalPointer.current
    var monthAnchor by remember { mutableStateOf(IntRect.Zero) }
    WithLibrary(app) { index ->
        // Read again when the song changes, as a play counts then.
        val playing by remember(app.player) { app.player.state.map { it.current?.song?.id }.distinctUntilChanged() }
            .collectAsState(app.player.state.value.current?.song?.id)
        var progress by remember(index, source, profiles, range, reloadNonce) { mutableStateOf<String?>(null) }
        val view by produceState<StatsView?>(null, index, range, period, source, profiles, reloadNonce, if (remote) null else playing) {
            value = null
            problem = null
            val forceRefresh = reloadNonce != lastNonce
            lastNonce = reloadNonce
            val zone = ZoneId.systemDefault()
            if (remote) {
                try {
                    value = app.chartCache.review(index, source, profiles, range, forceRefresh = forceRefresh) { history ->
                        withContext(Dispatchers.IO) {
                            if (source == StatsSource.ListenBrainz) ListenBrainz(app.http, brainz).review(index, range, zone, history = history) { done, total ->
                                progress = "Building ListenBrainz charts from history · %,d of %,d plays".format(done, total)
                            }
                            else lastFmStats(LastFm(app.http, lastFm, Ter0Settings.lastFmKey.trim()), range, index, zone, history = history)
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (_: Exception) {
                    problem = if (source == StatsSource.ListenBrainz) "Check the public username in Settings › Plays and sync, or try again later."
                        else "Check the username and API key in Settings › Plays and sync, or try again later."
                }
            } else {
                value = withContext(Dispatchers.Default) {
                    val names = chartArtistNames(index)
                    val pictures = index.artists.filter { !it.coverArt.isNullOrBlank() }.associate { it.id to it.coverArt }
                    if (range == null) {
                        allTimeStats(index.songs, names::get, count = 50, artistPicture = pictures::get)
                    } else {
                        val log = app.plays.log()?.read().orEmpty()
                        periodStats(log, range.fromMs(zone), index.songs.associateBy { it.id }, names::get, count = 50, artistPicture = pictures::get, to = range.toMs(zone))
                            .copy(bars = localBars(log, range, zone), barWord = range.barWord)
                    }
                }
            }
        }
        val shown = view
        fun openItem(item: StatItem) {
            item.open?.let(app.navigator::go) ?: item.url?.let { app.openUrl(it) }
        }
        fun playItem(item: StatItem) {
            val songs = shown?.topSongs?.mapNotNull { it.song }.orEmpty()
            val song = item.song
            if (song != null) app.play(songs, start = songs.indexOf(song).coerceAtLeast(0), source = "Your top songs") else openItem(item)
        }
        fun openMenu(item: StatItem) {
            val song = item.song
            if (song != null) {
                app.popups.showAt(pointer.point) { close -> SongMenu(app, listOf(song), close = close) }
                return
            }
            when (val target = item.open) {
                is Page.Album -> {
                    val album = index.albums.firstOrNull { it.id == target.id } ?: return
                    app.popups.showAt(pointer.point) { close -> AlbumMenu(app, album, close = close) }
                }
                is Page.Artist -> {
                    val artist = index.artists.firstOrNull { it.id == target.id }
                    app.popups.showAt(pointer.point) { close ->
                        ArtistMenu(app, target.id, artist?.name ?: item.title, artist?.starred, close = close, userRating = artist?.userRating)
                    }
                }
                else -> {}
            }
        }
        LazyColumn(Modifier.fillMaxSize().scrollbar(list), list, contentPadding = PaddingValues(start = PageSide, end = PageSide, top = Space.L, bottom = Space.Xl)) {
            item(key = "head") {
                PageHeader(
                    range?.title?.let { "$it in review" } ?: "All time in review",
                    detail = when {
                        remote -> "From your ${source.label} profile (${if (source == StatsSource.ListenBrainz) brainz else lastFm}), across devices."
                        range == null -> "Every device, from Navidrome's play counts."
                        else -> "Played on this computer (counted since ${Brand.SHOWN_NAME} first played)."
                    },
                    control = {
                        Column(verticalArrangement = Arrangement.spacedBy(Space.S)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.M)) {
                                GlazeSegments(ShownPeriods, period, { it.label }, { Ter0Settings.statsPeriod(it) })
                                if (period == StatsPeriod.Month) {
                                    Row(
                                        Modifier
                                            .height(ControlHeight.M)
                                            .onGloballyPositioned { monthAnchor = it.windowRect() }
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color(0xFF101013))
                                            .border(1.dp, Color(0xFF1E1D23), RoundedCornerShape(10.dp))
                                            .padding(horizontal = Space.Xs),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        IconAction(OctoIcons.Back, "Earlier month", { back++ }, size = ControlHeight.S, iconSize = IconSize.Inline)
                                        Txt(
                                            "${range?.title.orEmpty()} ▾",
                                            DesktopType.body.copy(fontWeight = FontWeight.Medium),
                                            OctoColors.Accent,
                                            Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .pointerHoverIcon(PointerIcon.Hand)
                                                .clickable(role = Role.Button) {
                                                    val currentStart = range?.start ?: LocalDate.now().withDayOfMonth(1)
                                                    app.popups.showUnder(monthAnchor, width = 260.dp) { close ->
                                                        MonthGridPopover(currentStart, onPick = { pickedYear, pickedMonth ->
                                                            val now = LocalDate.now()
                                                            back = ((now.year - pickedYear) * 12 + (now.monthValue - pickedMonth.value)).coerceAtLeast(0)
                                                            close()
                                                        })
                                                    }
                                                }
                                                .padding(horizontal = Space.S, vertical = Space.Xxs),
                                        )
                                        IconAction(OctoIcons.Forward, "Later month", { if (back > 0) back-- }, size = ControlHeight.S, iconSize = IconSize.Inline, enabled = back > 0)
                                    }
                                } else if (period == StatsPeriod.Year) {
                                    IconAction(OctoIcons.Back, "Earlier", { back++ }, size = ControlHeight.M, iconSize = IconSize.Toolbar)
                                    IconAction(OctoIcons.Forward, "Later", { if (back > 0) back-- }, size = ControlHeight.M, iconSize = IconSize.Toolbar, enabled = back > 0)
                                }
                                IconAction(RefreshIcon, "Refresh stats", { reloadNonce++ }, size = ControlHeight.M, iconSize = IconSize.Toolbar, enabled = shown != null || problem != null)
                            }
                            if (sources.size > 1) GlazeSegments(sources, source, { it.label }, { Ter0Settings.statsSource(it) })
                        }
                    },
                    actions = if (shown == null || shown.topSongs.none { it.song != null }) null else ({
                        val songs = shown.topSongs.mapNotNull { it.song }
                        PlayAndShuffle({ app.play(songs, source = "Your top songs") }, { app.play(songs, shuffle = true, source = "Your top songs") })
                    }),
                )
            }
            problem?.let { words ->
                item(key = "problem") { NothingHere("${source.label} couldn't be read", words) }
                return@LazyColumn
            }
            if (shown == null) {
                item(key = "loading") { PageLoadingLine(progress ?: if (remote) "Asking ${source.label}" else "Counting") }
                return@LazyColumn
            }
            if (shown.chartsPending) item(key = "pending") {
                Txt("ListenBrainz charts may be incomplete. Refresh to retry.", DesktopType.body, OctoColors.TextSecondary)
            }
            if (shown.plays == 0L) {
                item(key = "none") { NothingHere("Nothing played yet", if (range == null) "Play something and it counts here." else "Nothing played in this stretch.") }
                return@LazyColumn
            }
            item(key = "review") { ReviewHero(shown, range, ::openItem, ::playItem) }
            item(key = "facts") {
                Row(Modifier.fillMaxWidth().padding(bottom = Space.Xl), horizontalArrangement = Arrangement.spacedBy(Space.Xl * 2)) {
                    Fact("%,d".format(shown.plays), "plays")
                    Fact((if (remote) "≈ " else "") + listenedText(shown.heardMs), "listened")
                    if (!shown.chartsPending || shown.songs > 0) Fact("%,d".format(shown.songs), "songs")
                    if (!shown.chartsPending || shown.artists > 0) Fact("%,d".format(shown.artists), "artists")
                }
            }
            section("artists", "Top artists", shown.topArtists, ArtistShapes.small, "artists" in open, { toggle("artists") }, ::openMenu) { item -> openItem(item) }
            section("albums", "Top albums", shown.topAlbums, Corner.ArtSShape, "albums" in open, { toggle("albums") }, ::openMenu) { item -> openItem(item) }
            section("songs", "Top songs", shown.topSongs, Corner.ArtSShape, "songs" in open, { toggle("songs") }, ::openMenu) { item -> playItem(item) }
        }
    }
}

// The top of every period: its top artist, album and song as large cards,
// then its busiest day or month and a bar for each.
@Composable
private fun ReviewHero(view: StatsView, range: StatsRange?, onOpen: (StatItem) -> Unit, onPlay: (StatItem) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = Space.Xl), verticalArrangement = Arrangement.spacedBy(Space.Xl)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Space.L)) {
            TopCard("Top artist", view.topArtists.firstOrNull(), ArtistShapes.card, OctoIcons.Artist, Modifier.weight(1f), onOpen)
            TopCard("Top album", view.topAlbums.firstOrNull(), Corner.ArtMShape, OctoIcons.Album, Modifier.weight(1f), onOpen)
            TopCard("Top song", view.topSongs.firstOrNull(), Corner.ArtMShape, OctoIcons.Songs, Modifier.weight(1f), onPlay)
        }
        val bars = view.bars
        if (bars.any { it.second > 0 }) {
            val best = bars.indices.maxBy { bars[it].second }
            val n = bars[best].second
            val name = if (range != null && view.barWord == "day" && bars.size > 7) "${bars[best].first} ${range.title}" else bars[best].first
            Txt("Busiest ${view.barWord}: $name (${if (n == 1L) "1 play" else "%,d plays".format(n)})", DesktopType.emphasis, OctoColors.TextPrimary)
            val most = bars.maxOf { it.second }.coerceAtLeast(1)
            Row(Modifier.fillMaxWidth().height(120.dp), horizontalArrangement = Arrangement.spacedBy(if (bars.size > 12) Space.Xxs else Space.S), verticalAlignment = Alignment.Bottom) {
                bars.forEachIndexed { at, (label, count) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                        Box(
                            Modifier.fillMaxWidth().height((96f * count / most).dp.coerceAtLeast(2.dp))
                                .background(if (at == best) OctoColors.Accent else OctoColors.SurfaceRaised, RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)),
                        )
                        // Every label for months and a week; every fifth day for a month.
                        Txt(if (bars.size <= 12 || at % 5 == 0 || at == bars.lastIndex) label else "", DesktopType.meta, OctoColors.TextMuted, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun TopCard(what: String, item: StatItem?, shape: Shape, placeholder: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, onClick: (StatItem) -> Unit) {
    if (item == null) return Spacer(modifier)
    Row(
        modifier
            .fillMaxHeight()
            .background(OctoColors.SurfaceRaised.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            .pointerHoverIcon(PointerIcon.Hand)
            .clickable(role = Role.Button) { onClick(item) }
            .padding(Space.L),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.L),
    ) {
        Cover(item.coverArt, Modifier.size(112.dp), shape = shape, placeholder = placeholder)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Space.Xs)) {
            Txt(what, DesktopType.meta, OctoColors.TextSecondary)
            Txt(item.title, DesktopType.pageTitle.copy(fontSize = 24.sp), OctoColors.TextPrimary, maxLines = 2)
            item.sub?.let { Txt(it, DesktopType.body, OctoColors.TextSecondary, maxLines = 2) }
        }
    }
}

@Composable
private fun Fact(value: String, label: String) {
    Column {
        Txt(value, DesktopType.pageTitle, OctoColors.TextPrimary)
        Txt(label, DesktopType.meta, OctoColors.TextSecondary)
    }
}

// A top list in two columns, read down: its rank, picture, name and plays.
private fun androidx.compose.foundation.lazy.LazyListScope.section(
    key: String,
    title: String,
    all: List<StatItem>,
    shape: Shape,
    whole: Boolean,
    onWhole: () -> Unit,
    onContext: ((StatItem) -> Unit)? = null,
    onClick: (StatItem) -> Unit,
) {
    if (all.isEmpty()) return
    val items = if (whole) all else all.take(10)
    item(key = "$key-title") {
        SectionTitle(title, action = when {
            all.size <= 10 -> null
            whole -> "Show top 10"
            else -> "Show top ${all.size}"
        }, onAction = onWhole)
    }
    // Down the left column, then the right: 1 to 5, then 6 to 10.
    val rows = (items.size + 1) / 2
    for (row in 0 until rows) {
        val pair = listOfNotNull(IndexedValue(row, items[row]), items.getOrNull(row + rows)?.let { IndexedValue(row + rows, it) })
        item(key = "$key-$row") {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.L)) {
                pair.forEach { (at, item) ->
                    StatRow(
                        at + 1,
                        item,
                        shape,
                        Modifier.weight(1f),
                        onRightClick = onContext?.let { ctx -> { ctx(item) } },
                    ) { onClick(item) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
    item(key = "$key-gap") { Spacer(Modifier.height(Space.L)) }
}

@Composable
private fun StatRow(
    rank: Int,
    item: StatItem,
    shape: Shape,
    modifier: Modifier,
    onRightClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier
            .pointerHoverIcon(PointerIcon.Hand)
            .then(if (onRightClick != null) Modifier.onRightClick(onRightClick) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = Space.Xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Space.M),
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.CenterEnd) { Txt("$rank", DesktopType.body, OctoColors.TextMuted, align = TextAlign.End) }
        Cover(item.coverArt, Modifier.size(48.dp), shape = shape, placeholder = if (item.song != null) OctoIcons.Songs else if (item.open is Page.Artist) OctoIcons.Artist else OctoIcons.Album)
        Column(Modifier.weight(1f)) {
            CutTxt(item.title, DesktopType.body, OctoColors.TextPrimary, Modifier)
            item.sub?.let { CutTxt(it, DesktopType.meta, OctoColors.TextSecondary, Modifier) }
        }
    }
}

@Composable
private fun MonthGridPopover(currentStart: LocalDate, onPick: (Int, Month) -> Unit) {
    val now = LocalDate.now()
    var year by remember(currentStart) { mutableIntStateOf(currentStart.year) }
    Column(Modifier.padding(horizontal = Space.M, vertical = Space.S), verticalArrangement = Arrangement.spacedBy(Space.S)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconAction(OctoIcons.Back, "Previous year", { year-- }, size = ControlHeight.S, iconSize = IconSize.Inline)
            Txt("$year", DesktopType.emphasis, OctoColors.TextPrimary)
            IconAction(OctoIcons.Forward, "Next year", { if (year < now.year) year++ }, size = ControlHeight.S, iconSize = IconSize.Inline, enabled = year < now.year)
        }
        Month.entries.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Space.Xs)) {
                row.forEach { month ->
                    val future = year > now.year || (year == now.year && month.value > now.monthValue)
                    val selected = year == currentStart.year && month == currentStart.month
                    val label = month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                    Box(
                        Modifier
                            .weight(1f)
                            .height(ControlHeight.S)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) Color(0xFF1E1D24) else Color.Transparent)
                            .then(
                                if (!future) {
                                    Modifier.pointerHoverIcon(PointerIcon.Hand).clickable(role = Role.Button) { onPick(year, month) }
                                } else Modifier,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Txt(
                            label,
                            if (selected) DesktopType.body.copy(fontWeight = FontWeight.SemiBold) else DesktopType.body,
                            when {
                                future -> OctoColors.TextMuted.copy(alpha = 0.35f)
                                selected -> OctoColors.Accent
                                else -> OctoColors.TextPrimary
                            },
                        )
                    }
                }
            }
        }
    }
}
