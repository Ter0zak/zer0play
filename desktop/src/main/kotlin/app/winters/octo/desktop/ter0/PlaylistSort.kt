package app.winters.octo.desktop.ter0

import app.winters.octo.design.Corner
import app.winters.octo.desktop.ui.DropLit
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.winters.octo.desktop.ui.LocalDrag
import app.winters.octo.desktop.ui.isDropOver
import app.winters.octo.desktop.ui.playlistDropTarget
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.design.IconAction
import app.winters.octo.design.IconSize
import app.winters.octo.design.MenuRow
import app.winters.octo.design.MenuSeparator
import app.winters.octo.design.MenuTitle
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.winters.octo.desktop.settings.AppPlaces
import app.winters.octo.subsonic.Playlist
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import java.io.File
import java.text.Collator
import java.text.Normalizer
import java.util.Locale

// The sidebar's playlist order (Phase 3): a sort button on the Playlists
// header. Octo shows playlists in the server's order and has no sort.

enum class PlaylistOrder(val label: String) {
    Server("Server order"),
    Custom("Custom"),
    Name("Name"),
    Updated("Recently updated"),
    Created("Recently created"),
    Songs("Most songs"),
}

@Serializable
data class PlaylistSortChoice(val order: PlaylistOrder = PlaylistOrder.Server, val reversed: Boolean = false)

// Names compare as people read them: case and accents aside ("Éte" beside
// "ete"), and runs of digits by their value ("9_" before "10_").
private val collator: Collator = Collator.getInstance(Locale.ROOT).apply { strength = Collator.PRIMARY }
private val Digits = Regex("""\d+""")

private fun nameKey(name: String): String {
    val plain = Normalizer.normalize(name, Normalizer.Form.NFKD).replace(Regex("""\p{M}"""), "")
    return Digits.replace(plain) { it.value.trimStart('0').padStart(12, '0') }
}

// `reversed` turns the order around: Z to A, oldest first, fewest songs.
// `custom` is the order the listener dragged the playlists into; playlists
// it doesn't know yet (made since) come first, in the server's order.
fun sortPlaylists(lists: List<Playlist>, choice: PlaylistSortChoice, custom: List<String> = emptyList()): List<Playlist> {
    val sorted = when (choice.order) {
        PlaylistOrder.Server -> lists
        PlaylistOrder.Custom -> {
            val place = custom.withIndex().associate { (i, id) -> id to i }
            lists.sortedBy { place[it.id] ?: -1 }
        }
        PlaylistOrder.Name -> lists.sortedWith(compareBy(collator) { nameKey(it.name) })
        // ISO dates sort as text; newest first.
        PlaylistOrder.Updated -> lists.sortedByDescending { it.changed.orEmpty() }
        PlaylistOrder.Created -> lists.sortedByDescending { it.created.orEmpty() }
        PlaylistOrder.Songs -> lists.sortedByDescending { it.songCount }
    }
    return if (choice.reversed) sorted.asReversed() else sorted
}

// The words for each order's two directions: as it first sorts, and turned
// around (`reversed`).
fun directionLabel(order: PlaylistOrder, reversed: Boolean): String = when (order) {
    PlaylistOrder.Server -> if (reversed) "Reversed" else "As listed"
    PlaylistOrder.Custom -> "Drag to arrange"
    PlaylistOrder.Name -> if (reversed) "Z to A" else "A to Z"
    PlaylistOrder.Updated, PlaylistOrder.Created -> if (reversed) "Oldest first" else "Newest first"
    PlaylistOrder.Songs -> if (reversed) "Fewest first" else "Most first"
}

