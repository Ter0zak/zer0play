# ter0music fork notes

ter0music is a personal build of [Octo Player](https://github.com/winters27/octo-player)
(GPL-3.0-or-later). This file lists every place ter0music changes Octo's code, so
updates from upstream can be reviewed and merged with care.

- Upstream remote: `upstream` (push disabled). Base: `desktop-v1.15.1`.
- Our own code lives in `ter0/` packages; Octo's files get one-line hooks only.
- Kotlin packages stay `app.winters.octo.*` (internal, never shown). The name,
  icon, app id and MPRIS name the user sees are zer0play / ter0music's, as Octo's
  TRADEMARK.md asks of other builds.

## Naming split (intentional)

This fork intentionally uses four names across different layers so existing
installs, profiles, Android updates and release URLs keep working without
migration breakage:

| Layer | Name | Notes |
|---|---|---|
| Display name | `zer0play` | Window title, launcher label, MPRIS `Identity`, User-Agent, About/UI copy (`Brand.NAME`) |
| Internal ID / XDG paths / tarball | `ter0music` | `Brand.ID`, `~/.config/ter0music`, `~/.local/share/ter0music`, `~/.cache/ter0music`, `~/.local/opt/ter0music`, `~/.local/bin/ter0music`, `ter0music.desktop`, MPRIS bus `org.mpris.MediaPlayer2.ter0music`, Navidrome client ID, and `ter0music-<version>-linux-x64.tar.gz` |
| Android package | `app.ter0zak.ter0music` | Android application ID (kept stable for in-place updates) |
| GitHub repositories | `Ter0zak/zer0play` and `Ter0zak/zer0play-releases` (private) | Public source/issues/desktop releases in `Ter0zak/zer0play`; private release staging/distribution in `Ter0zak/zer0play-releases` |

> **Do not recreate a `Ter0zak/ter0music` repository.** Keeping that name free preserves GitHub's repository-rename redirect from `ter0music` to `zer0play`, so older installs and update/issue links keep working.

## Our files
| File | What |
|---|---|
| `desktop/.../desktop/ter0/Brand.kt` | Name, id, About credit, switches (no self-update, no desktop-entry registration) |
| `desktop/.../desktop/ter0/Ter0Icon.kt` | Draws ter0music's icon in place of the octopus |
| `desktop/.../desktop/ter0/Ter0Tray.kt` | Native KDE tray (StatusNotifierItem + dbusmenu): right-click menu with Restart, transparent icon, left-click shows/hides, middle-click play/pause, wheel = volume |
| `desktop/.../desktop/ter0/PlaylistSort.kt` | Playlist sort button and menu on the sidebar, custom order by drag and drop; `Ter0Settings` (our own `ter0.json` beside Octo's settings) |
| `desktop/.../desktop/ter0/PlayCounts.kt` | Play counts that go up as songs are heard (Octo showed the count from when the page loaded) |
| `desktop/.../desktop/ter0/ScrobbleGlow.kt` | The progress bar turns to the accent and glows once the song counts as a play |
| `desktop/.../desktop/ter0/QualityBadge.kt` | The player bar's quality badge: song format, and native or converted from the sound card's real rate (`/proc/asound`) |
| `desktop/.../desktop/ter0/PlayerBarParts.kt` | The player bar's "Artist · Album" line, both links |
| `desktop/.../desktop/ter0/TitleButtons.kt` | Sound and Settings in the title bar |
| `desktop/.../desktop/ter0/Ter0Window.kt` | Sets the X11 window class to `ter0music` (KDE task manager); maximize through the window manager |
| `desktop-design/.../design/ter0/Ter0Words.kt` | Shows "ter0music" for the word "Octo" in on-screen text |
| `desktop/icons/ter0music.svg`, `.png`; `desktop/src/main/resources/ter0music-*.svg` | Icon artwork (original) |

## Hooks in Octo's files (one line each unless noted)
| File | Change |
|---|---|
| `Main.kt` | Window title `Brand.NAME`; `Ter0Window.setClassName()` first thing in `main()` |
| `system/MediaPayloads.kt` | MPRIS bus name and Identity from `Brand` |
| `system/MiniPlayer.kt`, `ui/SettingsLocked.kt` | Window titles |
| `system/LinuxDesktop.kt` | Notification app name |
| `system/LinkRegistration.kt` | Desktop entry name `ter0music.desktop` |
| `system/SystemIntegration.kt` | Linux desktop-entry and `octo://` registration off (`Brand.REGISTER_DESKTOP_ENTRY`); Linux tray is `Ter0Tray` (falls back to `AwtTray`) |
| `system/Tray.kt` | `AwtTray` implements `ShownTray`; `KeptTray` takes a `ShownTray` (4 lines) |
| `ui/Sidebar.kt` | Live radio row behind `Brand.LIVE_RADIO`; playlists sorted by `sortPlaylists`; `PlaylistSortButton` beside "+"; rows draggable without Octo's folders while sorted by Custom (`Ter0Settings.arranging`); Sound/Settings rows hidden (`Brand.SETTINGS_IN_TITLE_BAR`), each a drop spot (`playlistReorderTarget`, `PlaylistReorderMark`) (6 lines) |
| `pages/HomePage.kt` | Live radio shelf behind `Brand.LIVE_RADIO` |
| `pages/RadioStationsSection.kt` | Settings > Radio: live radio cards behind `Brand.LIVE_RADIO` |
| `pages/CrashReportsPage.kt` | "Report on GitHub" goes to `Brand.ISSUES_REPO` (`ter0Issue`) |
| `listening/PlayReporter.kt` | A counted play raises `PlayCounts` |
| `ui/SongTable.kt`, `library/SongFacts.kt`, `library/SongFilters.kt` | Plays column, Info panel, and plays sort/filter read `PlayCounts.of` |
| `window/Frame.kt` | On X11/XWayland the window manager maximizes (`Ter0Window.managerMaximizes`), so the window leaves the Plasma panel clear (6 lines) |
| `ui/NowPlayingBar.kt` | Artist line is `ArtistAlbumLine`; `QualityBadge` first in the utility zone (`Brand.QUALITY_BADGE`); `ProgressLine` gives the `Scrubber` `scrobbleInk` and `scrobbleGlow` |
| `ui/Shell.kt` | `TitleSettingsButtons` before the window buttons (`Brand.SETTINGS_IN_TITLE_BAR`) |
| `system/SystemPrefs.kt` | Close to tray on by default (`Brand.CLOSE_TO_TRAY`) |
| `system/OctopusArt.kt` | `drawSquare` / `drawOctopus` call `Ter0Icon` first |
| `settings/Places.kt` | Linux folders `~/.config/ter0music`, `~/.cache/ter0music` |
| `server/DesktopDevice.kt` | User agent `ter0music/<version>` |
| `update/DesktopUpdates.kt` | Self-updater always off (`Brand.SELF_UPDATE`) |
| `pages/AboutRows.kt` | About card: ter0music name and the Octo Player credit (a few lines) |
| `desktop-design/.../Basics.kt` (`Txt`), `Tooltips.kt` (`CutTxt`) | Text passes through `ter0Words` |
| `subsonic/.../SubsonicClient.kt`, `Family.kt` | Client name Navidrome sees: `ter0music` |
| `gradle.properties` | Octo's Discord app id removed; `ter0Version` (ter0music's own version, see CHANGELOG.md) |
| `desktop/build.gradle.kts` | `brandName`; version from `ter0Version`; Linux package/folder/icon names; `--add-opens` for the window class; tests run with `ter0.upstreamLook=true` |

## Audio engine (Rust, `audio-engine/`)
| File | Change |
|---|---|
| `src/output/mod.rs` | `Driver::prefer_rate` (default: nothing) |
| `src/output/cpal_driver.rs` | `prefer` field; `at_preferred_rate` / `pick_rate` open the device at the song's rate when it takes it |
| `src/player.rs` | `follow_song_rate` in the loop: reopens the device at the heard song's rate (`rate_tried`, `native_rate_on`; off in Octo's engine tests, off with `TER0_NATIVE_RATE=0`) |

