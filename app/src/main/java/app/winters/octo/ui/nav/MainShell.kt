package app.winters.octo.ui.nav

import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import app.winters.octo.ui.family.FamilyShellViewModel
import kotlinx.coroutines.delay
import app.winters.octo.ui.signin.SignInShellViewModel
import app.winters.octo.ui.signin.SignInRunning
import app.winters.octo.connection.SignInWords
import app.winters.octo.data.KeptServers
import app.winters.octo.data.SessionState
import app.winters.octo.data.SignInAsk
import app.winters.octo.ui.family.FamilyRequestSheetHost
import app.winters.octo.ui.family.FamilyScreen
import app.winters.octo.subsonic.familyAppLink
import app.winters.octo.subsonic.parseFamilyLink
import app.winters.octo.family.FamilyOpen
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.withFrameNanos
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import app.winters.octo.ambient.AmbientBackdrop
import app.winters.octo.ambient.LocalPageArtworks
import app.winters.octo.ambient.PageArtworks
import app.winters.octo.design.LocalPageSheets
import app.winters.octo.design.OctoColors
import app.winters.octo.design.OverArt
import app.winters.octo.device.DeviceLibrary
import app.winters.octo.playback.PlaybackConnection
import app.winters.octo.player.PlayerOverlay
import app.winters.octo.animated.LocalPlayerCovers
import app.winters.octo.ui.admin.OctoAdminScreen
import app.winters.octo.ui.imports.ImportScreen
import app.winters.octo.ui.imports.ImportShellViewModel
import app.winters.octo.ui.album.AlbumScreen
import app.winters.octo.ui.artist.ArtistScreen
import app.winters.octo.ui.common.ChoiceSheet
import app.winters.octo.ui.common.ChoiceSheetHost
import app.winters.octo.ui.common.Feedback
import app.winters.octo.ui.common.FeedbackHost
import app.winters.octo.ui.common.LocalFeedback
import app.winters.octo.ui.common.LocalChoiceSheet
import app.winters.octo.ui.common.LocalHaze
import app.winters.octo.ui.common.LocalNowPlayingId
import app.winters.octo.ui.common.LocalOpenPage
import app.winters.octo.ui.common.LocalPressSpot
import app.winters.octo.ui.common.OverlayLayer
import app.winters.octo.ui.common.PressSpot
import app.winters.octo.ui.common.pressSpot
import app.winters.octo.ui.common.NowMark
import app.winters.octo.ui.favourites.FavouritesScreen
import app.winters.octo.ui.favourites.openingSegment
import app.winters.octo.ui.folders.FoldersScreen
import app.winters.octo.ui.genre.GenreScreen
import app.winters.octo.ui.genre.GenresScreen
import app.winters.octo.ui.history.HistoryScreen
import app.winters.octo.ui.library.health.HealthCheckScreen
import app.winters.octo.ui.library.health.LibraryHealthScreen
import app.winters.octo.ui.library.health.RecentlyRemovedScreen
import app.winters.octo.ui.home.HomeScreen
import app.winters.octo.ui.library.AlbumsScreen
import app.winters.octo.ui.library.ArtistsScreen
import app.winters.octo.ui.library.LibraryScreen
import app.winters.octo.ui.library.SongsScreen
import app.winters.octo.ui.menu.LocalSongMenu
import app.winters.octo.ui.menu.SongMenuHost
import app.winters.octo.ui.menu.SongMenuState
import app.winters.octo.ui.offline.DownloadsScreen
import app.winters.octo.ui.online.OnlineAlbumScreen
import app.winters.octo.ui.online.OnlineArtistScreen
import app.winters.octo.ui.online.ServerListScreen
import app.winters.octo.ui.playlist.LocalPlaylistSheets
import app.winters.octo.ui.playlist.PlaylistScreen
import app.winters.octo.ui.playlist.PlaylistSheets
import app.winters.octo.ui.playlist.PlaylistSheetsHost
import app.winters.octo.ui.livelists.LiveListEditScreen
import app.winters.octo.ui.livelists.LiveListScreen
import app.winters.octo.ui.playlist.PlaylistsScreen
import app.winters.octo.ui.playlist.PlaylistFolderScreen
import app.winters.octo.ui.search.SearchScreen
import app.winters.octo.ui.search.SearchShellViewModel
import app.winters.octo.ui.server.LocalShareSheet
import app.winters.octo.ui.server.RadioStationsScreen
import app.winters.octo.ui.server.ShareSheetHost
import app.winters.octo.ui.server.ShareSheetState
import app.winters.octo.ui.server.SharesScreen
import app.winters.octo.ui.settings.DisconnectPrompt
import app.winters.octo.ui.settings.DisconnectSheetHost
import app.winters.octo.ui.settings.LocalDisconnectPrompt
import app.winters.octo.ui.settings.SettingsPageScreen
import app.winters.octo.ui.settings.SettingsScreen
import app.winters.octo.ui.signin.SignInScreen
import app.winters.octo.ui.sound.SoundScreen
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import app.winters.octo.design.motionScale
import app.winters.octo.ui.downloads.DownloadsPill

