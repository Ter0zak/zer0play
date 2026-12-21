package app.winters.octo.desktop.pages

import app.winters.octo.desktop.ter0.FanCard
import app.winters.octo.desktop.ter0.EditableArtistPicture
import app.winters.octo.desktop.ter0.fanRecommendations
import app.winters.octo.desktop.ter0.AlbumDates
import app.winters.octo.desktop.ter0.ArtistCommunity
import app.winters.octo.desktop.ter0.ArtistMetadata
import app.winters.octo.desktop.ter0.ChartEntry
import app.winters.octo.desktop.ter0.artistMbid
import app.winters.octo.desktop.ter0.rememberCoverTint
import app.winters.octo.desktop.ter0.AudioMuseMixButton
import app.winters.octo.desktop.ter0.RatingStars
import app.winters.octo.desktop.ter0.Sonic
import app.winters.octo.desktop.ter0.artistSonicSeed
import app.winters.octo.desktop.ter0.sonicMix
import app.winters.octo.desktop.ter0.PopularMix
import app.winters.octo.desktop.ter0.artistLinks
import app.winters.octo.desktop.ter0.ArtistLinks
import app.winters.octo.desktop.ter0.popularSongs
import app.winters.octo.desktop.ter0.PopularTitle
import app.winters.octo.desktop.ter0.ArtistShapes
import app.winters.octo.desktop.ter0.togglesReleases
import app.winters.octo.desktop.ter0.condenseShelves
import app.winters.octo.desktop.ter0.Ter0Settings
import app.winters.octo.desktop.ter0.Brand
import app.winters.octo.design.LocalReduceMotion
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import app.winters.octo.design.ControlHeight
import app.winters.octo.design.DesktopType
import app.winters.octo.design.FrameSize
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OctoIcons
import app.winters.octo.design.PageSize
import app.winters.octo.design.PageType
import app.winters.octo.design.Space
import app.winters.octo.design.TextAction
import app.winters.octo.design.Txt
import app.winters.octo.design.artworkRim
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.artistRatingOf
import app.winters.octo.desktop.artistSongs
import app.winters.octo.desktop.setArtistRating
import app.winters.octo.desktop.library.LocalCovers
import app.winters.octo.desktop.library.SongColumn
import app.winters.octo.desktop.library.appearsOn
import app.winters.octo.desktop.library.isFiledUnder
import app.winters.octo.desktop.library.creditsArtist
import app.winters.octo.covers.coverBucket
import app.winters.octo.desktop.library.coverRequest
import app.winters.octo.desktop.library.librarySongs
import app.winters.octo.desktop.library.monogramOf
import app.winters.octo.desktop.library.artistPlayAlbums
import app.winters.octo.desktop.library.artistShelves
import app.winters.octo.desktop.library.librarySongsOfArtist
import app.winters.octo.desktop.library.shelfAlbumsOf
import app.winters.octo.desktop.library.sortAlbums
import app.winters.octo.desktop.nav.Page
import app.winters.octo.desktop.nav.Visit
import app.winters.octo.desktop.server.Connection
import app.winters.octo.desktop.server.userMessage
import app.winters.octo.desktop.startArtistRadio
import app.winters.octo.radio.discoveryQuickStartPercent
import app.winters.octo.desktop.ui.ArtistMenu
import app.winters.octo.desktop.ui.Load
import app.winters.octo.desktop.ui.LoadingLine
import app.winters.octo.desktop.ui.LocalPointer
import app.winters.octo.desktop.ui.PageSide
import app.winters.octo.desktop.ui.SongTable
import app.winters.octo.desktop.ui.onRightClick
import app.winters.octo.desktop.ui.rememberListState
import app.winters.octo.desktop.ui.rememberLoad
import app.winters.octo.desktop.ui.rememberOutside
import app.winters.octo.desktop.ui.rowHeightFor
import app.winters.octo.desktop.ui.show
import app.winters.octo.discovery.cleanBiography
import app.winters.octo.sort.SortList
import app.winters.octo.desktop.ter0.ArtistSongHeading
import app.winters.octo.desktop.ter0.artistSongOrder
import app.winters.octo.desktop.ter0.rememberArtistSongs
import app.winters.octo.query.QuerySort
import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.SubsonicException
import coil3.compose.AsyncImage
import coil3.compose.LocalPlatformContext
import coil3.request.ImageRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