// ter0music's own settings, in their own file beside Octo's
// (~/.config/ter0music/ter0.json), so Octo's settings file stays Octo's.
object Ter0Settings {
    @Serializable
    private data class Saved(
        val playlistSort: PlaylistSortChoice = PlaylistSortChoice(),
        // Playlist ids in the listener's own order (PlaylistOrder.Custom).
        val playlistOrder: List<String> = emptyList(),
        // The ter0music look last put in place (Ter0Look), so it is put in
        // place once and the listener's own picks win after.
        val look: Int = 0,
        // An artist's releases on one shelf (ter0/Releases.kt).
        val condenseReleases: Boolean = true,
        // Monthly playlists in year folders, without their prefix (ter0/YearFolders.kt).
        val yearFolders: Boolean = true,
        // Artists' pictures as circles (Octo's) rather than rounded squares.
        val roundArtists: Boolean = false,
        // Who made a playlist, and whether it's public, on its page.
        val playlistOwner: Boolean = false,
        // Sidebar entries hidden, and the listener's order for them (SidebarLayout.kt).
        val sidebarHidden: Set<String> = emptySet(),
        val sidebarOrder: List<String> = emptyList(),
        // How an artist's Popular songs are picked (ArtistExtras.kt).
        val popularMix: PopularMix = PopularMix.Mixed,
        // The Stats page's stretch (Stats.kt).
        val statsPeriod: StatsPeriod = StatsPeriod.AllTime,
        // Live lists saved on Navidrome as smart playlists: list id to playlist id.
        val smartPlaylists: Map<String, String> = emptyMap(),
        // A romanized line under Korean and Japanese lyrics (Romanize.kt).
        val romanizeLyrics: Boolean = true,
        // How roomy the sidebar's playlists are (SidebarLayout.kt).
        val sidebarSize: SidebarSize = SidebarSize.Comfortable,
        // Home's New releases shelf (NewReleases.kt).
        val newReleases: Boolean = true,
        // The cards' size (CoverSize.kt).
        val coverSize: CoverSize = CoverSize.Medium,
        // The name Home's greeting uses; empty for the Navidrome account's (Greeting.kt).
        val greetingName: String = "",
        // Playlists played lately, newest first (Greeting.kt's tiles).
        val playedPlaylists: List<String> = emptyList(),
        // Octo server shelves and Discovery radio shown (OctoExtras.kt).
        val octoExtras: Boolean = false,
        // Read-only Last.fm for the Stats page (LastFm.kt): a username and the
        // user's own API key, omitted from backups by default.
        val lastFmUser: String = "",
        val lastFmKey: String = "",
        val listenBrainzUser: String = "",
        val artistCommunity: Boolean = false,
        val mixPhotos: Boolean = true,
        val mixHistory: MixHistory = MixHistory.Auto,
        val skipTagged: Boolean = true,
        val statsSource: StatsSource = StatsSource.Library,
    )

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }
    private val file = ProfileFile(
        File(AppPlaces.forSystem().config, "ter0.json").toPath(),
        onLoadFailure = ProfileLoadFailures::report,
    )

    private var saved: Saved by mutableStateOf(file.load(Saved()) { json.decodeFromString<Saved>(it) })
    internal val loadFailed: Boolean get() = file.loadFailed
    internal val saveBlocked: Boolean get() = file.saveBlocked

    // Set by the tests, which keep it in memory.
    internal var keep: Boolean = true

    internal fun exportForBackup(includeLastFmKey: Boolean = false): JsonObject {
        val settings = json.encodeToJsonElement(Saved.serializer(), saved).jsonObject
        return if (includeLastFmKey) settings else JsonObject(settings - "lastFmKey")
    }

    internal fun validateBackup(from: JsonElement) {
        val settings = from.jsonObject
        // Version 1 has always exported both fields, even at their defaults.
        require("playlistSort" in settings && "playlistOrder" in settings)
        json.decodeFromJsonElement(Saved.serializer(), settings)
    }

    // Remap the custom order and keep the destination look and any redacted key.
    internal fun restore(from: JsonElement, id: (String) -> String?) {
        val read = json.decodeFromJsonElement(Saved.serializer(), from)
        val next = read.copy(
            playlistOrder = read.playlistOrder.mapNotNull(id),
            look = saved.look,
            lastFmKey = if ("lastFmKey" in from.jsonObject) read.lastFmKey else saved.lastFmKey,
        )
        if (keep) file.write(json.encodeToString(Saved.serializer(), next))
        saved = next
        profileVersion++
    }

    private fun save() {
        if (!keep || file.saveBlocked) return
        runCatching { file.write(json.encodeToString(Saved.serializer(), saved)) }
            .onFailure { System.err.println("ter0music: could not save ter0.json: $it") }
    }

    val playlistSort: PlaylistSortChoice get() = saved.playlistSort

    val playlistOrder: List<String> get() = saved.playlistOrder

    val look: Int get() = saved.look

    // Every playlist id in the order the sidebar has them, shown or in a
    // shut folder, set by the sidebar as it draws; custom order works on it.
    var allShown: List<String> = emptyList()

    val condenseReleases: Boolean get() = saved.condenseReleases

    fun condenseReleases(on: Boolean) {
        saved = saved.copy(condenseReleases = on)
        save()
    }

    val yearFolders: Boolean get() = saved.yearFolders

    val roundArtists: Boolean get() = saved.roundArtists

    val playlistOwner: Boolean get() = saved.playlistOwner

    val sidebarHidden: Set<String> get() = saved.sidebarHidden

    val popularMix: PopularMix get() = saved.popularMix

    val statsPeriod: StatsPeriod get() = saved.statsPeriod

    val smartPlaylists: Map<String, String> get() = saved.smartPlaylists

    val romanizeLyrics: Boolean get() = saved.romanizeLyrics

    val sidebarSize: SidebarSize get() = saved.sidebarSize

    fun sidebarSize(size: SidebarSize) {
        saved = saved.copy(sidebarSize = size)
        save()
    }

    val newReleases: Boolean get() = saved.newReleases

    val coverSize: CoverSize get() = saved.coverSize

    val greetingName: String get() = saved.greetingName

    val playedPlaylists: List<String> get() = saved.playedPlaylists

    val octoExtras: Boolean get() = saved.octoExtras

    internal var profileVersion by mutableStateOf(0L)
        private set

    val lastFmUser: String get() = saved.lastFmUser
    val lastFmKey: String get() = saved.lastFmKey
    val listenBrainzUser: String get() = saved.listenBrainzUser
    val artistCommunity: Boolean get() = saved.artistCommunity

    fun artistCommunity(on: Boolean) {
        saved = saved.copy(artistCommunity = on)
        save()
    }

    val mixPhotos: Boolean get() = saved.mixPhotos
    val mixHistory: MixHistory get() = saved.mixHistory

    fun listenBrainz(user: String) {
        profileVersion++
        saved = saved.copy(listenBrainzUser = user)
        save()
    }

    val skipTagged: Boolean get() = saved.skipTagged

    fun skipTagged(on: Boolean) {
        saved = saved.copy(skipTagged = on)
        profileVersion++
        save()
    }

    fun mixHistory(choice: MixHistory) {
        saved = saved.copy(mixHistory = choice)
        save()
    }

    fun mixPhotos(on: Boolean) {
        saved = saved.copy(mixPhotos = on)
        save()
    }

    val statsSource: StatsSource get() = saved.statsSource

    fun lastFm(user: String = saved.lastFmUser, key: String = saved.lastFmKey) {
        profileVersion++
        saved = saved.copy(lastFmUser = user, lastFmKey = key)
        save()
    }

    fun statsSource(source: StatsSource) {
        saved = saved.copy(statsSource = source)
        save()
    }

    fun octoExtras(on: Boolean) {
        saved = saved.copy(octoExtras = on)
        save()
    }

    fun playedPlaylist(id: String) {
        if (saved.playedPlaylists.firstOrNull() == id) return
        saved = saved.copy(playedPlaylists = (listOf(id) + saved.playedPlaylists.filter { it != id }).take(12))
        save()
    }

    fun greetingName(name: String) {
        saved = saved.copy(greetingName = name)
        save()
    }

    fun coverSize(size: CoverSize) {
        saved = saved.copy(coverSize = size)
        save()
    }

    fun newReleases(on: Boolean) {
        saved = saved.copy(newReleases = on)
        save()
    }

    fun romanizeLyrics(on: Boolean) {
        saved = saved.copy(romanizeLyrics = on)
        save()
    }

    fun smartPlaylist(list: String, playlist: String) {
        saved = saved.copy(smartPlaylists = saved.smartPlaylists + (list to playlist))
        save()
    }

    fun statsPeriod(period: StatsPeriod) {
        saved = saved.copy(statsPeriod = period)
        save()
    }

    fun popularMix(mix: PopularMix) {
        saved = saved.copy(popularMix = mix)
        save()
    }
    val sidebarOrder: List<String> get() = saved.sidebarOrder

    fun sidebar(hidden: Set<String> = saved.sidebarHidden, order: List<String> = saved.sidebarOrder) {
        saved = saved.copy(sidebarHidden = hidden, sidebarOrder = order)
        save()
    }

    fun playlistOwner(on: Boolean) {
        saved = saved.copy(playlistOwner = on)
        save()
    }

    fun roundArtists(on: Boolean) {
        saved = saved.copy(roundArtists = on)
        save()
    }

    fun yearFolders(on: Boolean) {
        saved = saved.copy(yearFolders = on)
        save()
    }

    fun lookApplied(version: Int) {
        saved = saved.copy(look = version)
        save()
    }

    fun sortPlaylistsBy(choice: PlaylistSortChoice) {
        saved = saved.copy(playlistSort = choice)
        save()
    }

    // Playlists dropped on a row (only while sorted by Custom): the shown
    // order, with them moved to the drop, becomes the custom one.
    fun dropPlaylists(moved: List<String>, target: String, shown: List<String>) {
        val order = reordered(shown, moved, target) ?: return
        saved = saved.copy(playlistSort = PlaylistSortChoice(PlaylistOrder.Custom), playlistOrder = order)
        save()
    }

    // "Save as custom order": the order shown now becomes the custom
    // one, and the sort moves to Custom.
    fun dropAfter(moved: List<String>, target: String, shown: List<String>) {
        val order = reorderedAfter(shown, moved, target) ?: return
        saved = saved.copy(playlistSort = PlaylistSortChoice(PlaylistOrder.Custom), playlistOrder = order)
        save()
    }

    fun dropBefore(moved: List<String>, target: String, shown: List<String>) {
        val order = reorderedBefore(shown, moved, target) ?: return
        saved = saved.copy(playlistSort = PlaylistSortChoice(PlaylistOrder.Custom), playlistOrder = order)
        save()
    }

    fun keepAsCustom(shown: List<String>) {
        saved = saved.copy(playlistSort = PlaylistSortChoice(PlaylistOrder.Custom), playlistOrder = shown)
        save()
    }

    // Dragging arranges playlists only while they are sorted by Custom, so
    // the custom order never changes behind another sort.
    val arranging: Boolean get() = saved.playlistSort.order == PlaylistOrder.Custom
}