// The whole app: one back stack per tab, the screens, and the floating
// bar over them. A change in openPlayer brings up the full player.
@Composable
fun MainShell(library: DeviceLibrary, playback: PlaybackConnection, feedback: Feedback, openPlayer: Int = 0) {
    val now by playback.now.collectAsStateWithLifecycle()
    val haze = rememberHazeState()
    // What the full player frosts, for the menus that open over it.
    val playerHaze = rememberHazeState()
    // Called once each, always in this order.
    val stacks = listOf(
        rememberNavBackStack(HomeRoute),
        rememberNavBackStack(SearchRoute),
        rememberNavBackStack(LibraryRoute),
        rememberNavBackStack(SettingsRoute),
        rememberNavBackStack(SongsRoute),
        rememberNavBackStack(AlbumsRoute),
        rememberNavBackStack(ArtistsRoute),
        rememberNavBackStack(PlaylistsRoute),
        rememberNavBackStack(AllMixesRoute),
    )
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val stack = stacks[selected]
    val hasTrack = now.trackId != null
    val currentHasTrack by rememberUpdatedState(hasTrack)
    var playerOpen by rememberSaveable { mutableStateOf(false) }
    var returnToPlayerTab by rememberSaveable { mutableIntStateOf(-1) }
    var returnToPlayerDepth by rememberSaveable { mutableIntStateOf(-1) }
    var pendingReturnPopTab by rememberSaveable { mutableIntStateOf(-1) }
    var pendingReturnPopDepth by rememberSaveable { mutableIntStateOf(-1) }
    var playerFadeTransition by rememberSaveable { mutableStateOf(false) }
    var pendingClosePlayerAfterNav by remember { mutableStateOf(false) }
    fun clearReturnToPlayer() {
        returnToPlayerTab = -1
        returnToPlayerDepth = -1
        pendingReturnPopTab = -1
        pendingReturnPopDepth = -1
    }
    fun handleBack(tabIndex: Int, tabStack: NavBackStack<NavKey>) {
        if (!playerOpen && currentHasTrack && returnToPlayerTab == tabIndex && tabStack.size == returnToPlayerDepth + 1) {
            clearReturnToPlayer()
            pendingReturnPopTab = tabIndex
            pendingReturnPopDepth = tabStack.size - 1
            playerOpen = true
        } else {
            tabStack.backOne()
        }
    }
    // Whether this change of page is a change of tab, which moves
    // differently from going deeper or back.
    val tabSeen = remember { intArrayOf(selected) }
    val changingTab = tabSeen[0] != selected
    SideEffect { tabSeen[0] = selected }
    val motion = motionScale()
    // Every tab's pages, each tab keeping its own pages' state and view
    // models while another tab is in front, so coming back to a tab finds
    // it as it was left instead of building it again from empty.
    val tabPages = stacks.mapIndexed { index, tabStack ->
        key(index) {
            rememberDecoratedNavEntries(
                backStack = tabStack,
                entryDecorators = listOf(
                    rememberSaveableStateHolderNavEntryDecorator(),
                    rememberViewModelStoreNavEntryDecorator(),
                ),
                entryProvider = remember(tabStack) { pagesFor(tabStack) { handleBack(index, tabStack) } },
            )
        }
    }
    val open: (NavKey) -> Unit = { stack.add(it) }
    // A notice tapped or a family link opened: the Family screen, or the
    // join form filled in, on the Settings tab.
    val familyHub = hiltViewModel<FamilyShellViewModel>().hub
    val familyOpen by familyHub.opens.collectAsStateWithLifecycle()
    // Each opening of a family link counts, so it is a page of its own: the
    // same link opened again starts again, and a page drawn again does not.
    // Saved, so a page restored with opening N is never reused for the next.
    var joinOpens by rememberSaveable { mutableLongStateOf(0L) }
    // The sign-in forms open anywhere in the app, and the sessions, which
    // ask for a kept server's sign-in form by themselves.
    val running = hiltViewModel<SignInShellViewModel>().running
    val sessions = hiltViewModel<SignInShellViewModel>().sessions
    LaunchedEffect(familyOpen) {
        val what = familyOpen ?: return@LaunchedEffect
        familyHub.opened()
        routeFamilyOpen(
            what,
            running,
            feedback,
            reopen = { familyHub.open(it) },
            select = { selected = 3 },
            nextOpening = { ++joinOpens },
            stack = stacks[3],
            askAgain = { sessions.ask(it) },
            nameOf = { askName(it, sessions.servers.value, sessions.state.value) },
        )
    }
    // A list shared to Octo: Import, on the Settings tab, which sends it.
    val importInbox = hiltViewModel<ImportShellViewModel>().inbox
    val shared by importInbox.pending.collectAsStateWithLifecycle()
    LaunchedEffect(shared) {
        if (shared == null) return@LaunchedEffect
        selected = 3
        if (stacks[3].lastOrNull() != ImportRoute) stacks[3].add(ImportRoute)
    }
    // A kept server's sign-in form the sessions ask for (one that could not
    // be signed in to at start as kept, or one a switch needs the password
    // for): on the Settings tab, saying why, unless a sign-in is open or a
    // link's page is there, when a notice offers it instead.
    val signInAsk by sessions.signInAsk.collectAsStateWithLifecycle()
    LaunchedEffect(signInAsk) {
        val ask = signInAsk ?: return@LaunchedEffect
        sessions.signInAsked(ask)
        routeSignInAsk(ask, sessions.servers.value, sessions.state.value, running, stacks[3], feedback, askAgain = { sessions.ask(it) }, select = { selected = 3 }, push = { stacks[3].add(it) })
    }
    val back: () -> Unit = { handleBack(selected, stack) }
    // A sign-in page opened while the full player is up (a family link, a
    // server's sign-in asked for) closes the player, so the page is not left
    // under it.
    val top = stack.lastOrNull()
    LaunchedEffect(top) { if (isSignInRoute(top)) playerOpen = false }
    // The full player hides everything under it, so the pages need not draw.
    var playerCovers by remember { mutableStateOf(false) }
    // A search asked for elsewhere (the live player's "Find this song in
    // Octo"): the Search tab, at its top, with the player closed.
    val searchAsks = hiltViewModel<SearchShellViewModel>().asks
    val searchAsked by searchAsks.asked.collectAsStateWithLifecycle()
    val searchSeen = rememberSaveable { intArrayOf(searchAsked) }
    LaunchedEffect(searchAsked) {
        if (searchAsked == searchSeen[0]) return@LaunchedEffect
        searchSeen[0] = searchAsked
        clearReturnToPlayer()
        playerOpen = false
        val searchTab = 1
        selected = searchTab
        val tab = stacks[searchTab]
        while (tab.size > 1) tab.removeAt(tab.lastIndex)
    }
    // When the queue empties, both fold away.
    LaunchedEffect(hasTrack) {
        if (!hasTrack) {
            playerOpen = false
        }
    }
    // Asked for by a home screen widget. It shows once a song is loaded.
    LaunchedEffect(openPlayer) {
        if (openPlayer > 0) {
            clearReturnToPlayer()
            playerOpen = true
        }
    }
    val barActions = BarActions(
        onSelect = { index ->
            clearReturnToPlayer()
            if (index == selected) {
                // Tapping the current tab goes back to its top, or, while a
                // sign-in is open, to the sign-in page nearest the top.
                stack.reselect(running.open.value.isNotEmpty())
            } else {
                selected = index
            }
        },
        // With nothing loaded, the round button shuffles the library.
        onRoundButton = {
            clearReturnToPlayer()
            playerOpen = hasTrack
        },
        onShowTabs = {},
        onOpenPlayer = {
            clearReturnToPlayer()
            playerOpen = true
        },
        onPrevious = playback::previous,
        onPlayPause = playback::togglePlayPause,
        onNext = playback::next,
    )

    // Access can be changed in system settings while the app is away.
    LifecycleResumeEffect(Unit) {
        library.refresh()
        onPauseOrDispose { }
    }

    // A newer Octo for the server, marked on the Settings tab.

    val songMenu = remember { SongMenuState() }
    val playlistSheets = remember { PlaylistSheets() }
    val disconnectPrompt = remember { DisconnectPrompt() }
    val choiceSheet = remember { ChoiceSheet() }
    val shareSheet = remember { ShareSheetState() }
    val pressSpot = remember { PressSpot() }
    val pageSheets = remember { mutableIntStateOf(0) }
    // The covers of open album and artist pages, and the bar's film, for the
    // artwork's glow.
    val pageArtworks = remember { PageArtworks() }
    // Going to a page from the song menu also closes the player.
    val openFromMenu: (NavKey) -> Unit = { key ->
        if (playerOpen) {
            returnToPlayerTab = selected
            returnToPlayerDepth = stack.size
            playerFadeTransition = true
            stack.add(key)
            pendingClosePlayerAfterNav = true
        } else {
            playerOpen = false
            stack.add(key)
        }
    }
    // A live list's options can open its editor.
    playlistSheets.editLiveList = { id -> openFromMenu(LiveListEditRoute(id)) }

    CompositionLocalProvider(
        LocalHaze provides haze,
        LocalPressSpot provides pressSpot,
        LocalSongMenu provides songMenu,
        LocalPlaylistSheets provides playlistSheets,
        LocalDisconnectPrompt provides disconnectPrompt,
        LocalChoiceSheet provides choiceSheet,
        LocalShareSheet provides shareSheet,
        LocalFeedback provides feedback,
        LocalPageArtworks provides pageArtworks,
        LocalOpenPage provides open,
        LocalNowPlayingId provides NowMark(now.trackId, now.isPlaying),
        LocalPlayerCovers provides (playerOpen && hasTrack),
    ) {
        SharedTransitionLayout {
            // Any press marks where a menu it opens should float.
            Box(Modifier.fillMaxSize().background(OctoColors.Background).pressSpot(pressSpot, wholeArea = true)) {
                // The glow sits under the pages and is part of what the bar
                // frosts. It rests while the full player covers it, and
                // nothing here is drawn while the player hides it all.
                Box(
                    Modifier
                        .fillMaxSize()
                        .drawWithContent { if (!playerCovers) drawContent() }
                        .hazeSource(haze),
                ) {
                    AmbientBackdrop(stack.lastOrNull(), now, pageArtworks, awake = !playerOpen)
                    CompositionLocalProvider(LocalPageSheets provides pageSheets) {
                        NavDisplay(
                            entries = tabPages[selected],
                            onBack = { handleBack(selected, stack) },
                            // Turned sideways, pages keep clear of the camera cutout and
                            // a side navigation bar; the glow still fills the screen.
                            modifier = Modifier.fillMaxSize().windowInsetsPadding(SideInsets),
                            transitionSpec = {
                                when {
                                    changingTab -> tabMotion(motion)
                                    playerFadeTransition -> EnterTransition.None.togetherWith(ExitTransition.None)
                                    else -> pushMotion(motion)
                                }
                            },
                            popTransitionSpec = { if (changingTab) tabMotion(motion) else popMotion(motion) },
                            predictivePopTransitionSpec = { gestureMotion(motion) },
                        )
                    }
                }
                // Back from a route opened from Now Playing returns straight to Now Playing
                // without flashing Home underneath.
                BackHandler(
                    enabled = !playerOpen && hasTrack && returnToPlayerTab == selected && stack.size == returnToPlayerDepth + 1,
                ) {
                    handleBack(selected, stack)
                }
                // Back from the top of another tab goes Home rather than out.
                BackHandler(enabled = selected != 0 && stack.size == 1) { selected = 0 }

                // The bar steps aside while the full player is open (the artwork
                // flies between the two) and while a page's sheet is.
                AnimatedVisibility(
                    visible = barShown(playerOpen, stack.lastOrNull(), pageSheets.intValue > 0),
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    Zer0playBar(selected, now, barActions)
                }
                // Songs on their way: a small pill above the bar, on the
                // right, that opens the server downloads sheet when tapped.
                var downloadsPillActive by remember { mutableStateOf(false) }
                AnimatedVisibility(
                    visible = barShown(playerOpen, stack.lastOrNull(), pageSheets.intValue > 0),
                    enter = fadeIn(tween(300)),
                    exit = fadeOut(tween(300)),
                    modifier = Modifier.align(Alignment.BottomEnd),
                ) {
                    DownloadsPill(
                        haze,
                        Modifier.navigationBarsPadding().padding(end = 20.dp, bottom = (if (hasTrack) 128.dp else 66.dp)),
                        onVisibleChange = { downloadsPillActive = it },
                    )
                }
    LaunchedEffect(pendingReturnPopTab, pendingReturnPopDepth, playerCovers) {
        val popTab = pendingReturnPopTab
        val targetDepth = pendingReturnPopDepth
        if (popTab in stacks.indices && targetDepth >= 1) {
            if (!playerCovers) delay(240)
            val popStack = stacks[popTab]
            while (popStack.size > targetDepth) {
                popStack.backOne()
            }
            pendingReturnPopTab = -1
            pendingReturnPopDepth = -1
            playerFadeTransition = false
        }
    }
    LaunchedEffect(playerOpen, selected) {
        if (playerOpen) playerFadeTransition = false
    }
    LaunchedEffect(pendingClosePlayerAfterNav) {
        if (pendingClosePlayerAfterNav) {
            withFrameNanos { }
            playerOpen = false
            pendingClosePlayerAfterNav = false
        }
    }
                AnimatedVisibility(
                    visible = playerOpen && hasTrack,
                    enter = fadeIn(tween(if (pendingReturnPopTab >= 0) 180 else 400)),
                    exit = fadeOut(tween(if (playerFadeTransition) 180 else 300)),
                ) {
                    // The player sits over its cover, so it keeps Octo's dark look in every theme.
                    OverArt {
                        fun openFromPlayer(route: NavKey) {
                            returnToPlayerTab = selected
                            returnToPlayerDepth = stack.size
                            playerFadeTransition = true
                            stack.add(route)
                            pendingClosePlayerAfterNav = true
                        }
                        PlayerOverlay(
                            backdrop = playerHaze,
                            onCovers = { covers: Boolean -> playerCovers = covers },
                            artModifier = Modifier,
                            onClose = {
                                clearReturnToPlayer()
                                playerOpen = false
                            },
                            onOpenArtist = { credit: app.winters.octo.catalog.ArtistCredit -> openFromPlayer(credit.artistRoute()) },
                            onOpenAlbum = { id: String -> openFromPlayer(AlbumRoute(id)) },
                            onOpenPlaylist = { id: String -> openFromPlayer(PlaylistRoute(id)) },
                            onOpenMix = { id: String -> openFromPlayer(MixDetailRoute(id)) },
                        )
                    }
                }
                // While the player is open, what opens over it takes its dark
                // look and frosts the player; each sheet and menu keeps the
                // look it opened with.
                OverlayLayer(playerOver = playerOpen && hasTrack, player = playerHaze, page = haze) {
                    SongMenuHost(songMenu, onOpen = openFromMenu)
                    PlaylistSheetsHost(playlistSheets)
                    DisconnectSheetHost(disconnectPrompt)
                    ChoiceSheetHost(choiceSheet)
                    ShareSheetHost(shareSheet)
                    FamilyRequestSheetHost()
                    app.winters.octo.ui.downloads.ServerDownloadsHost()
                    app.winters.octo.player.SongFixHost(songMenu)
                    app.winters.octo.ui.signin.CertificateChangeHost()
                    // Above the sheets, so an undo stays reachable while one is open.
                    FeedbackHost(
                        feedback,
                        downloadsVisible = downloadsPillActive && barShown(playerOpen, stack.lastOrNull(), pageSheets.intValue > 0),
                        playerOpen = playerOpen && hasTrack,
                    )
                }
            }
        }
    }
}