// What an artist page shows, as the server answers for them: their own
// albums newest first, their most played songs, artists like them, their
// picture (the server's own, or one it found online) and biography.
class ArtistView(
    val name: String,
    val coverArt: String?,
    val albums: List<Album>,
    val top: List<Song>,
    val similar: List<Artist>,
    val picture: String?,
    val about: String?,
    // ter0music: where to read more (ArtistExtras.kt).
    val lastFm: String? = null,
    val musicBrainz: String? = null,
    val userRating: Int? = null,
)

// How many top songs show before "Show all".
private const val TOP_SHOWN = 5

// An artist: their picture (or their first letter), Play (every song, album
// by album), Shuffle, the heart, Start radio and More; their biography; top
// songs; their releases on shelves by kind (Albums, Singles and EPs,
// Compilations, Live, Appears on) when the server says, else one Albums
// shelf; artists like them; and every song as a table at the foot, read
// once it is scrolled to.
@Composable
fun ArtistPage(app: AppState, visit: Visit, id: String, name: String) {
    val connection = app.connection ?: return
    val loaded = rememberLoad(connection, id) { loadArtist(connection, id) }
    val list = rememberListState(app.navigator, visit)
    loaded.show(Modifier.padding(horizontal = PageSide)) { artist -> ArtistBody(app, visit, id, name, artist, list) }
}

private data class ArtistExtras(
    val top: List<Song> = emptyList(),
    val similar: List<Artist> = emptyList(),
    val picture: String? = null,
    val about: String? = null,
    val lastFm: String? = null,
    val musicBrainz: String? = null,
)

private object ArtistExtrasCache {
    private const val MAX_ENTRIES = 100
    private val entries = object : LinkedHashMap<Pair<String, String>, ArtistExtras>(MAX_ENTRIES + 1, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Pair<String, String>, ArtistExtras>?): Boolean =
            size > MAX_ENTRIES
    }

    @Synchronized
    fun get(serverKey: String, artistId: String): ArtistExtras? = entries[serverKey to artistId]

    @Synchronized
    fun remove(serverKey: String, artistId: String) {
        entries.remove(serverKey to artistId)
    }

    @Synchronized
    fun put(serverKey: String, artistId: String, extras: ArtistExtras) {
        entries[serverKey to artistId] = extras
    }
}

private suspend fun loadArtist(connection: Connection, id: String): ArtistView {
    val artist = connection.client.artist(id)
    return ArtistView(
        name = artist.name,
        coverArt = artist.coverArt,
        albums = artist.album.filter { it.isFiledUnder(id) },
        musicBrainz = artist.musicBrainzId,
        top = emptyList(),
        similar = emptyList(),
        picture = null,
        about = null,
        userRating = artist.userRating,
    )
}

