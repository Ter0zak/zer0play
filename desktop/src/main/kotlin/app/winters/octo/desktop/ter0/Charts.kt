package app.winters.octo.desktop.ter0

import app.winters.octo.catalog.SongIdentity
import app.winters.octo.catalog.SongTitle
import app.winters.octo.catalog.searchKey
import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.Song
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.Response

// Keep the profile's rows even when they cannot be played here. An artist, a
// release and a recording have different MusicBrainz IDs.
data class ChartEntry(
    val name: String, val artist: String, val plays: Long, val url: String? = null,
    val mbid: String? = null, val artistIds: List<String> = emptyList(), val releaseId: String? = null,
    val releaseGroupId: String? = null,
)

internal fun String?.identifier() = this?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

internal fun chartArtistNames(index: LibraryIndex): Map<String, String> {
    val repeated = index.artists.groupingBy { searchKey(it.name) }.eachCount()
    return index.artists.associate {
        val suffix = it.musicBrainzId.identifier()?.takeIf { _ -> repeated.getValue(searchKey(it.name)) > 1 }
        it.id to if (suffix == null) it.name else "${it.name} · ${suffix.take(8)}"
    }
}

internal fun chartKey(text: String) = searchKey(SongIdentity.fold(text))

private val albumSuffix = Regex(
    """(?:\s+-\s+(?:(?:the )?\d+(?:st|nd|rd|th) (?:mini |full |studio )?album|(?:special )?digital single|deluxe(?: edition)?)|\s*[\[(]deluxe(?:\s+[^)\]]+)?[)\]])$""",
)
private val remasterSuffix = Regex(
    """(?:\s+-\s+|\s*[\[(])(?:(?:\d{4}\s+)?remaster(?:ed)?(?:\s+(?:in\s+)?\d{4})?)(?:\s*[)\]])?$""",
    RegexOption.IGNORE_CASE,
)

private fun albumTitleKey(title: String): String {
    var key = chartKey(title)
    var next = key.replace(albumSuffix, "").trimEnd()
    while (next.isNotBlank() && next != key) {
        key = next
        next = key.replace(albumSuffix, "").trimEnd()
    }
    return key
}

private fun withoutRemaster(title: String): String = SongIdentity.fold(title).replace(remasterSuffix, "").trimEnd()
private val languageVersion = Regex(
    """[ (\[](japanese|korean|english|chinese|mandarin|thai|spanish|french)\s+(?:version|ver\.?)\s*[)\]]?$""",
    RegexOption.IGNORE_CASE,
)

private fun recordingVersions(title: SongTitle): Set<String> {
    val versions = SongIdentity.distinctVersions(title)
    val language = languageVersion.find(SongIdentity.fold(title.raw))?.groupValues?.get(1)?.lowercase()
    return if (language == null) versions else (versions - "version") + language
}

private fun recordingVersions(title: String) = recordingVersions(SongIdentity.parseTitle(title))

internal class ChartLibrary(index: LibraryIndex) {
    val averageDurationMs by lazy {
        val seconds = index.songs.asSequence().map { it.duration }.filter { it > 0 }.average()
        ((seconds.takeIf { it.isFinite() } ?: 210.0) * 1000).toLong()
    }

    private val artists = index.artists.associateBy { it.id }
    private val artistsById = index.artists.groupBy { it.musicBrainzId.identifier() }
    private val artistsByName = index.artists.groupBy { chartKey(it.name) }
    private val albumsById = index.albums.groupBy { it.musicBrainzId.identifier() }
    private val albumsByGroup = index.albums.filter { it.musicBrainzReleaseGroupId.identifier() != null }
        .groupBy { it.musicBrainzReleaseGroupId.identifier() }
    private val albumsByTitleKey by lazy { index.albums.groupBy { albumTitleKey(it.name) } }
    private val albumsByName = index.albums.groupBy { chartKey(it.name) }
    private val releases = index.albums.associate { it.id to it.musicBrainzId.identifier() }
    private val songsById = index.songs.groupBy { it.musicBrainzId.identifier() }
    private val songsByTitle = index.songs.groupBy { chartKey(it.title) }
    private val songsByTitleAlias by lazy {
        val byName = HashMap<String, MutableList<Song>>()
        for (song in index.songs) {
            for (key in recordingNames(song.title)) byName.getOrPut(key, ::ArrayList).add(song)
        }
        byName
    }