// The sides a sideways phone keeps for its cutout and navigation bar.
private val SideInsets: WindowInsets
    @Composable get() = WindowInsets.displayCutout.union(WindowInsets.navigationBars).only(WindowInsetsSides.Horizontal)

// One key for whichever song is on, so a song change mid-flight cannot
// break the hand-off.

// The app's pages, each opening further pages in, and going back within,
// the tab it belongs to.
private fun pagesFor(stack: NavBackStack<NavKey>, back: () -> Unit = { stack.backOne() }): (NavKey) -> NavEntry<NavKey> {
    val open: (NavKey) -> Unit = { stack.add(it) }
    val tabBack: (() -> Unit)? = if (stack.size > 1) back else null
    return entryProvider {
        entry<HomeRoute> { HomeScreen(open) }
        entry<SearchRoute> { SearchScreen(open) }
        entry<LibraryRoute> { LibraryScreen(open) }
        entry<SettingsRoute> { SettingsScreen(open) }
        entry<SettingsPageRoute> { SettingsPageScreen(it.page, it.highlight, open, back) }
        entry<AlbumRoute> { AlbumScreen(it.id, open, back) }
        entry<ArtistRoute> { ArtistScreen(it.id, open, back) }
        entry<OnlineAlbumRoute> { OnlineAlbumScreen(it.id, open, back) }
        entry<OnlineArtistRoute> { OnlineArtistScreen(it.id, open, back, creditedName = it.creditedName) }
        entry<ServerListRoute> { ServerListScreen(it, back) }
        entry<AlbumsRoute> { AlbumsScreen(open, tabBack) }
        entry<ArtistsRoute> { ArtistsScreen(open, tabBack) }
        entry<SongsRoute> { SongsScreen(tabBack, open) }
        entry<GenresRoute> { GenresScreen(open, back) }
        entry<GenreRoute> { GenreScreen(it.name, open, back) }
        entry<FoldersRoute> { FoldersScreen(back) }
        entry<PlaylistsRoute> { PlaylistsScreen(open, tabBack) }
        // Liked songs and Favourites are one page; the way in picks the part.
        entry<LikedRoute> { FavouritesScreen(open, back, openingSegment(it)) }
        entry<FavouritesRoute> { FavouritesScreen(open, back, openingSegment(it)) }
        entry<DownloadsRoute> { DownloadsScreen(back) }
        entry<PlaylistRoute> { PlaylistScreen(it.id, back) }
        entry<PlaylistFolderRoute> { PlaylistFolderScreen(it.id, open, back) }
        entry<LiveListRoute> { LiveListScreen(it.id, back) }
        // Once saved, a new live list's screen takes the editor's place.
        entry<LiveListEditRoute> { route ->
            LiveListEditScreen(route.id, route.start, back, onSaved = { saved ->
                stack.backOne()
                if (route.id == null) open(LiveListRoute(saved))
            })
        }
        entry<SignInRoute> { route -> SignInScreen(back, onDone = { stack.removeOwn(route) }) }
        entry<EditConnectionRoute> { route -> SignInScreen(back, onDone = { stack.removeOwn(route) }, editing = true) }
        entry<ServerFormRoute> { route -> SignInScreen(back, onDone = { stack.removeOwn(route) }, form = route.form, serverId = route.id, note = route.note) }
        entry<OctoAdminRoute> { OctoAdminScreen(back) }
        entry<ImportRoute> { ImportScreen(back) }
        entry<FamilyRoute> { FamilyScreen(back, onImport = { open(ImportRoute) }) }
        entry<FamilyJoinRoute> { route -> SignInScreen(back, onDone = { stack.removeOwn(route) }, join = parseFamilyLink(route.link), joinOpened = route.opened) }
        entry<ChartsRoute> { app.winters.octo.ui.charts.ChartsScreen(back) }
        entry<AllMixesRoute> { app.winters.octo.ui.home.AllMixesScreen(open, if (stack.size == 1) null else back) }
        entry<MixDetailRoute> { app.winters.octo.ui.home.MixDetailScreen(it.id, back) }
        entry<SoundRoute> { SoundScreen(back) }
        entry<CrashReportsRoute> { app.winters.octo.ui.settings.CrashReportsScreen(back) }
        entry<HomeSectionsRoute> { app.winters.octo.ui.settings.HomeSectionsPage(back) }
        entry<SharesRoute> { SharesScreen(back) }
        entry<RadioStationsRoute> { RadioStationsScreen(back, open) }
        entry<LiveRadioNearRoute> { app.winters.octo.ui.liveradio.LiveRadioScreen(back) }
        entry<HistoryRoute> { HistoryScreen(it.mostPlayed, back) }
        entry<LibraryHealthRoute> { LibraryHealthScreen(open, back) }
        entry<HealthCheckRoute> { HealthCheckScreen(it.check, back) }
        entry<HealthTrashRoute> { RecentlyRemovedScreen(back) }
    }
}