@Composable
private fun ArtistBody(app: AppState, visit: Visit, id: String, fallbackName: String, artist: ArtistView, list: androidx.compose.foundation.lazy.LazyListState) {
    val name = artist.name.ifEmpty { fallbackName }
    val index = rememberIndex(app)
    val connection = app.connection
    val serverKey = connection?.client?.primaryUrl?.toString().orEmpty()
    val extras by produceState(ArtistExtrasCache.get(serverKey, id) ?: ArtistExtras(), connection, id, name) {
        if (connection == null) return@produceState
        ArtistExtrasCache.get(serverKey, id)?.let {
            value = it
            return@produceState
        }
        val byId = connection.supports("topSongsByArtistId")
        val loaded = withContext(Dispatchers.IO) {
            coroutineScope {
                val info = async {
                    withTimeoutOrNull(8_000) { runCatching { connection.client.artistInfo(id, similar = 12) }.getOrNull() }
                }
                val topSongs = async {
                    withTimeoutOrNull(8_000) {
                        runCatching { connection.client.topSongs(name, 10, if (byId) id else null) }.getOrElse { emptyList() }
                    } ?: emptyList()
                }
                val found = info.await()
                ArtistExtras(
                    top = topSongs.await(),
                    similar = found?.similarArtist.orEmpty().filter { it.id.isNotEmpty() },
                    picture = found?.largeImageUrl?.takeIf(String::isNotBlank),
                    about = found?.biography?.let(::cleanBiography),
                    lastFm = found?.lastFmUrl,
                    musicBrainz = found?.musicBrainzId,
                )
            }
        }
        ArtistExtrasCache.put(serverKey, id, loaded)
        value = loaded
    }
    // Top songs found online are left out with "Library songs only" on.
    val settings by app.settings.state.collectAsState()
    val topOutside = rememberOutside(app, extras.top)
    val top = remember(extras.top, topOutside, settings.libraryOnly) { librarySongs(extras.top, topOutside, settings.libraryOnly) }
    val dates = AlbumDates.dates
    val albums = remember(artist.albums, dates) { sortAlbums(artist.albums, SortList.ArtistAlbums.default) }
    val own = remember(artist) { artist.albums.mapTo(HashSet()) { it.id } }
    // What the page counts and plays (the library's albums, or an online
    // artist's), and what its shelves show (outside albums marked).
    // The library decides whether it knows the artist, not the albums' marks.
    val hasCredits by produceState(false, index, id) {
        value = withContext(Dispatchers.Default) { index?.songs?.any { it.creditsArtist(id) } == true }
    }
    val known = index?.hasArtist(id) == true || hasCredits
    val playAlbums = remember(albums, settings.libraryOnly, known) { artistPlayAlbums(albums, settings.libraryOnly, known) }
    val shelfAlbums = remember(albums, settings.libraryOnly) { shelfAlbumsOf(albums, settings.libraryOnly) }
    // Albums by others they are on, from the library's songs, worked out
    // away from the window's thread.
    val appears by produceState(emptyList<Album>(), index, id, own, dates) {
        value = index?.let { withContext(Dispatchers.Default) { appearsOn(it, id, own) } }.orEmpty()
    }
    val condensed = Brand.CONDENSE_RELEASES && Ter0Settings.condenseReleases
    val groups = remember(shelfAlbums, appears, known, condensed) { artistShelves(shelfAlbums, appears, own, known).let { if (condensed) condenseShelves(it) else it } }
    val scope = rememberCoroutineScope()
    val ownSongs by produceState(emptyList<Song>(), index, id, playAlbums, dates) {
        value = index?.let { withContext(Dispatchers.Default) { librarySongsOfArtist(it, id, playAlbums) } }.orEmpty()
    }
    val personalSongs = remember(ownSongs, id, name) {
        ownSongs.filter { song ->
            song.creditsArtist(id) ||
                (song.artistId.isNullOrBlank() && song.artists.none { it.id.isNotBlank() } &&
                    (song.artist.isNullOrBlank() || song.artist.equals(name, ignoreCase = true)))
        }
    }
    val hasAllSongs = playAlbums.isNotEmpty() || ownSongs.isNotEmpty()
    val communityEnabled = Brand.ARTIST_EXTRAS && Ter0Settings.artistCommunity
    val mbid = artist.musicBrainz.artistMbid() ?: index?.artists?.firstOrNull { it.id == id }?.musicBrainzId.artistMbid()
    val choice = Ter0Settings.popularMix
    val mix = if (!communityEnabled && choice == PopularMix.ListenBrainz) PopularMix.Mixed else choice
    val communitySelected = mix == PopularMix.ListenBrainz
    var rankingAttempt by remember(mbid, communityEnabled) { mutableStateOf(0) }
    var rankingFailed by remember(mbid, communityEnabled) { mutableStateOf(false) }
    var community by remember(mbid, communityEnabled) { mutableStateOf<List<ChartEntry>?>(null) }
    var metadata by remember(mbid, communityEnabled) { mutableStateOf<ArtistMetadata?>(null) }
    LaunchedEffect(mbid, communityEnabled) {
        if (communityEnabled && mbid != null) metadata = ArtistCommunity.metadata(mbid)
    }
    LaunchedEffect(mbid, communitySelected, rankingAttempt) {
        if (communitySelected && mbid != null && community == null) {
            rankingFailed = false
            community = ArtistCommunity.recordings(mbid, name)
            rankingFailed = community == null
        }
    }
    val communityRows by produceState(emptyList<Pair<ChartEntry, Song?>>(), community, index) {
        value = withContext(Dispatchers.Default) {
            community.orEmpty().map { entry -> entry to index?.chartLibrary?.listenBrainzSong(entry) }
        }
    }
    val shownCommunity = if (settings.libraryOnly) communityRows.filter { it.second != null } else communityRows
    val popular = when {
        communitySelected -> shownCommunity.mapNotNull { it.second }.distinctBy { it.id }
        Brand.ARTIST_EXTRAS -> remember(top, personalSongs, mix) { popularSongs(mix, top, personalSongs) }
        else -> top
    }
    val aboutAtFoot = Brand.ARTIST_EXTRAS
    val similar by produceState(emptyList<Pair<Artist, Boolean>>(), index, extras.similar, id, name, mbid) {
        value = withContext(Dispatchers.Default) {
            if (!Brand.ARTIST_EXTRAS) return@withContext extras.similar.map { it to true }
            val local = index?.artists.orEmpty().associateByTo(linkedMapOf()) { it.id }
            if (extras.similar.isNotEmpty()) {
                index?.songs?.forEach { song ->
                    val performer = song.artist
                    val performerId = song.artistId
                    if (!performer.isNullOrBlank() && !performerId.isNullOrBlank()) {
                        local.putIfAbsent(performerId, Artist(performerId, performer))
                    }
                    song.artists.forEach { ref ->
                        if (ref.id.isNotBlank() && ref.name.isNotBlank()) local.putIfAbsent(ref.id, Artist(ref.id, ref.name))
                    }
                }
            }
            fanRecommendations(Artist(id, name, musicBrainzId = mbid), extras.similar, local.values.toList())
        }
    }
    val similarTitle = if (Brand.ARTIST_EXTRAS) "Fans also like" else "Similar artists"
    // ter0music: room for 8 before "Show all".
    val topShown = if (Brand.ARTIST_EXTRAS) 8 else TOP_SHOWN
    // Every song, read once the foot of the page is reached: from the
    // library when it has been read, else album by album from the server.
    val showPopular = popular.isNotEmpty() || (Brand.ARTIST_EXTRAS && (top.isNotEmpty() || ownSongs.isNotEmpty() || communityEnabled))
    var all by remember(connection, id, playAlbums) { mutableStateOf<Load<List<Song>>?>(null) }
    suspend fun everySong(): List<Song> = if (ownSongs.isNotEmpty()) ownSongs else when (val ready = all) {
        is Load.Ready -> ready.data
        else -> app.artistSongs(id)
    }
    fun readAll() {
        if (all is Load.Loading || all is Load.Ready) return
        all = Load.Loading
        scope.launch {
            all = try {
                Load.Ready(everySong())
            } catch (e: SubsonicException) {
                Load.Failed(e.userMessage())
            }
        }
    }
    val ranked = if (Brand.ARTIST_EXTRAS) popular else emptyList()
    fun playAll(shuffle: Boolean) {
        if (!shuffle && ranked.isNotEmpty()) {
            app.play(ranked)
            return
        }
        scope.launch {
            val songs = try {
                if (hasAllSongs) everySong() else ranked
            } catch (e: SubsonicException) {
                emptyList()
            }
            if (songs.isEmpty()) app.notice = "Couldn't find songs by $name" else app.play(songs, shuffle = shuffle)
        }
    }
    var topAll by remember(id) { mutableStateOf(false) }
    var similarAll by remember(id) { mutableStateOf(false) }
    var playlistsAll by remember(id) { mutableStateOf(false) }
    val featuringPlaylists by remember(app, id) {
        derivedStateOf {
            app.playlists.filter { !it.octoImport && app.playlistFeaturesArtist(it.id, id) }
        }
    }
    val spots = remember(id) { HashMap<String, Int>() }
    val still = LocalReduceMotion.current
    fun jump(key: String) {
        spots[key]?.let { at -> scope.launch { if (still) list.scrollToItem(at) else list.animateScrollToItem(at) } }
    }
    val original = ownSongs.ifEmpty { (all as? Load.Ready)?.data.orEmpty() }
    val query = app.navigator.filterOf(visit)
    val songs = if (Brand.ARTIST_EXTRAS) rememberArtistSongs(app, original, query) else original
    val songCount = ownSongs.size.takeIf { it > 0 } ?: playAlbums.sumOf { it.songCount }
    BoxWithConstraints {
        val columns = cardColumns(maxWidth)
        val artistColumns = cardColumns(maxWidth, PageSize.ArtistCard)
        // On a wide page the biography sits beside the name; else under the header.
        val besideName = maxWidth >= PageSize.AsideFrom
        SongTable(
            app,
            songs,
            listOf(SongColumn.Number, SongColumn.Title, SongColumn.Album, SongColumn.Year, SongColumn.Plays, SongColumn.Favourite, SongColumn.Length),
            list,
            id = "artist-all",
            order = if (Brand.ARTIST_EXTRAS) artistSongOrder(query) else null,
            onSort = if (Brand.ARTIST_EXTRAS) ({ order ->
                app.navigator.keepFilter(visit, query.copy(sort = QuerySort.of(order)))
            }) else null,
            empty = {
                if (hasAllSongs) when (val state = if (ownSongs.isNotEmpty()) Load.Ready(ownSongs) else all) {
                    is Load.Failed -> NextStep("Couldn't read their songs", state.message, "Try again" to { all = null; readAll() })
                    is Load.Ready -> if (Brand.ARTIST_EXTRAS && query.filters) {
                        NextStep("No matching songs", null, "Clear search" to { app.navigator.keepFilter(visit, query.cleared()) })
                    } else NextStep("No songs by $name", "The server lists no songs on their albums.")
                    else -> {
                        LaunchedEffect(Unit) { readAll() }
                        LoadingLine("Reading their songs")
                    }
                }
            },
        ) {
            val page = PageItems(this, spots)
            val artistStarred = index?.artists?.firstOrNull { it.id == id }?.starred
            page.item("head") {
                var coverArt by remember(connection, id, artist.coverArt) { mutableStateOf(artist.coverArt) }
                var pictureChanged by remember(connection, id) { mutableStateOf(false) }
                EntityHeader(
                    name,
                    picture = { modifier ->
                        EditableArtistPicture(app, id, modifier, onPictureChanged = {
                            val client = connection?.client ?: return@EditableArtistPicture
                            ArtistExtrasCache.remove(serverKey, id)
                            val key = serverKey to id
                            app.artistPictureChanges[key] = (app.artistPictureChanges[key] ?: 0) + 1
                            coverArt = client.artist(id).coverArt
                            pictureChanged = true
                        }, menu = { close ->
                            ArtistMenu(app, id, name, artistStarred, close,
                                popular = ranked, albumTracks = ownSongs.ifEmpty { original }, userRating = artist.userRating)
                        }) { target ->
                            ArtistPicture(name, coverArt, extras.picture.takeUnless { pictureChanged }, target)
                        }
                    },
                    tint = rememberCoverTint(coverArt ?: playAlbums.firstOrNull()?.coverArt),
                    facts = if (playAlbums.isEmpty() && ownSongs.isNotEmpty()) {
                        listOf(Fact(songsLine(ownSongs.size, ownSongs.sumOf { it.duration })))
                    } else artistFacts(albums, settings.libraryOnly, known),
                    control = {
                        JumpLinks(
                            app,
                            buildList {
                                if (showPopular) add((if (Brand.ARTIST_EXTRAS) "Popular" else "Top songs") to { jump("top-title") })
                                // The shelves found online share one link, to the first of them.
                                groups.filterNot { it.outside }.forEach { shelf -> add(shelf.title to { jump("group-${shelf.key}") }) }
                                groups.firstOrNull { it.outside }?.let { first -> add("Not in your library" to { jump("group-${first.key}") }) }
                                if (similar.isNotEmpty()) add(similarTitle to { jump("similar-title") })
                                if (aboutAtFoot && (extras.about != null || metadata != null)) add("About" to { jump("about-title") })
                                if (hasAllSongs) add("All songs" to { jump("all-title") })
                            },
                        )
                    },
                    aside = extras.about?.takeIf { besideName && !aboutAtFoot }?.let { about -> { Biography(about, beside = true) } },
                ) {
                    PlayAndShuffle({ playAll(false) }, { playAll(true) }, enabled = hasAllSongs || ranked.isNotEmpty())
                    val starred = app.isArtistStarred(id, artistStarred)
                    val heartLit = starred && System.getProperty("ter0.upstreamLook") != "true"
                    HeaderIcon(
                        if (starred) OctoIcons.Liked else OctoIcons.Like,
                        if (starred) "Remove from favorites" else "Add to favorites",
                        { app.setArtistStarred(id, !starred) },
                        active = heartLit,
                        tint = if (heartLit) OctoColors.Accent else OctoColors.TextSecondary,
                    )
                    RatingStars(
                        rating = app.artistRatingOf(id, artist.userRating),
                        onRate = { app.setArtistRating(id, it) },
                    )
                    if (Sonic.offered) {
                        val tracks = ownSongs.ifEmpty { original }
                        val seed = remember(ranked, tracks, Ter0Settings.skipTagged) { artistSonicSeed(ranked, tracks) }
                        if (seed != null) AudioMuseMixButton("AudioMuse Mix", { app.sonicMix(seed) })
                    }
                    if (!settings.libraryOnly && app.connection != null && besideName) {
                        TextAction(
                            "Discovery radio",
                            {
                                app.startArtistRadio(
                                    id,
                                    name,
                                    overridePercent = discoveryQuickStartPercent(settings.playback.radioDiscoveryPercent),
                                )
                            },
                            tint = OctoColors.TextSecondary,
                        )
                    }
                    MoreButton(app, "More for this artist") { close ->
                        ArtistMenu(
                            app, id, name, artistStarred, close,
                            popular = ranked, albumTracks = ownSongs.ifEmpty { original },
                            userRating = artist.userRating,
                        )
                    }
                }
            }
            extras.about?.takeIf { !besideName && !aboutAtFoot }?.let { about -> page.item("about") { Biography(about) } }
            if (showPopular) {
                val topCount = if (communitySelected) shownCommunity.size else popular.size
                val action = when {
                    topCount <= topShown -> null
                    topAll -> "Show fewer"
                    else -> "Show all $topCount"
                }
                page.item("top-title") {
                    if (Brand.ARTIST_EXTRAS) {
                        PopularTitle(action, mix, communityEnabled) { topAll = !topAll }
                    } else GroupTitle("Top songs", action = action) { topAll = !topAll }
                }
                page.item("top") {
                    when {
                        communitySelected -> {
                            val message = when {
                                mbid == null -> "This artist has no MusicBrainz ID in the library."
                                rankingFailed -> "Couldn’t load ListenBrainz rankings."
                                community == null -> "Reading ListenBrainz community rankings…"
                                shownCommunity.isEmpty() && settings.libraryOnly && !community.isNullOrEmpty() ->
                                    "None of these ListenBrainz recordings matched your library."
                                shownCommunity.isEmpty() -> "No ListenBrainz community ranking available."
                                else -> null
                            }
                            if (message != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Txt(message, DesktopType.body, OctoColors.TextMuted)
                                    if (rankingFailed) TextAction("Retry", { rankingAttempt++ })
                                }
                            } else {
                                CommunitySongs(app, if (topAll) shownCommunity else shownCommunity.take(topShown))
                            }
                        }
                        popular.isEmpty() -> {
                            val message = if (mix == PopularMix.Community) "Last.fm has no ranking for them." else "Nothing of theirs played here yet."
                            Txt(message, DesktopType.body, OctoColors.TextMuted, Modifier.padding(bottom = Space.L))
                        }
                        else -> TopSongs(app, if (topAll) popular else popular.take(topShown))
                    }
                }
            }
            if (groups.isEmpty() && !hasAllSongs) {
                page.item("no-albums") {
                    NextStep(
                        "No albums by $name on this server",
                        "Their songs may be on albums filed under another artist.",
                        "Search for $name" to {
                            app.navigator.go(Page.Search)
                            app.search?.type(name)
                        },
                    )
                }
            }
            groups.forEach { shelf ->
                page.item("group-${shelf.key}") {
                    // ter0music: one Releases shelf, or Octo's by kind.
                    if (Brand.CONDENSE_RELEASES && togglesReleases(groups, shelf)) {
                        GroupTitle(shelf.title, shelf.albums.size, if (condensed) "Split by type" else "Combine") { Ter0Settings.condenseReleases(!condensed) }
                    } else {
                        GroupTitle(shelf.title, shelf.albums.size)
                    }
                }
                page.cards("group-${shelf.key}-cards", shelf.albums, columns) { AlbumCard(app, it, outside = it.isExternal) }
            }
            if (featuringPlaylists.isNotEmpty()) {
                page.item("featuring-playlists-title") {
                    val action = when {
                        featuringPlaylists.size <= columns -> null
                        playlistsAll -> "Show fewer"
                        else -> "Show all ${featuringPlaylists.size}"
                    }
                    GroupTitle("Playlists featuring this artist", action = action) { playlistsAll = !playlistsAll }
                }
                val shown = if (playlistsAll) featuringPlaylists else featuringPlaylists.take(columns)
                page.cards("featuring-playlists", shown, columns) { PlaylistCard(app, it) }
            }
            if (similar.isNotEmpty()) {
                page.item("similar-title") {
                    GroupTitle(
                        similarTitle,
                        action = when {
                            similar.size <= artistColumns -> null
                            similarAll -> "Show fewer"
                            else -> "Show all ${similar.size}"
                        },
                    ) { similarAll = !similarAll }
                }
                // ter0music: the ones not in the library dimmed (ter0/ArtistExtras.kt).
                page.cards("similar", if (similarAll) similar else similar.take(artistColumns), artistColumns) { (artist, inLibrary) ->
                    if (Brand.ARTIST_EXTRAS) FanCard(app, artist, inLibrary) else ArtistCard(app, artist)
                }
            }
            val aboutText = extras.about
            val details = metadata
            val links = artistLinks(name, extras.lastFm, mbid ?: extras.musicBrainz)
            if (aboutAtFoot && (aboutText != null || details != null)) {
                page.item("about-title") { GroupTitle("About") }
                page.item("about") {
                    Column {
                        aboutText?.let { Biography(it) }
                        if (details != null) {
                            val facts = listOfNotNull(details.description) + details.details
                            Txt("MusicBrainz · " + facts.joinToString(" · "), DesktopType.body, OctoColors.TextMuted)
                        }
                        ArtistLinks(app, links)
                    }
                }
            } else if (aboutAtFoot) {
                page.item("about-links") { ArtistLinks(app, links) }
            }
            if (hasAllSongs) page.item("all-title") {
                if (Brand.ARTIST_EXTRAS) {
                    ArtistSongHeading(query, songs.size, if (all is Load.Ready) original.size else songCount) {
                        app.navigator.keepFilter(visit, it)
                    }
                } else GroupTitle("All songs", songs.size.takeIf { it > 0 } ?: songCount.takeIf { it > 0 })
            }
        }
    }
}