    private fun recordingNames(raw: String): Set<String> {
        val title = withoutRemaster(raw)
        val exact = SongIdentity.key(title)
        if (title.none { it == '(' || it == '[' || it == '（' || it == '［' }) return setOf(exact)
        val parsed = SongIdentity.parseTitle(title)
        return if (recordingVersions(parsed).isEmpty() && parsed.extras.size == 1) {
            setOf(exact, parsed.key, parsed.extras.single()).filterTo(HashSet()) { it.isNotBlank() }
        } else setOf(exact)
    }

    private fun namedArtists(name: String, lastFm: Boolean): List<Artist> {
        val matches = artistsByName[name].orEmpty()
        // Search also excludes composer-only credits. A duplicate credit alone
        // should not make an otherwise unique performer ambiguous on Last.fm.
        return if (lastFm && matches.size > 1) matches.filter(::performs) else matches
    }

    fun artist(e: ChartEntry, lastFm: Boolean = false): Artist? {
        val id = e.mbid.identifier()
        if (id != null) artistsById[id]?.firstOrNull()?.let { return it }
        return namedArtists(chartKey(e.name), lastFm).singleOrNull()?.takeIf { id == null || it.musicBrainzId.identifier() == null }
    }

    private fun agrees(e: ChartEntry, credit: String?, ids: List<String>, names: List<String>, lastFm: Boolean): Boolean {
        val known = ids.distinct().mapNotNull { artists[it]?.musicBrainzId.identifier() }
        if (known.isNotEmpty() && e.artistIds.isNotEmpty()) return e.artistIds.any { it.identifier() in known }
        val name = chartKey(e.artist)
        if (name.isBlank() || namedArtists(name, lastFm).size > 1) return false
        return chartKey(credit.orEmpty()) == name || names.any { chartKey(it) == name }
    }

    fun song(e: ChartEntry, lastFm: Boolean = false): Song? {
        val id = e.mbid.identifier()
        val release = e.releaseId.identifier()
        val exact = id?.let(songsById::get)
        if (!exact.isNullOrEmpty()) return exact.firstOrNull { release != null && releases[it.albumId] == release } ?: exact.first()
        val candidates = songsByTitle[chartKey(e.name)].orEmpty().filter { song ->
            (id == null || song.musicBrainzId.identifier() == null) &&
                agrees(e, song.artist, listOfNotNull(song.artistId) + song.artists.map { it.id },
                    song.artists.map { it.name } + listOfNotNull(song.displayArtist), lastFm)
        }
        return candidates.firstOrNull { release != null && releases[it.albumId] == release }
            ?: candidates.takeIf { rows -> rows.mapNotNull { it.musicBrainzId.identifier() }.distinct().size <= 1 }?.firstOrNull()
    }

    private fun listenBrainzCreditAgrees(e: ChartEntry, credit: String?, ids: List<String>, names: List<String>): Boolean {
        if (agrees(e, credit, ids, names, lastFm = true)) return true
        val known = ids.mapNotNull { artists[it]?.musicBrainzId.identifier() }.toSet()
        if (known.isNotEmpty() && e.artistIds.isNotEmpty()) return false
        val name = chartKey(e.artist)
        return name.isNotBlank() && namedArtists(name, true).size <= 1 &&
            SongIdentity.artistsAgree(e.artist, credit, names)
    }

    fun listenBrainzSong(e: ChartEntry): Song? {
        val release = e.releaseId.identifier()
        val versions = recordingVersions(e.name)
        val recordings = e.mbid.identifier()?.let(songsById::get).orEmpty().filter {
            recordingVersions(it.title) == versions
        }
        recordings.firstOrNull { release != null && releases[it.albumId] == release }?.let { return it }
        recordings.firstOrNull()?.let { return it }

        val titleKey = SongIdentity.key(withoutRemaster(e.name))
        val namesakes = recordingNames(e.name)
        val candidates = namesakes.flatMap { songsByTitleAlias[it].orEmpty() }.distinctBy { it.id }
            .filter { song ->
                val ids = listOfNotNull(song.artistId) + song.artists.map { it.id }
                val names = song.artists.map { it.name } + listOfNotNull(song.displayArtist)
                (SongIdentity.key(withoutRemaster(song.title)) in namesakes || titleKey in recordingNames(song.title)) &&
                    listenBrainzCreditAgrees(e, song.artist, ids, names) &&
                    recordingVersions(song.title) == versions
            }
        val onRelease = candidates.filter { release != null && releases[it.albumId] == release }
        return onRelease.singleOrNull() ?: candidates.singleOrNull()
    }