// The order `shown` with `moved` taken out and put back at `target`: after
// it when they came from above (dragged down), before it otherwise. Null when
// nothing would move (dropped on themselves).
// The same, with the moved playlists always just before `target` (a
// folder's first playlist, when they are dropped above its folder).
// The same, with them just after `target`.
fun reorderedAfter(shown: List<String>, moved: List<String>, target: String): List<String>? {
    if (target in moved || target !in shown) return null
    val movedHere = moved.filter { it in shown }.ifEmpty { return null }
    val rest = shown.filterNot { it in movedHere }.toMutableList()
    rest.addAll(rest.indexOf(target) + 1, movedHere)
    return rest
}

fun reorderedBefore(shown: List<String>, moved: List<String>, target: String): List<String>? {
    if (target in moved || target !in shown) return null
    val movedHere = moved.filter { it in shown }.ifEmpty { return null }
    val rest = shown.filterNot { it in movedHere }.toMutableList()
    rest.addAll(rest.indexOf(target), movedHere)
    return rest
}

fun reordered(shown: List<String>, moved: List<String>, target: String): List<String>? {
    if (target in moved || target !in shown) return null
    val movedHere = moved.filter { it in shown }.ifEmpty { return null }
    val below = dropsBelow(shown, movedHere, target)
    val rest = shown.filterNot { it in movedHere }.toMutableList()
    val at = rest.indexOf(target) + if (below) 1 else 0
    rest.addAll(at, movedHere)
    return rest
}