// An artist page's header facts: how many albums it counts and plays, and
// their songs and time (see [artistPlayAlbums]). An artist with no album of
// their own counted says nothing of albums.
internal fun artistFacts(albums: List<Album>, libraryOnly: Boolean, known: Boolean = false): List<Fact> {
    val counted = artistPlayAlbums(albums, libraryOnly, known)
    val songCount = counted.sumOf { it.songCount }
    return listOfNotNull(
        counted.size.takeIf { it > 0 }?.let { Fact(if (it == 1) "1 album" else "$it albums") },
        songCount.takeIf { it > 0 }?.let { Fact(songsLine(it, counted.sumOf { album -> album.duration })) },
    )
}

@Composable
private fun CommunitySongs(app: AppState, rows: List<Pair<ChartEntry, Song?>>) {
    val library = rows.mapIndexedNotNull { index, (entry, song) -> song?.let { Triple(index + 1, entry, it) } }
        .distinctBy { it.third.id }
    if (library.isNotEmpty()) {
        val ranks = library.associate { (rank, _, song) -> song.id to rank }
        val listens = library.associate { (_, entry, song) -> song.id to entry.plays }
        TopSongs(app, library.map { it.third }, listens, ranks)
    }
    for ((index, row) in rows.withIndex()) {
        val (entry, song) = row
        if (song != null) continue
        val url = entry.url ?: continue
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f)) {
                TextAction("${index + 1}   ${entry.name}", { app.openUrl(url) })
            }
            Txt("%,d listens · Outside library".format(entry.plays), DesktopType.body, OctoColors.TextMuted)
        }
    }
}