    fun observedReleaseGroups(entries: List<ChartEntry>): Map<String, List<Album>> =
        entries.mapNotNull { entry ->
            val group = entry.releaseGroupId.identifier() ?: return@mapNotNull null
            val release = entry.mbid.identifier()?.let(albumsById::get).orEmpty()
                .singleOrNull { albumTitleKey(it.name) == albumTitleKey(entry.name) } ?: return@mapNotNull null
            if (release.musicBrainzReleaseGroupId.identifier()?.let { it != group } == true) return@mapNotNull null
            group to release
        }.groupBy({ it.first }, { it.second })

    fun listenBrainzAlbum(e: ChartEntry, observedGroups: Map<String, List<Album>> = emptyMap()): Album? {
        val title = albumTitleKey(e.name)
        val releases = e.mbid.identifier()?.let(albumsById::get).orEmpty()
        releases.firstOrNull { albumTitleKey(it.name) == title }?.let { return it }
        val groupId = e.releaseGroupId.identifier()
        if (groupId != null) {
            val group = (albumsByGroup[groupId].orEmpty() + observedGroups[groupId].orEmpty()).distinctBy { it.id }
            group.singleOrNull()?.let { return it }
            group.singleOrNull { chartKey(it.name) == chartKey(e.name) }?.let { return it }
        }
        val candidates = albumsByTitleKey[title].orEmpty().filter { album ->
            val localGroup = album.musicBrainzReleaseGroupId.identifier()
            (groupId == null || localGroup == null || localGroup == groupId) &&
                listenBrainzCreditAgrees(e, album.artist, listOfNotNull(album.artistId) + album.artists.map { it.id },
                    album.artists.map { it.name } + listOfNotNull(album.displayArtist))
        }
        return candidates.singleOrNull { chartKey(it.name) == chartKey(e.name) }
            ?: candidates.singleOrNull()
            ?: releases.singleOrNull()?.takeIf { e.artist.isBlank() && groupId == null }
    }

    fun album(e: ChartEntry, lastFm: Boolean = false): Album? {
        val id = e.mbid.identifier()
        if (id != null) albumsById[id]?.firstOrNull()?.let { return it }
        return albumsByName[chartKey(e.name)]?.filter { album ->
            (id == null || album.musicBrainzId.identifier() == null) &&
                agrees(e, album.artist, listOfNotNull(album.artistId) + album.artists.map { it.id },
                    album.artists.map { it.name } + listOfNotNull(album.displayArtist), lastFm)
        }?.singleOrNull()
    }
}

internal fun chartView(
    artists: List<ChartEntry>, albums: List<ChartEntry>, tracks: List<ChartEntry>, plays: Long,
    songCount: Long?, artistCount: Long?, index: LibraryIndex, count: Int = 50, lastFm: Boolean = false,
): StatsView {
    val library = index.chartLibrary
    val observedGroups = if (lastFm) emptyMap() else library.observedReleaseGroups(albums)
    val occurrences = mutableMapOf<String, Int>()
    val repeated = artists.groupingBy { chartKey(it.name) }.eachCount()
    // Last.fm can report different IDs for the same named release or credit.
    // Retry with names only when the normal lookup failed. Keep namesakes separate.
    fun <T> match(entry: ChartEntry, lookup: (ChartEntry, Boolean) -> T?): T? {
        lookup(entry, lastFm)?.let { return it }
        if (!lastFm || (entry.mbid == null && entry.artistIds.isEmpty())) return null
        val artist = entry.artist.ifBlank { entry.name }
        if ((repeated[chartKey(artist)] ?: 0) > 1) return null
        if (entry.mbid != null && entry.artistIds.isNotEmpty()) {
            lookup(entry.copy(mbid = null), true)?.let { return it }
        }
        return lookup(entry.copy(mbid = null, artistIds = emptyList()), true)
    }
    fun ChartEntry.label(here: Boolean, credit: String? = artist) =
        listOfNotNull(credit?.takeIf { it.isNotBlank() }, if (this.plays == 1L) "1 play" else "%,d plays".format(this.plays),
            if (here) null else "Outside library").joinToString(" · ")
    return StatsView(
        plays, plays * library.averageDurationMs, (songCount ?: tracks.size.toLong()).toInt(), (artistCount ?: artists.size.toLong()).toInt(),
        topArtists = artists.take(count).map { e ->
            val here = match(e, library::artist)
            val occurrence = occurrences.merge(chartKey(e.name), 1, Int::plus) ?: 1
            val suffix = if (occurrence == 1) "" else " ($occurrence)"
            StatItem(e.name + suffix, e.label(here != null), here?.coverArt, e.plays,
                open = here?.let { Page.Artist(it.id, it.name) }, url = e.url.takeIf { here == null }, mbid = e.mbid)
        },
        topAlbums = albums.take(count).map { e ->
            val here = if (lastFm) match(e, library::album) else library.listenBrainzAlbum(e, observedGroups)
            StatItem(e.name, e.label(here != null), here?.coverArt, e.plays,
                open = here?.let { Page.Album(it.id) }, url = e.url.takeIf { here == null }, mbid = e.mbid)
        },
        topSongs = tracks.take(count).map { e ->
            val here = if (lastFm) match(e, library::song) else library.listenBrainzSong(e)
            StatItem(e.name, e.label(here != null), here?.coverArt, e.plays,
                song = here, url = e.url.takeIf { here == null }, mbid = e.mbid)
        },
    )
}