Needs PipeWire's `default.clock.allowed-rates` to include the rates (the user's
`~/.config/pipewire/pipewire.conf.d/10-ter0music-rates.conf`).

## Tests
- Tests run with `ter0.upstreamLook=true`, which turns off the word swap and the
  icon, so Octo's tests keep checking Octo's own look.
- Updated for our names: DesktopDeviceTest, SettingsStoreTest, LinkRegistrationTest,
  MprisObjectTest, PackagingGuardsTest, SettingsWindowsTest, FamilyWebTest (subsonic),
  SystemFilesTest (close to tray on by default).
- `Brand.LIVE_RADIO` is on under `ter0.upstreamLook`, so Octo's live radio tests still run.
- Ours: `ter0/PlayCountsTest`, `ter0/PlaylistSortTest`, `ter0/Ter0TrayTest` (menu, tooltip, and a live D-Bus check, skipped without a tray host).
- Skipped with a reason: three DesktopUpdatesTest cases (no self-updates).
- **Known to fail on this machine on untouched Octo too** (fonts and graphics
  differ from upstream's machines; not caused by ter0music):
  - `ContrastTest.theFullPlayerReadsOverAYellowWash`
  - `SignInLayoutTest.anErrorNotesMarkSitsOnItsWordsAtEveryTextSize`
  - `DesktopCrashCollectorTest.anHsErrFileBecomesANativeReportAndIsDeleted`
  - `TitleRowTest.theFullPlayersHeartSitsOnTheNamesCapitals`

## Merging from upstream
Review the new `desktop-v*` tag, then merge or cherry-pick. Conflicts should only
touch the hook lines above; re-apply them, then build and run the tests.

### Window drags handed to KWin (0.2.2)
- `window/Frame.kt`: `handOff(direction)`; `dragsWindow` hands the first move to `Ter0Window.MOVE`, `ResizeEdges` hands each edge's press to `Ter0Window.direction(dx, dy)`. Both fall back to Octo's own move when it returns false (not X11).
- `desktop/build.gradle.kts`: `--add-opens=java.desktop/sun.awt=ALL-UNNAMED` for the toolkit lock.

### 0.3.0
- `shared/core/.../theme/Themes.kt`: `ThemeChoice.Ter0` first; `ResolvedPalette.kt`: its `ThemeBase`. Tests: `ThemesTest` names list, `ResolvedFixtureTest` leaves Ter0 out (Octo's fixture), `FamilyQrTest` leaves Ter0 out (its pure black page), `ThemePickerTest` counts `Brand::themeShown`.
- `settings/SettingsStore.kt`: `theme`/`themeDark` default `Brand.DEFAULT_THEME`. `pages/ThemeRow.kt`: picker filters `Brand::themeShown`. `Main.kt`: `Ter0Look.applyOnce(settings)` before `makeApp` (once, `ter0.json` `look`).
- `ui/Shell.kt` TitleBar: `TitleHomeLogo(app, ink)` before Back; `OwnCovers.Follow(app)`.
- `ui/Sidebar.kt`: Favorites leaves "Your music" and leads the Playlists group as `FavouritesRow` (`Brand.FAVOURITES_AS_PLAYLIST`). `pages/LibraryPages.kt` FavouritesPage: `FavouritesHeader` in place of `PageHeader`.
- `ui/PlaylistPictures.kt` PlaylistPicture: the server's picture also when `OwnCovers.has(id)`.
- `subsonic/.../SubsonicClient.kt`: `internal fun ter0SignIn()` and `internal val ter0Http`, for `NavidromeNative.kt` (`playlistsWithOwnPicture`: `/auth/login`, then `/api/playlist`'s `uploadedImage`).
- `ui/NowPlayingBar.kt` ProgressLine: one `MutableInteractionSource` shared by the Scrubber and `scrobbleGlow`.

### 0.3.1
- `pages/EntityParts.kt` EntityHeader: `ter0HeaderArt` and `ActionsThenControl` (`Brand.ACTIONS_UNDER_NAME`).
- `pages/ArtistPage.kt`: shelves through `condenseShelves` while `Ter0Settings.condenseReleases`; the first own shelf's `GroupTitle` carries Combine / Split by type.
- `ui/Sidebar.kt`: Home row behind `!Brand.HOME_IN_TITLE_BAR`; Folders filtered by `Brand.FOLDERS_PAGE`; rows from `yearFolderRows` when there is no Octo folder tree and `YearFolders.on`; year folders drawn by `YearFolderRow`; playlist names through `YearFolders.shown`.
- `pages/DetailPages.kt` playlist title and `ui/PlaylistPictures.kt` `playlistOrder` name: `YearFolders.shown`. `ui/Shell.kt`: `YearFolders.Follow(app)`.

### 0.3.2
- `AppState.kt`: `playlistFoldersOffered` also when `LocalFolders.serves(this)`; `refreshPlaylists` takes `LocalFolders.answer()` then.
- `PlaylistFolderActions.kt`: `folderChange(..., local)` runs the local change when `LocalFolders.serves`; `placePlaylists` hands a dragged folder to `placeLocally`.
- `ui/Sidebar.kt`: rows from `localFolderRows` and folders drawn by `LocalFolderRow` when local; `Ter0Settings.allShown` set to every playlist id; the sort button gets it; a spacer after the group's action (`Brand.SCROLLBAR_ROOM`). The virtual year rows of 0.3.1 are gone.
- Artist shapes through `ArtistShapes` in `ui/Common.kt` (MediaCard), `pages/ArtistPage.kt` (ArtistPicture), `pages/Parts.kt` (ListHeader), `ui/Omnibox.kt`; the switch in `pages/SettingsPage.kt` and `pages/SettingsIndex.kt`.

### 0.3.3
- `ui/Sidebar.kt` PlaylistRow: `playlistDropBeside(app, …)` in place of `playlistReorderTarget` (the same with Octo's folders).
- `pages/DetailPages.kt`: owner and public through `PlaylistFacts.owner`. `pages/SettingsPage.kt`/`SettingsIndex.kt`: its switch.

### 0.4.0
- `ui/Shell.kt`: with `Brand.PLAYER_STRIP`, no bottom room for a floating player, the floating player left out, and `PlayerStrip` (ter0/PlayerStrip.kt) under the frame after a seam.
- `ui/NowPlayingBar.kt`: `SongZone` (with `stacked`), `LiveSongZone`, `Transport`, `ProgressLine`, `MoreButton`, `VolumeButton` internal, for the strip.
- `ui/SidePanels.kt` QueueHeader: `QueueButtons` (`Brand.QUEUE_BUTTONS`).
- Test `ui/Ter0ShotsTest.kt` draws ter0music's window (TER0_SHOTS=1, run alone, XDG folders pointed elsewhere).
- `pages/DetailPages.kt`: the playlist header's picture inside `EditableCover` (ter0/CoverEditing.kt). `subsonic/NavidromeNative.kt`: `setPlaylistPicture`, `removePlaylistPicture` (Navidrome's `/api/playlist/{id}/image`).
- Backups (ter0/Backups.kt): `BackupCard` at the end of `ListeningCards` in `pages/SettingsPage.kt`, its rows in `pages/SettingsIndex.kt`, `Backups.Follow(app)` in `ui/Shell.kt`'s title bar.
- Sidebar layout (ter0/SidebarLayout.kt, `Brand.SIDEBAR_LAYOUT`): in `ui/Sidebar.kt` the Library and Your music places go through `SidebarLayout.arrange` and `SidebarEntry`, Favorites through `SidebarEntry`, and a playlist's picture through `PlayableCover`; `SidebarCard` after Covers in `pages/SettingsPage.kt`, its card in `pages/SettingsIndex.kt`.
- Search (ter0/TitleSearch.kt, `Brand.SEARCH_IN_TITLE_BAR`): `ui/Shell.kt` TitleBar puts `TitleSearch` over the window-dragging space and shows `OmniboxOver` only while `searchListShown`; `ui/Sidebar.kt` leaves out its field; `ui/Omnibox.kt` OmniField calls `followTyping` and skips its keys while the list is hidden; `pages/SearchPage.kt` adds `TopResult` and hides Live radio unless `Brand.LIVE_RADIO`.
- Artist page (ter0/ArtistExtras.kt, `Brand.ARTIST_EXTRAS`): `pages/ArtistPage.kt` keeps `lastFm` and `musicBrainz` on `ArtistView`, reads the artist's songs for `popularSongs`, titles the top songs `PopularTitle`, names similar artists "Fans also like", and puts the biography and `ArtistLinks` at the foot.

### 0.4.1
- Stats (ter0/Stats.kt, `Brand.STATS_PAGE`): `Page.Stats` in `nav/Navigator.kt` (and its sidebar item), `StatsPage` in `ui/Shell.kt`'s page host, its queue name in `queue/QueueNames.kt`, its sidebar place in `ui/Sidebar.kt`.
- Romanized search (ter0/Romanize.kt, `Brand.ROMANIZED_SEARCH`): `search/SearchModel.kt` `localResults` also takes `romanMatches`, and the server's answer gets `withRomanized` extras.

### 0.4.2
- New releases (ter0/NewReleases.kt, `Brand.NEW_RELEASES`): `pages/HomePage.kt` works out `newReleases(index)` and shows its shelf before the saved sections; `pages/Parts.kt` `AlbumCard` takes a `detail` in place of the year.

### 0.4.3
- Smart playlists (ter0/SmartPlaylists.kt, `Brand.SMART_PLAYLISTS`): `ui/LiveListParts.kt` live list menu gets Save/Update on Navidrome. `subsonic/NavidromeNative.kt`: `saveSmartPlaylist` (POST/PUT `/api/playlist` with `rules`).

### 0.4.4
- `ui/InfoPanel.kt`: `AboutArtistCard` (ter0/AboutArtist.kt, `Brand.ABOUT_ARTIST`) after the facts.

### 0.4.5
- Header fade (ter0/HeaderFade.kt, `Brand.HEADER_FADE`): `pages/EntityParts.kt` `EntityHeader(tint)` draws `headerFade`; `pages/Parts.kt` `ListHeader(tint)`; `pages/AlbumPage.kt`, `pages/ArtistPage.kt`, `pages/DetailPages.kt` pass `rememberCoverTint(...)`; `CoverTints.Follow(app)` in `ui/Shell.kt`'s title bar.

### 0.4.6
- Romanized lyrics (ter0/Romanize.kt `romanizedLyrics`): `lyrics/LyricsView.kt` passes the found lyrics through it; the switch in `pages/SettingsPage.kt` LyricsCards and `pages/SettingsIndex.kt`.

### 0.4.7
- `pages/HomePage.kt`: the `albums` shelf helper takes a `detail` per album; Most played passes `playsText` (ter0/NewReleases.kt).

### 0.4.8
- Search (ter0/SearchTop.kt): `pages/SearchPage.kt` empties the song table and Octo's artists/albums when `spotifyTop` names an artist, and shows `TopResultRow`, `ArtistsLikeShelf`, `TheirAlbumsShelf`; playlist names through `YearFolders.shown`.
- `ui/Sidebar.kt` PlaylistRow: `PlaylistDropHalves` in place of `PlaylistReorderMark` with this app's folders; row height and cover from `sidebarRows` (also `ui/SidebarFolders.kt` untouched: our `LocalFolderRow` and `FavouritesRow` use it).
- `ui/SidePanels.kt` QueueHeader: `QueueHeaderLines`. `QueueActions.kt` `queueEdited`: a passing notice (`QUEUE_NOTICE_MS`).
- `pages/HomePage.kt`: `NewReleasesShelf`, behind `Ter0Settings.newReleases`; `pages/SettingsPage.kt`/`SettingsIndex.kt`: `NewReleasesCard`.
- `Main.kt`: `DesktopServices.files = KdeFilePicker` when kdialog is there (`Brand.KDE_FILES`).
- `ter0/TitleButtons.kt`: `TitleBackupButton`.
- `desktop/color-literals.txt`: ter0's fixed colours listed (Octo's ColorLiteralsTest).

### 0.4.9
- `gradle.properties`: `octo.discordAppId` = ter0music's own Discord application. `discord/DiscordActivity.kt`: the icon asset is "ter0music" and the captions say `Brand.SHOWN_NAME`; `discord/DiscordArt.kt`: User-Agent `Brand.NAME`. The two pictures to upload to the Discord application are in notes/discord/.

### 0.5.0
- AudioMuse (ter0/Sonic.kt, `Brand.SONIC`; `subsonic/SonicSimilarity.kt`: `getSonicSimilarTracks`, `findSonicPath`): `ui/Menus.kt` song menu adds `SonicRows` after Start radio; `ui/InfoPanel.kt` adds `SoundsLike`; `Sonic.Follow` and `AlbumDates.Follow` in `ui/Shell.kt`'s title bar.
- Album dates (`subsonic/NavidromeNative.kt` `albumDates`, ter0/NewReleases.kt `AlbumDates`): `releasedOn` falls back to Navidrome's own date.

### 0.6.7
- `design/OctoColors.kt` Highlight: the accent in ter0music's theme (its colours listed in design/color-literals.txt). `ui/Common.kt` ShelfCardWidth scaled by `coverScale` (ter0/CoverSize.kt); its row in `pages/SettingsPage.kt`/`SettingsIndex.kt`.
- `packaging/install.sh`: per-user install with a desktop entry.

### 0.6.8
- `pages/HomePage.kt`: `GreetingTitle` and `QuickTiles` (ter0/Greeting.kt), shelves spaced in `moving`; `GreetingCard` in `pages/SettingsPage.kt`.
- `ui/SongTable.kt` rating cell: `RatingStars` (ter0/RatingStars.kt, `Brand.CLICK_STARS`).
- `pages/ArtistPage.kt`: `FansOutside` after Fans also like (`subsonic/SonicSimilarity.kt` `artistsLikeEverywhere`, includeNotPresent).
- `discord/DiscordMark.kt`: `DiscordMarkPink`, used in `pages/SettingsNav.kt`.

### 0.6.9
- Dependencies: `kuromoji-ipadic` and `pinyin4j` (gradle/libs.versions.toml, desktop/build.gradle.kts); `Readings` in ter0/Romanize.kt; `lyrics/LyricsView.kt` romanizes in `produceState` off the window's thread.
- `ui/SongTable.kt` artist cell: `SongArtistLinks`. `pages/ArtistPage.kt` similar cards: `FanCard`. `pages/SettingsNav.kt`: the Discord mark tinted like the other icons in ter0's look (DiscordMarkPink removed).
- `ui/Shell.kt`: `FollowPlayedPlaylists`; ter0/Greeting.kt tiles from albums and playlists.

### 0.7.0
- `subsonic/Models.kt` Artist: `roles` (OpenSubsonic). `search/SearchModel.kt`: local and server artists filtered by `performs` (ter0/TitleSearch.kt).
- `shared/core/.../theme/Themes.kt`: Ter0's label "0LEDpuccin" (stored name unchanged).

### 1.0.0
- Merged Octo's main of 2026-12-11 (commit 2fbdbe94): conflicts resolved in `ui/Menus.kt` (Discovery radio beside ter0's Sonic rows), `ui/Shell.kt` (Octo's new player overlay in the non-strip branch), `ui/SidePanels.kt` (RadioMixBar under ter0's two-line queue header). `PlayerStrip` takes `HazeState?`.
- Archived (gitignored `archive/`, tag `ter0-archive-mobile`): `:app` (Android), `ios/`, `fdroid/`, `.github/`. `settings.gradle.kts` no longer includes `:app`. `desktop/build.gradle.kts`: `FlowingLyricsText.kt` copied to `desktop/src/main/kotlin/app/winters/octo/player/` instead of synced from the Android app. `BlendSessionVectorsTest.theSwiftCopyHoldsTheSameVectors` removed (it read the iOS app).
- Octo extras switch (ter0/OctoExtras.kt, `Brand.OCTO_SWITCH`): `pages/HomeSectionsGroup.kt`, `pages/HomePage.kt` (offersSection), `ui/Menus.kt` (canDiscoveryRadio), `pages/SettingsPage.kt`/`SettingsIndex.kt`.
- `packaging/install.sh`: launcher and desktop entry set `MALLOC_ARENA_MAX=2`.

- Kept from the archive: `.github/workflows/desktop-installers.yml` (manual-only), since Octo's tests find the repo root by `.github/workflows` and check that file. `ColorLiteralsTest` no longer lists the archived `app` module; `LibraryJsonTest`'s artist has `roles`.

### 1.1.0
- Stats (ter0/Stats.kt, ter0/LastFm.kt): `StatsPeriod.Review`, `StatsSource`, Last.fm read-only client; `LastFmCard` in `pages/SettingsPage.kt` ListeningCards and `pages/SettingsIndex.kt`.
- Downloaded (ter0/Downloaded.kt): `Page.Downloaded` in `nav/Navigator.kt` (and its sidebar item), `ui/Shell.kt` page host, `queue/QueueNames.kt`, `ui/Sidebar.kt` place.
- Smart rules (`subsonic/NavidromeNative.kt` `smartPlaylistRules`; ter0/SmartPlaylists.kt `queryFromNavidrome`, `SmartRules`, `editSmartRules`): `ui/Menus.kt` playlist menu row; `SmartRules.Follow` in `ui/Shell.kt`.

### 1.2.0
- Stats reworked (ter0/Stats.kt `statsRange`, `ReviewHero`, ter0/LastFm.kt `lastFmStats(range)`); no new hooks.
- Mixes (ter0/Mixes.kt): `pages/HomePage.kt` adds `MixesShelf` after New releases.
- Updater (ter0/Updater.kt, `Brand.UPDATER`): `Main.kt` sets `Updater.quit = ::close`; `ui/Shell.kt` `Updater.Follow()`; `ter0/TitleButtons.kt` `TitleUpdateButton`.

### 1.2.1
- `ui/Sidebar.kt`: live lists filtered by `isNavidromeCopy`; `ui/LiveListParts.kt` row height and picture from `sidebarRows`.

### 1.2.2
- `pages/HomePage.kt` uses `ResumeRow` from `ter0/Greeting.kt` when `Brand.HOME_RESUME_ROW` is enabled. It shares the quick tiles' styling and uses the existing queue actions.

### 1.2.3
- `ter0/Updater.kt` uses `ControlHeight.M` for the title bar's Update button. No new Octo hooks.

### 1.2.4
- `ter0/Updater.kt` checks the public GitHub releases API with OkHttp,
  downloads the selected Linux archive and verifies its SHA-256 digest
  before handing off to the installer. No new Octo hooks.

### 1.2.5
- `system/SystemIntegration.kt` calls `ter0/Ter0Restart.kt` for tray
  restarts. `ter0/Updater.kt` uses the same helper after verification.
  It clears jpackage's launcher marker and starts a separate systemd
  user service when available, with a detached shell as fallback.
- `ui/Shell.kt` passes the app to `Updater.Follow` for the result notice.
  `pages/AboutRows.kt` uses `Updater.About` under `Brand.UPDATER`.
- `packaging/install.sh` stages the replacement, restores the previous
  app on a failed swap and requests a KDE menu refresh.

### 1.3.0
- `AppState.kt` owns the mix and review caches and clears them at sign-out.
  `ter0/Charts.kt` handles MusicBrainz matching and request pacing for
  `LastFm.kt` and `ListenBrainz.kt`. `ter0/Stats.kt` uses recording credits.
  Artist-page album membership is unchanged.
- `pages/SettingsPage.kt` and `pages/SettingsIndex.kt` register ListenBrainz
  and the mix preferences. `ter0/PlaylistSort.kt` persists them.
  `pages/SoundPage.kt` and `settings/SettingsStore.kt` use `Brand.PLAIN_PLAYBACK`
  for the Normal label and new-install default.
- `Brand.HOME_MIXES` enables `ter0/MixPage.kt`, `Mixes.kt` and `MixStore.kt`.
  `nav/Navigator.kt`, `queue/QueueNames.kt` and `ui/Shell.kt` route the
  new detail page. `ui/SidePanels.kt` shares the save-playlist form.
  `queue/Autoplay.kt` and `ter0/Sonic.kt` also exclude instrumentals.
- `ui/Common.kt`, `pages/Parts.kt`, `pages/HomePage.kt` and `pages/SearchPage.kt`
  use the cover controls in `ter0/SidebarLayout.kt`. `ter0/Greeting.kt`
  uses them on quick tiles and loads the bundled Outfit Bold font from
  `design/src/main/res/font`. The OFL ships in `design/licenses`.

### 1.3.7
- Under `Brand.ARTIST_EXTRAS`, `pages/ArtistPage.kt` and `ui/Menus.kt`
  use the selected Popular ranking for artist page Play. With AudioMuse
  available, `ter0/Sonic.kt` picks a local recording from that ranking
  or the artist's album tracks for Sonic Mix and path actions.

### 1.3.6
- Under `Brand.SEARCH_IN_TITLE_BAR`, `nav/Shortcuts.kt` binds search
  to Ctrl+F and supplies hints to `ui/Omnibox.kt` and `ui/Sidebar.kt`.
  `AppState.kt` preserves Settings search.
- Under `Brand.ARTIST_EXTRAS`, `pages/ArtistPage.kt` passes its existing
  album tracks to `ter0/ArtistSongs.kt`. Filter and sort belong to the
  navigation visit. `ui/SongTable.kt` lets # restore the album order there.

### 1.3.5
- Under `Brand.PLAYLIST_GRID`, `pages/HomePage.kt` and `ui/Sidebar.kt`
  share playlist rows and live list placement through `ter0/YourPlaylists.kt`.
  `nav/Navigator.kt`, `queue/QueueNames.kt` and `ui/Shell.kt` handle
  playlist folder visits. `pages/LibraryPages.kt` handles Favorites playback.
- `ui/Drag.kt` carries pin keys. `ter0/LocalFolders.kt` stores mixed pin
  order and handles drops for local folders. `AppState.kt` clears positions
  on unpin and `ter0/Backups.kt` remaps playlist IDs on restore.
- `ter0/Ter0Restart.kt` names the systemd user unit after the desktop
  entry so KDE can identify the player after tray restarts and updates.

### 1.3.4
- `ui/Sidebar.kt` separates Playlists navigation from folding under
  `Brand.PLAYLIST_GRID`. `ui/SidebarFolders.kt` offers local pinning.
  `ter0/LocalFolders.kt` keeps folder pins in folders.json in pin order
  within each parent, after individually pinned playlists.
- `ui/Common.kt` and `ter0/Greeting.kt` use `ter0/CardCover.kt` under
  `Brand.COVER_PLAY_BUTTON`. `pages/Parts.kt` passes album favorites and
  the optional Subsonic Album.userRating. Mix and sidebar covers keep
  their original play actions.
- `ui/InfoPanel.kt` and `ter0/CompactInfo.kt` hide gain, peaks and
  identifiers. `ter0/YearFolders.kt` hides the trailing AudioMuse
  `_automatic` marker before formatting playlist names.

### 1.3.3
- `Brand.PLAYLIST_GRID` enables See all on the Your playlists row in
  `pages/HomePage.kt`. The grid in `ter0/YourPlaylists.kt` shares the
  row's playlist order and cards. `nav/Navigator.kt`, `ui/Shell.kt`
  and `queue/QueueNames.kt` handle `Page.YourPlaylists` like a Home shelf.

### 1.3.2
- Existing hooks only. `ter0/Charts.kt` uses row counts and accepts
  a Last.fm-only fallback from `ter0/LastFm.kt`. `YearFolders.shown`
  formats separators after date handling.

### 1.3.1
- `library/LibraryStore.kt` gives each `LibraryIndex` a lazy `ChartLibrary`
  shared by Home and Stats when remote listening history is enabled.
- `pages/SettingsIndex.kt` indexes the greeting and sidebar controls and
  targets the correct rows for Last.fm, backups and Home options.
  `pages/HomePage.kt` uses `YearFolders.shown` for playlist cards.
- `ui/SongTable.kt` and `ui/Menus.kt` offer a single-song footer for
  `ter0/MixPage.kt` to show the mix explanation on hover. Other menu
  actions and multi-song selections keep their order.
- `ui/InfoPanel.kt` uses `ter0/CompactInfo.kt` under `Brand.COMPACT_INFO`
  to trim duplicate audio details and the routine server source label.
- `AppState.kt` clears pending cover playback on navigation or sign-out.
  `pages/AlbumPage.kt` and `pages/DetailPages.kt` pass the page's song
  response to `ter0/SidebarLayout.kt` for a single play on a cover click.
- `ter0/MixStore.kt` loads library mixes first and shares a background
  profile refresh. `ter0/MixPage.kt` defers changes while the pointer is
  on the shelf and `ter0/Mixes.kt` tracks opened mixes for the day.
- `ter0/Charts.kt` owns the bounded in-memory daily history in
  `ter0/ReviewHistory.kt`. `ter0/Stats.kt` shares it between periods in
  `ter0/LastFm.kt` and `ter0/ListenBrainz.kt`.

### 1.3.8

- The strip, `ui/NowPlayingBar.kt` volume popup and `system/MiniPlayer.kt`
  use `volumeColor` in `ter0/PlayerStrip.kt` behind `Brand.PLAYER_STRIP`.
- `shared/core/.../theme/Themes.kt` displays Ter0 as Midnight.
  `pages/SettingsIndex.kt` and `search/Commands.kt` use the visible theme
  labels from Brand for search.

### 1.3.9

- `pages/ThemeRow.kt` and both searches use `Brand.themeLabel` so Octo
  appears as Midnight. Ter0 keeps its own label, 0ledpuccin, and remains
  the default. Both stored names are unchanged.

### 1.3.10

- With `Brand.MINI_CONTROLS`, `ui/ThemeState.kt` keeps the active palette
  in the mini player and its station menu. `system/MiniPlayer.kt` uses
  accent icons, a background over artwork and a return button that uses
  the existing main window restoration action.

### 1.4.0

- `ter0/AutomaticPlayback.kt` checks tags and recording IDs behind
  `Brand.AUTOMATIC_FILTER`. `ter0/PlaylistSort.kt` saves the switch.
  `pages/SettingsPage.kt` and `pages/SettingsIndex.kt` expose it.
- `AppState.kt`, `SongActions.kt`, `queue/Autoplay.kt`, `ter0/Sonic.kt`,
  `ter0/Mixes.kt` and `ter0/MixPage.kt` filter generated queues.
  `library/LibraryStore.kt` indexes full songs by ID for sparse replies.
- `pages/GenrePages.kt`, `pages/DetailPages.kt`, `ter0/SidebarLayout.kt`
  `ui/SongTable.kt` and `ui/Menus.kt` distinguish genre and manual picks from generated lists.
  `player/PlayQueue.kt` keeps excluded entries for unshuffle.
  `queue/QueueKeeper.kt` preserves the full saved order and shared
  `playback/QueueSources.kt` remembers explicit selections.
- `pages/LiveListPage.kt` and `LiveListActions.kt` seed blank and starter
  live lists with editable genre rules that the smart playlist exporter supports.

### 1.4.1

- Zero Play replaces the desktop tile and transparent mark. `ter0/Ter0Icon.kt` scales the new 376-unit mark for title and tray buttons.

### 1.4.2

- Mix cards in `ter0/MixPage.kt` use a dedicated play button.
- `Brand.NAME`, `Ter0Words.kt` and the launcher display zer0play. Paths, package names and update assets keep their existing names.

### Android 1.2.2

- `app/.../catalog/ArtistCredits.kt`: `resolveTrackArtistCredits` trusts structured OpenSubsonic/tag `artists` metadata (`SourceTrackEntity.artists`, choosing the fullest copy with server copies ahead of device copies) whenever non-empty—including single-artist credits containing `&` (e.g. `Red Velvet - IRENE & SEULGI`)—so multi-artist `&` collaborations stay individually linked while single `&` artists are never split. When structured credits are absent, `resolveArtistCreditNames` checks for an exact local `artist` match before falling back to `splitArtistCreditNames`, which no longer splits on `&` and no longer fabricates `byName` credits from heuristic splits.
- `app/.../ui/album/AlbumScreen.kt`: `AlbumViewModel.artistCredits` delegates to `resolveAlbumArtistCredits` so album headers also prefer exact local artist matches and avoid splitting single `&` artists.
- `app/src/test/.../catalog/ArtistCreditsTest.kt`: unit tests covering single `&` artists, multi-artist `&` collaborations, mixed collaborations containing `&`, unindexed guests, fallback matching, and multi-copy selection.