// Their most played songs as a small table of their own, as tall as its
// rows, so the page scrolls past it.
@Composable
private fun TopSongs(
    app: AppState, songs: List<Song>, communityListens: Map<String, Long>? = null, ranks: Map<String, Int> = emptyMap(),
) {
    val settings by app.settings.state.collectAsState()
    val height = ControlHeight.M + FrameSize.Hairline + rowHeightFor(settings.density) * songs.size
    SongTable(
        app,
        songs,
        listOf(SongColumn.Number, SongColumn.Title, SongColumn.Album, SongColumn.Plays, SongColumn.Favourite, SongColumn.Length),
        rememberLazyListState(),
        Modifier.height(height),
        id = "artist",
        number = { index, song -> (ranks[song.id] ?: index + 1).toString() },
        communityListens = communityListens,
        padding = androidx.compose.foundation.layout.PaddingValues(),
    )
}

// The biography, a few lines at first; "Read more" shows the rest. Beside
// the name it is set in the header's quiet type and needs no room under it.
@Composable
private fun Biography(text: String, beside: Boolean = false) {
    var open by remember(text) { mutableStateOf(false) }
    var clipped by remember(text) { mutableStateOf(false) }
    Column(Modifier.widthIn(max = PageSize.Reading).padding(bottom = if (beside) Space.None else Space.S)) {
        androidx.compose.foundation.text.BasicText(
            text,
            style = (if (beside) DesktopType.meta else DesktopType.body).copy(color = OctoColors.TextSecondary),
            maxLines = if (open) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!open) clipped = it.hasVisualOverflow },
        )
        if (clipped || open) {
            // Pulled back by the action's own padding, so its words line up
            // with the text's.
            TextAction(if (open) "Read less" else "Read more", { open = !open }, Modifier.offset(x = -Space.L))
        }
    }
}

// The artist's picture, round: the server's own, or one it found online,
// over their first letter, which shows whenever there is no picture (or
// while it loads), so the page never waits on one.
@Composable
internal fun ArtistPicture(
    name: String, coverArt: String?, url: String?, modifier: Modifier,
    shape: androidx.compose.ui.graphics.Shape = ArtistShapes.header,
    size: androidx.compose.ui.unit.Dp = PageSize.HeaderArt,
) {
    val client = LocalCovers.current
    val context = LocalPlatformContext.current
    Box(modifier.clip(shape).background(OctoColors.BackgroundTertiary), contentAlignment = Alignment.Center) {
        Txt(monogramOf(name), PageType.monogram, OctoColors.TextMuted)
        val px = with(LocalDensity.current) { size.roundToPx() }
        val request = remember(client, coverArt, url, px) {
            when {
                coverArt != null && client != null -> coverRequest(context, client, coverArt, coverBucket(px)).build()
                url != null -> ImageRequest.Builder(context).data(url).build()
                else -> null
            }
        }
        if (request != null) AsyncImage(model = request, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        Box(Modifier.matchParentSize().artworkRim(shape))
    }
}