// Space request starts even when Home and Stats are reading the same service.
// ListenBrainz can also ask the client to wait for its next rate window.
internal class RequestPace(private val intervalMs: Long) {
    private val lock = Mutex()
    private var next = 0L
    private fun now() = System.nanoTime() / 1_000_000
    suspend fun waitTurn() {
        while (true) {
            val remaining = lock.withLock {
                val time = now()
                if (time >= next) {
                    next = time + intervalMs
                    return
                }
                next - time
            }
            delay(remaining)
        }
    }

    suspend fun observe(response: Response) {
        if (response.code != 429 && response.header("X-RateLimit-Remaining") != "0") return
        val seconds = response.header("X-RateLimit-Reset-In")?.toLongOrNull() ?: response.header("Retry-After")?.toLongOrNull() ?: 60
        lock.withLock { next = maxOf(next, now() + seconds.coerceIn(1, 3600) * 1000) }
    }
}

// Bounded to one library and a dozen visits. No personal data written to disk.
internal class ChartCache {
    private class Saved(val time: Long, val view: StatsView)
    private var history = ReviewHistory()
    private val views = LinkedHashMap<Pair<StatsSource, StatsRange?>, Saved>()
    private var library: LibraryIndex? = null
    private var profile: List<String> = emptyList()

    fun clear() {
        library = null
        profile = emptyList()
        views.clear()
        history = ReviewHistory()
    }

    suspend fun review(
        index: LibraryIndex,
        source: StatsSource,
        user: List<String>,
        range: StatsRange?,
        forceRefresh: Boolean = false,
        load: suspend (ReviewHistory) -> StatsView,
    ): StatsView {
        val account = user + ZoneId.systemDefault().id
        if (library !== index || profile != account) {
            clear()
            library = index
            profile = account
        }
        val key = source to range
        if (forceRefresh) {
            if (source == StatsSource.ListenBrainz) {
                views.remove(key)
                if (range != null) {
                    val today = LocalDate.now()
                    val start = if (range.end > today) maxOf(range.start, today.minusDays(1)) else range.start
                    history.brainz.invalidate(start, range.end)
                    views.keys.removeAll { (service, dates) ->
                        service == source && dates != null && dates.start < range.end && dates.end > start
                    }
                }
            } else views.remove(key)
        }
        val lifetime = if (range != null && range.end <= LocalDate.now()) 86_400_000L else 300_000L
        views[key]?.let { if (System.currentTimeMillis() - it.time < lifetime) return it.view }
        val active = history
        val view = load(active)
        val empty = view.plays == 0L && view.topArtists.isEmpty() && view.topAlbums.isEmpty() && view.topSongs.isEmpty()
        if (!empty && !view.chartsPending && history === active && library === index && profile == account) {
            views[key] = Saved(System.currentTimeMillis(), view)
            if (views.size > 12) views.remove(views.keys.first())
        }
        return view
    }
}