// Where a family link or a family notice opens. While a sign-in is open a
// link is refused: the open form says why under its address, a notice offers
// the link again ("Use it", which routes it again from the start), and
// nothing moves. Otherwise the Settings tab, with Family, or with the link's
// page on top (replacing a link's page already there). Before a link's page
// goes on, every page of Octo's own sign-in asks leaves the tab, so none is
// left under it, and the topmost one still to ask is offered again.
internal fun routeFamilyOpen(
    what: FamilyOpen,
    running: SignInRunning,
    feedback: Feedback,
    reopen: (FamilyOpen) -> Unit,
    select: () -> Unit,
    nextOpening: () -> Long,
    stack: MutableList<NavKey>,
    askAgain: (SignInAsk) -> Unit,
    nameOf: (String) -> String?,
) {
    if (what is FamilyOpen.Join && running.open.value.isNotEmpty()) {
        running.noteLink(SignInWords.LINK_WHILE_SIGN_IN_OPEN)
        feedback.show(SignInWords.LINK_WHILE_SIGN_IN_OPEN, "Use it", { reopen(what) })
        return
    }
    select()
    when (what) {
        FamilyOpen.Family -> stack.add(FamilyRoute)
        is FamilyOpen.Join -> {
            val asked = stack.removeAsked()
            stack.openJoin(FamilyJoinRoute(familyAppLink(what.link), opened = nextOpening()))
            val offered = asked.asReversed().firstNotNullOfOrNull { ask -> nameOf(ask.serverId)?.let { ask to it } }
            if (offered != null) {
                val (ask, name) = offered
                feedback.show(SignInWords.askWhileSignInOpen(name), "Sign in", { askAgain(ask) })
            }
        }
    }
}