// Whether a drop on `target` lands below it: when the playlists dragged
// were above it.
fun dropsBelow(shown: List<String>, moved: List<String>, target: String): Boolean {
    val from = moved.minOfOrNull { shown.indexOf(it).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE } ?: return false
    return from < shown.indexOf(target)
}

// The sort button on the sidebar's Playlists header, beside Octo's "+",
// the same size (`size`) and look. `shown`: the playlist ids in the order the
// sidebar shows them, for "Save as custom order".
@Composable
fun PlaylistSortButton(app: AppState, size: Dp, shown: List<String>) {
    val pointer = LocalPointer.current
    val choice = Ter0Settings.playlistSort
    val tip = when (choice.order) {
        PlaylistOrder.Server -> "Sort playlists"
        PlaylistOrder.Custom -> "Sorted by your own order"
        else -> "Sorted by ${choice.order.label.lowercase()}, ${directionLabel(choice.order, choice.reversed).lowercase()}"
    }
    IconAction(
        OctoIcons.Sort,
        tip,
        { showPlaylistSortMenu(app, pointer.point, shown) },
        size = size,
        iconSize = IconSize.Table,
        tint = if (choice.order == PlaylistOrder.Server) OctoColors.TextSecondary else OctoColors.Accent,
    )
}

// The sort menu. Clicking the order in use again turns it around; its
// direction shows beside it.
fun showPlaylistSortMenu(app: AppState, at: IntOffset, shown: List<String>) {
    app.popups.showAt(at) { close ->
        val current = Ter0Settings.playlistSort
        MenuTitle("Sort playlists")
        PlaylistOrder.entries.forEach { order ->
            val inUse = current.order == order
            val detail = when {
                order == PlaylistOrder.Custom -> "Drag to arrange"
                inUse -> directionLabel(order, current.reversed)
                else -> null
            }
            MenuRow(
                order.label,
                {
                    val next = if (inUse && order != PlaylistOrder.Custom) current.copy(reversed = !current.reversed) else PlaylistSortChoice(order)
                    Ter0Settings.sortPlaylistsBy(next)
                    if (!inUse || order == PlaylistOrder.Custom) close()
                },
                detail = detail,
                selected = inUse,
            )
        }
        if (current.order != PlaylistOrder.Custom) {
            MenuSeparator()
            MenuRow("Reverse", { Ter0Settings.sortPlaylistsBy(current.copy(reversed = !current.reversed)) }, checked = current.reversed)
            // Short enough for the menu: Custom's own row says "Drag to arrange".
            MenuRow("Save as custom order", { Ter0Settings.keepAsCustom(shown); close() })
        }
        if (Brand.YEAR_FOLDERS) {
            MenuSeparator()
            // "26_04 April Change Up" shows as "April Change Up" in a 2026 folder.
            MenuRow("Monthly playlists by year", { Ter0Settings.yearFolders(!Ter0Settings.yearFolders) }, checked = Ter0Settings.yearFolders)
        }
    }
}