// Where a kept server's sign-in form that the sessions ask for goes, read
// when it is routed: nowhere when the server is gone or is the one in use
// and signed in; to a notice offering it ("Sign in", which asks again and
// never switches) while a sign-in is open or a link's page is on the
// Settings tab; otherwise onto the Settings tab, marked as asked.
internal fun routeSignInAsk(
    ask: SignInAsk,
    kept: KeptServers,
    state: SessionState,
    running: SignInRunning,
    stack: List<NavKey>,
    feedback: Feedback,
    askAgain: (SignInAsk) -> Unit,
    select: () -> Unit,
    push: (NavKey) -> Unit,
) {
    val name = askName(ask.serverId, kept, state) ?: return
    if (running.open.value.isNotEmpty() || stack.any { it is FamilyJoinRoute }) {
        feedback.show(SignInWords.askWhileSignInOpen(name), "Sign in", { askAgain(ask) })
        return
    }
    select()
    push(ServerFormRoute(ServerForm.SignIn, ask.serverId, note = ask.note, asked = true))
}

// The name of a kept server to ask to sign in to, or null when there is
// none to ask: it is gone, or it is the one in use and signed in.
internal fun askName(id: String, kept: KeptServers, state: SessionState): String? {
    val server = kept.find(id) ?: return null
    if ((state as? SessionState.SignedIn)?.session?.id == id) return null
    return server.name
}