// The drop spot on a playlist row while playlists are dragged: a line in
// the accent where they will land, above or below the row.
fun Modifier.playlistReorderTarget(playlist: Playlist, shown: List<String>, enabled: Boolean): Modifier =
    if (!enabled || !Ter0Settings.arranging) this else playlistDropTarget("order:${playlist.id}", "Move here") { moved ->
        Ter0Settings.dropPlaylists(moved.map { it.id }, playlist.id, Ter0Settings.allShown.ifEmpty { shown })
    }

@Composable
fun BoxScope.PlaylistReorderMark(playlist: Playlist, shown: List<String>) {
    if (!isDropOver("order:${playlist.id}")) return
    val moved = LocalDrag.current.playlists.map { it.id }
    if (playlist.id in moved) return
    // Not arranging, a drop here only moves them to this row's folder: the row lights.
    if (!Ter0Settings.arranging) {
        Box(Modifier.matchParentSize().background(DropLit, Corner.ControlShape))
        return
    }
    val below = dropsBelow(Ter0Settings.allShown.ifEmpty { shown }, moved, playlist.id)
    Box(
        Modifier
            .align(if (below) Alignment.BottomCenter else Alignment.TopCenter)
            .fillMaxWidth()
            .height(2.dp)
            .background(OctoColors.Accent, RoundedCornerShape(1.dp)),
    )
}
