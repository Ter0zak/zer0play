# ter0music changelog

The version shows in Settings > About. The middle number goes up for new
features, the last one for fixes.

## 1.6.1

- Fixed a Linux startup crash (`SIGSEGV` before launch after recent glibc
  updates, OpenJDK JDK-8380085) by replacing the native `jpackage` launcher
  with a direct POSIX shell launcher and keeping the bundled JVM binary at
  `lib/runtime/bin/ter0music`.

## 1.6.0

- Open each credited artist from the player or choose one under **Go to artist**
  in the track menu.

## 1.5.10

- **Fans also like** loads the same artist artwork as the artist page,
  including custom pictures uploaded to Navidrome.

## 1.5.9

- Artist pages and Play/Shuffle now include featured and compilation track
  credits alongside owned albums, sort albums by full release date, and match
  local library artists in "Fans also like" without duplicates or self-matches.
- Artist headers now support changing or resetting the artist picture on
  Navidrome from the hover button or right-click menu.
- Added an opt-in **Artist community data** toggle under Settings → Listening →
  ListenBrainz (read only) for ListenBrainz community rankings (with ranks,
  listen counts and retry) and MusicBrainz artist details.
- Improved ListenBrainz chart matching across release groups, promotional,
  deluxe and remastered titles, language versions and alternate recording
  credits, while avoiding redundant empty All-time chart lookups.
- Added a **Retry all downloads** action in Settings → Offline when downloads
  fail.

## 1.5.8

- ListenBrainz All time reuses completed counts, adds new listens and
  resumes interrupted downloads during the same session. Refreshing the
  current week, month or year reuses older cached days.
- Charts match more library albums and songs across punctuation differences,
  alternate recording IDs and numbered album subtitles. Artists sharing a
  name now use numbers instead of MusicBrainz IDs in remote charts.

## 1.5.7

- ListenBrainz reviews combine imported and tagged plays when the artist,
  album or song matches unambiguously. Albums can open a matching library
  edition when ListenBrainz reports a different release ID.
- All time builds missing ListenBrainz charts from public listening history
  and shows progress. Large imports can take several minutes.
- Refresh reloads ListenBrainz history, including previously viewed dates.

## 1.5.6

- **Mix & Playlist header downloads**: added a Download button directly to
  Mix and Playlist headers to keep songs offline or remove downloads in one
  click.
- **Playlist folder offline downloads**: right-clicking a playlist folder now
  includes **Keep offline** / **Remove downloads** for all playlists inside
  the folder.

## 1.5.5

- **New palettes & OLED mode**: replaced the 5 non-OLEDpuccin Desktop themes
  with **Cherry**, **Abyss**, **Ember**, **Saffron**, and **Bloom**, and added
  a persistent **OLED mode** toggle in Settings → Look for pure `#000000`
  backgrounds on dark themes without losing ambient cover washes.
- **Integrated folder icons**: removed the opaque grey box behind sidebar
  playlist folder icons in favor of a larger, borderless accent-tinted icon.

## 1.5.4

- **3-way queue actions**: **Play next** inserts at the top of *Next from you*,
  **Add to queue** appends to the end of *Next from you* (before the album or
  playlist's remaining tracks), and **Play last** appends to the very end of
  the queue.

## 1.5.3

- **Album & Artist star ratings**: added interactive 5-star ratings beside the
  heart on Album and Artist pages, a **Rating** submenu in Album and Artist
  context menus (cards, `...` buttons, header artwork, and Stats), and
  right-click menus on Album covers and Artist pictures.

## 1.5.2

- **Mixes icon**: updated the shared Mixes / Sonic Mix icon to the new
  continuous audio waveform + 4-point sparkle mark across Desktop and Android.

## 1.5.1

- **App icon**: updated the zer0play Desktop and Android icons (launcher,
  tray, window, and splash screen) to the new interlocking `0▶` mark.

## 1.5.0

- **zer0play releases**: Desktop GitHub Release archives and AppImages are now
  published under `zer0play-<version>-linux-x64.{tar.gz,AppImage}`.
- **Full-screen player**: added the colorful AudioMuse Mix star button beside
  the heart, and centered the `i` inside the Info icon.
- **Song info & Queue**: stripped `YY` / `YY_MM` prefixes on *In playlists*
  chips to match sidebar labels, and fixed queue time estimates whenever a
  single upcoming track has an unknown duration.

## 1.4.19

- **Song info panel**: trimmed redundant metadata rows (Title, Artist, Album,
  Album artist, Composer, Track, Disc, Added) and added clickable **In
  playlists** chips to jump straight to any playlist containing the track.
- **Discovery links**: added "Playlists featuring this artist" on Artist pages
  and "Similar albums" ranked by shared genre on Album pages.
- **Queue**: Up Next header now displays remaining queue time alongside track
  count.
- **Updater bridge**: Desktop updater now accepts both `ter0music-` and
  `zer0play-` release archives and tags so future releases can switch cleanly
  to `zer0play-` filenames.

## 1.4.18

- **New app icon**: updated the zer0play Desktop and Android icons to the
  AudioMuse Mix Star mark with its pastel gradient.
- **Mixes & bottom bar**: colored the sidebar Mixes star, removed the outer
  circle on Album/Artist Mix buttons for a larger star, added the Mix star
  inline after Stars and Heart in the bottom player bar, and made the cover,
  title, artist, and album all right-clickable.
- **Visual & playback polish**: gradual 3/4/5-star rating glow, full-size
  cover lightbox when clicking Album or Playlist artwork, smooth fade-out on
  auto-dismissing playlist notices, background playlist-membership indexing
  for cold right-click checkmarks, OpenSubsonic ReplayGain fallback gain, and
  removed the unused Radio icon on Artist pages.
- **Linux & What's New**: once-per-update What's New dialog, expanded KDE
  tray menu (Favorite, Start Mix with star icon, Toggle Mini-Player), MPRIS
  artwork and seek polish, Dolphin "Open With" audio MIME types, and Linux
  `.AppImage` published alongside `.tar.gz`.

## 1.4.17

- **AudioMuse Mix**: updated the AudioMuse Mix icon to the new star-soundwave
  mark with gradient button styling across Desktop and Android.
- **Persistence & reliability**: back up corrupt profile files before
  recovering, harden the desktop release CI workflow, and fix `install.sh`.
- Retarget remaining repository URLs and user-facing strings to **zer0play**.

## 1.4.16

- Validate backup contents before restoring them.
- Export the Last.fm API key only when explicitly selected.
- Save local folders and playlist ordering atomically to protect them from interrupted writes.

## 1.4.15

- **Full player**: rating stars under the artist, flush with the title and
  artist words and sized with the heart, keeping the soft four-star glow and
  the Mocha Pink five-star glow; the heart shines pink when liked, as in the
  bottom bar; Play/Pause is the bar's Mocha Pink squircle scaled up, its
  triangle optically centered.
- **Search**: genres are searchable from the main search bar and the omnibox,
  with their own filter and the genre's covers and counts in the results.

## 1.4.14

- Liked hearts across tracklists, the bottom player bar, and Album/Artist
  headers now shine with a Mocha Pink (`#F5C2E7`) tint and subtle pink glow,
  matching 5-star ratings.

## 1.4.13

- **Bottom player bar**: Play/Pause is now a solid Mocha Pink squircle with a
  black icon, and active Shuffle, Repeat, Lyrics, and Queue toggles use a
  minimal Mocha Pink icon + 4 dp dot underneath (keeping the quality badge
  unchanged).
- **Bottom-bar star ratings**: Added the interactive 5-star rating bar beside
  the Favorites heart with soft 4-star glow and Mocha Pink 5-star glow.
- **Stats**: Renamed the `Navidrome` source tab to **Local**, and replaced the
  Month period arrows with a `< Month Year ▾ >` chip opening a pitch-black
  3×4 month-grid popover with a year stepper.
- **Toast notifications**: Restyled to opaque pitch-black `#08080A` with a
  `#3B2D38` hairline border and formatted playlist names (`YY_MM`,
  `_automatic`, `YY HoF`).

## 1.4.12

- **Album headers** with multiple credited artists now render each artist as
  an individually clickable link (e.g., `CHUU · Heize`).
- **Add to playlist picker** now displays a high-visibility Mocha Pink check
  badge beside a fixed-width right-aligned song count column so counts stay
  vertically aligned.

## 1.4.11

- **Add to playlist picker** now shows a Mocha Pink checkmark beside the
  song count for cached playlists that already contain the selected song(s),
  and formats playlist names for display (`YY_MM`, `_automatic`, `YY HoF`).

## 1.4.10

- **Flat 0ledpuccin controls**: `GlazeRound`, `GlazeCapsule`, and `GlassField`
  search/input bars now use crisp flat tonal surfaces (`#F5C2E7` solid pink
  for primary Play/Resume actions, `#18181C` + `#2A2630` border for secondary
  actions, `#101013` + `#1E1D23` border for search fields) with zero glow.
- **Pitch-black context menus**: Right-click menus now render on an opaque
  `#08080A` card with a `#3B2D38` hairline border, `#1E1C22` dividers, and
  Style B hover pills (`#1E1D24` + Mocha Pink text/icons).
- **Stats**: Added a Refresh button (bypassing the chart cache and skipping
  empty remote results) and right-click context menus on Top Artists, Top
  Albums, and Top Songs rows.
- **"Add to last playlist"** now formats the playlist name for display.

## 1.4.9

- Moved **Mixes** into the **Library** sidebar group (at the top, above
  Songs) so it can be reordered or hidden in **Settings → Appearance →
  Sidebar** just like other Library items.

## 1.4.8

- Added a dedicated **Mixes** entry at the top of the sidebar (including in
  collapsed icon-rail mode) opening the new **Mixes** grid page with a
  header Refresh button.
- Updated active sidebar navigation rows to Style B (solid `#1E1D24` tonal
  pill with Mocha Pink icon and label, zero glow).

## 1.4.7

- Artist pages now open immediately from Navidrome's core artist/album data,
  while external biography, similar artists, and top songs load
  asynchronously in the background (with an 8s timeout and a 100-entry
  session cache for instant revisits).

## 1.4.6

- The audio engine's stream requests now identify as **zer0play Desktop**
  instead of `Octo` on Navidrome's Players page.
- Queue sync now ignores `zer0play Desktop` (and legacy `ter0music` / `Octo`)
  as its own device so it doesn't offer "Pick up where you left off" for
  desktop's own playback.
- Updated system tray tooltips, tray Quit label, and issue lookup User-Agent
  to use `zer0play`.

## 1.4.5

- Navidrome now sees this player as **zer0play Desktop** instead of
  `Octo` or `ter0music`, and ListenBrainz / HTTP requests identify as
  `zer0play/`.
- Home's "Pick up where you left off" banner now shows legacy `ter0music`
  or `Octo` device names as `zer0play`.

## 1.4.4

- Segmented controls (such as Queue | Lyrics | Info) now use a crisp
  tonal surface with Mocha Pink text and no glow or checkmark.
- Album pages now include an **AudioMuse Mix** button in the header when
  AudioMuse is enabled, seeding from up to 4 eligible tracks on the album.

## 1.4.3

- Artist Mix photos from TheAudioDB are now cached on disk for 14 days so
  they appear immediately on launch without re-querying every restart.
- Playlists named `YY HoF` (such as `25 HoF`) now display as `HoF 2025`
  without changing the name stored on Navidrome.
- **Settings → Folders and order** adds portable **Export / Import folders & pins**
  (`zer0play-layout-v1` JSON) to share folders and pinned playlists with
  zer0play for Android.
- **Songs** sorted by **Rating** or **Year** now show section headings and
  quick-jump chips at the top of the table.

## 1.4.2

- Click a mix cover or title to browse it. Use the play button to start listening.
- The app is now called zer0play. Your existing installation and settings carry over.

## 1.4.1

- Zero Play is the new desktop icon in the launcher, title bar and tray.
  The app name and settings stay the same.

## 1.4.0

- **Settings → Playback → Skip tagged tracks** is on by default. Shuffle,
  generated mixes, radio and autoplay skip tracks with Instrumental,
  Interlude or Nonstop Mix in any genre slot. Change the switch before
  starting a new queue. Mixes still recognize instrumental version names
  while the switch is on.
- Automatic queues keep one copy of a recording when different releases
  share a recording MusicBrainz ID or ISRC. Albums, genre pages, direct
  playback and manual queue additions keep your own choices.
- New live lists start with three removable genre exclusions. Keep
  **Match all** to apply all three. **Save to Navidrome** carries those
  rules into a smart playlist. Existing playlists stay as they are.
- The player filters AudioMuse results locally, including Play on
  playlists ending in `_automatic`. This leaves server playlists intact.

## 1.3.10

- The mini player follows your theme and accent. The top buttons have a
  background over cover art so you can see them on busy covers.
- Click the outward arrows in the top right to return to the main player.
  This replaces the × button. Escape still works.

## 1.3.9

- The default black and pink theme is **0ledpuccin**. The separate theme
  previously shown as ter0music is **Midnight**. Your colors stay the same.

## 1.3.8

- The volume bar gradually takes on your accent color as you turn it up.
  At full volume it matches the accent exactly, including in the mini player.
- The default black theme is now called **Midnight**. Your saved theme
  and accent stay the same.

## 1.3.7

- On artist pages, **Play** queues the full Popular list in the selected
  order. Shuffle still uses the full catalog. If Popular is empty, Play
  uses the artist's albums.
- Open the artist's **⋯** menu to start a Sonic Mix or a path with
  AudioMuse. The menu shows the starting song, skipping instrumentals.
  Choose **Path to here** on another artist or song to finish the path.

## 1.3.6

- Press **Ctrl+F** to open search from any music page. Settings keeps
  its own search. Ctrl+K is unbound.
- On an artist page, search within **All songs** and click Title, Album,
  Year, Plays, the heart or Length to sort. Click again to reverse the
  order. Click **#** to restore the original album order.

## 1.3.5

- Home and the Playlists grid follow the sidebar sort. Favorites stays
  first. Open a folder in the grid and use Back to return.
- Drag pinned playlists and folders into your preferred order in the
  sidebar or grid. Nested folders stay inside their parent.
- Tray Restart and the updater now identify the player to KDE System
  Monitor by name. When upgrading from 1.3.4, use tray Restart once
  after installation to switch to the new restart helper.

## 1.3.4

- Click **Playlists** in the sidebar to browse the full grid. The arrow
  beside it expands or collapses the list independently.
- Right-click a local playlist folder or year folder to pin it to the top.
  Nested folders stay inside their parent.
- On album and playlist cards, click the round Play button to open and
  play. The rest of the cover opens the page without changing playback.
  Hover over an album to see its saved heart and rating when available.
- Info hides track and album gain, peaks, ISRCs and recording IDs.
  ReplayGain playback is unchanged.
- AudioMuse playlist names hide the trailing `_automatic` marker in the
  player. Server names and scheduled cleanup stay intact.

## 1.3.3

- When your playlists fill more than one row on Home, choose **See all**
  to browse the full grid. Pinned playlists stay first. Click a title to
  open a playlist or its cover to start playing. Back returns you to
  your spot in the grid.

## 1.3.2

- Stats shows each artist, album and song's own play count on Last.fm
  and ListenBrainz. The overall total stays at the top.
- Last.fm charts can find more music you own when MusicBrainz IDs
  differ. They check names and credits after ID matching and ignore
  composer-only duplicates when identifying a performer.
- Playlist names show spaces in place of underscores throughout Home,
  the sidebar, search and playlist pages. Monthly folders still use
  the original dates. Names on your server stay unchanged.

## 1.3.1

- Search Settings for “name” or “welcome” to change your Home greeting.
  Search also finds sidebar controls and goes to the right rows for
  Last.fm, backups and Home options.
- Home hides date prefixes on playlists when year folders are enabled.
- Hover over “Why this song?” at the bottom of a mix song’s menu to see
  the explanation. Clicking it closes the menu.
- Info leaves more room for Sounds like and About the artist by removing
  repeated audio details.
- Opening and playing an album or playlist now shares one song request.
  Home shows library mixes while profile history loads and waits until
  the pointer leaves the shelf before rearranging them.
- Home and Stats reuse MusicBrainz lookups. Last.fm and ListenBrainz
  reviews reuse listening history for overlapping dates.

## 1.3.0

- Open a mix to see the songs, filter them, shuffle, refresh or save a
  copy as a Navidrome playlist. Right-click a song for “Why this song?”
- Click a mix, album or playlist cover to open it and start playing.
  Click the name to look inside without changing your queue.
- Daily Mix, Discover Mix, Rediscover Mix and rotating artist mixes fill
  the width of Home. See all opens the rest. Mixes skip instrumentals
  and give likes and ratings a small say.
- Home has a new greeting, playlist-style gradients and rotating artist
  photos. Choose the history source or turn off TheAudioDB photos in
  Settings → Home → Your mixes.
- Add a public ListenBrainz username in Settings → Plays and sync for
  charts and calendar reviews. Stats keep songs outside your library and
  use MusicBrainz IDs to tell artists apart. Navidrome handles scrobbling.
- Last.fm reviews can load several parts together. Returning to a recent
  review reuses the results.
- Normal in Between songs means gapless playback. It keeps recorded
  silence intact. Existing playback choices are preserved.

## 1.2.5

- Tray → Restart opens the player again. Updates use the same restart
  fix and briefly show the new version when the window comes back.
- Check for updates anytime in Settings → About. A small spinner shows
  when the app is downloading or installing an update.
- The installer prepares the new copy before replacing the old one and
  refreshes KDE's app menu to help the icon appear sooner.

## 1.2.4

- Updates now come directly from public GitHub releases. You can use the
  Update button without installing GitHub CLI or signing in to GitHub.
  The player stays open until the download is verified and unpacked.

## 1.2.3

- The Update button is a little shorter so its outline has room above
  and below it in the title bar.

## 1.2.2

- On Home, “Pick up where you left off” now lines up with the album and
  playlist tiles, with even spacing above and below. Use Resume to load
  the saved queue or × to dismiss the suggestion.

## 1.2.1

- A smart playlist edited with "Edit smart rules" no longer shows a second,
  smaller copy under Favorites (that was the live list used for editing);
  the playlist itself stays where it was. Live lists follow the sidebar
  size setting too.

## 1.2.0

- **Every period is a review now** (Stats): Last 7 days, Month, Year and
  All time each open with their top artist, top album and top song as big
  cards, the busiest day or month, and a bar for each day or month. Month
  and Year have arrows to step back ("October 2026", "2025"). Year in
  review is simply Year. With Last.fm, the same calendar months and years
  come from your scrobbles (Last.fm Pro isn't needed).
- **Your mixes** on Home (with AudioMuse): a Daily mix from what you've
  played lately, and a mix for each of your most played artists, each from
  their songs plus what sounds like them. Made fresh on each click.
- **Update button**: when a newer ter0music is on GitHub, an Update button
  shows in the title bar; it quits, installs the new version and starts it
  again (for the installed copy, with the `gh` app signed in).

## 1.1.0

- **Year in review** (Stats › Year in review): this year so far, with your
  top artist up large, song of the year, plays per month (the busiest
  lit), and your top artists, albums and songs.
- **Last.fm stats**: put your Last.fm username and API key in Settings ›
  Plays and sync › Last.fm (read only), and Stats gets a "Navidrome /
  Last.fm" switch: your Last.fm top artists, albums and songs for the last 7
  days, 30 days, 12 months or all time, and Year in review from Last.fm too.
  What's in your library opens or plays here; the rest opens on Last.fm.
  Only the public API key is used, so nothing is ever written to Last.fm.
- **Downloaded** (sidebar › Your music): everything kept on this computer,
  how much space it takes, Play and Shuffle; it plays without a connection.
  Keep music with right-click › Download / Keep offline, or Settings ›
  Streaming and downloads.
- **Edit smart rules**: right-click a Navidrome smart playlist made
  elsewhere › Edit smart rules opens its rules in ter0music's editor;
  right-click › Update on Navidrome saves them back to the same playlist.

## 1.0.0

The first official version.

- **Octo's latest fixes merged** (27 changes from Octo's main line since
  1.15.1): closed memory leaks in the graphics and caches, steadier
  playback and audio engine, and Octo's Radio mix bar.
- **Less memory**: the launcher and menu entry cap the system's memory
  pools for the app (`MALLOC_ARENA_MAX=2`), which usually saves 100 MB or
  more.
- **Octo server extras switch** (Settings › Home): Made for you, the mixes,
  Charts, stations and Discovery radio are hidden unless it's on (or you're
  signed in to an Octo server), since Navidrome leaves them empty.
- **Desktop only**: Octo's Android and iOS apps, F-Droid files and release
  workflows moved out of the repo (kept in the tag `ter0-archive-mobile`).
- **README** rewritten for ter0music, with screenshots.

## 0.7.0

- **No composers in search**: names that only wrote, produced or
  arranged songs (Navidrome lists them as artists too) are left out of
  search's artists; the people who sing or play stay.
- The theme is called **0LEDpuccin** (your choice of it is kept).

## 0.6.9

- **Kanji and Chinese in lyrics**: Japanese lines are read through a
  Japanese dictionary, so kanji get romaji too ("kimi ga suki", with は read
  "wa"); Chinese lines get pinyin with tones ("nǐ zǒng shì"). The
  dictionary loads only while a song's lyrics are being worked out.
- **Home tiles**: four albums played lately on top, four playlists below
  (the ones you played lately; changed lately until there are four), with
  more room under the greeting.
- **Fans also like**: one row as before; the artists you don't have are
  dimmed in it, say "Not in your library" and open on Last.fm. The separate
  name list is gone.
- **Songs with several artists**: each name opens its own artist.
- The Discord icon in Settings follows the theme like the other icons.

## 0.6.8

- **Home greets you**: "Good afternoon, ter0zak" (or "Up late…?" at night),
  with eight albums you played lately as tiles under it, and a little more
  room between shelves. The name is your Navidrome account's unless you set
  one in Settings › Home › Greeting.
- **New releases**: one row, then Show more.
- **Stars**: click the stars in any song list to rate (hover to preview;
  click the same rating again to clear it), as in Feishin.
- **Fans also like** also lists artists you don't have, dimmed, under
  "Not in your library"; a click opens them on Last.fm.
- The player bar's panel buttons follow the panel: Queue, Lyrics, Info.
- The Discord icon in Settings is pink.
- AudioMuse confirmed working (the plugin needed its API token).

## 0.6.7

(Numbers 0.5.1 to 0.6.6 skipped on purpose.)

- **Cover size**: Settings › Appearance › Covers › Cover size: Small,
  Medium or Large cards on Home, Search and artist pages.
- **The liked heart is the accent pink** in the ter0music theme.
- **AudioMuse menu rows fit** ("Sonic mix", "Path to here" without the
  long notes), and when Navidrome can't reach AudioMuse the message says so
  (and where to look) instead of "found nothing".
- **Installable from GitHub**: each release carries the built app and
  `install.sh` (app in ~/.local/opt, a launcher, the app-menu entry, which
  also names it properly in the task manager and System Monitor).

## 0.5.0

- **AudioMuse-AI** (through your Navidrome plugin): right-click a song ›
  **Sonic mix** plays it, then the songs that *sound* most like it;
  **Start a path here** on one song, then **Path to here** on another plays
  the songs that bridge the two. The Info panel lists what it **Sounds
  like**, with how close (a click plays from there). Only shown when
  Navidrome says it can.
- **Full release dates everywhere**: albums with only a DATE tag (no
  ORIGINALDATE) now show and sort by their whole date too, read from
  Navidrome's own album records.
- **Stats**: a click on "Show top 50" beside Top artists / albums / songs
  lists them all, in order.
- **File windows** now wear your Plasma theme.
- Search's Top result has no dark card; the queue's summary has a little
  room above its buttons.

## 0.4.9

- **Discord status**, as Feishin has it: Settings › System › Discord ›
  "Show what you're playing". Your friends see "Listening to" the song (or
  the artist, or ter0music; your pick), the artist and album, the cover and
  the artist's photo (found on Deezer or iTunes by name, so nothing from
  your server leaves this computer), and the time bar. Off until you turn
  it on.

## 0.4.8

- **Search like Spotify** when what you type names an artist: the Top
  result card beside their four most played songs, then Artists (them and
  the artists like them in your library: "fans also like"), then their
  albums, newest first, then playlists.
- **Search's playlists** show their names as the sidebar does ("Dramatic
  February", not "25_02 Dramatic February").
- **Folders**: a playlist row's top half drops above it, the bottom half
  below it, whichever way you drag, so you can land right between a folder
  and the playlist under it.
- **Backup button** in the title bar (the folder, beside Refresh): Export a
  backup / Import a backup.
- **Roomier sidebar**: Settings › Appearance › Sidebar › Playlist size:
  Compact (as before), Comfortable (new default) or Large.
- **Queue panel**: the summary has a line of its own, the buttons sit under
  it. "Upcoming songs cleared" (with Undo) leaves after 4 seconds.
- **New releases on Home**: two rows, then Show more; a switch in Settings ›
  Home › New releases.
- **Artist pages**: an artist with only singles/EPs (or only albums) shows
  "Releases" too, sorted by full release date; Popular shows 8 songs.
- **Stats** lists read down: 1–5 on the left, 6–10 on the right.
- **File windows** (playlist covers, backups, imports) are Plasma's own Qt
  ones, through kdialog.

## 0.4.7

- **Most played on Home** says how many plays each album has ("103 plays")
  in place of its year.

## 0.4.6

- **Romanized lyrics**: under each Korean line, the same line in Latin
  letters ("사랑해 너를" → "saranghae neoreul"); Japanese lines too when
  they're written in kana only (lines with kanji would need a dictionary,
  so they're left alone). Lyrics that come with their own romanization keep
  it. Switch: Settings › Lyrics › "Romanize Korean and Japanese lyrics".

## 0.4.5

- **Header fade**: the top of an album's, artist's or playlist's page is
  washed in the main colour of its cover (the artist's picture, or their
  first album's), fading into the black, as in Spotify and Sonor. A
  playlist with the designed cover keeps the plain page (its colours are
  its own); one with an uploaded picture gets the wash.

## 0.4.4

- **About the artist** at the foot of the Info panel (Sonor's Now Playing
  card): the artist's picture and name (a click opens their page), a heart
  for the artist, and their biography, a few lines with Read more showing
  all of it.

## 0.4.3

- **Smart playlists on Navidrome**: right-click a live list (New → Live
  list, or Save as live list from a filter) › **Save to Navidrome**. Its
  rules become a Navidrome smart playlist, which Navidrome keeps filled and
  every app sees (Symfonium too). Edit the rules here, then **Update on
  Navidrome**. Favorite, rating, plays, year, genre, artist, album, title,
  format, length, bitrate, BPM, date added and last played carry over, with
  the order and the limit; what can't (typed words, "lossless", "never
  played") is named in the message.

## 0.4.2

- **New releases on Home**, at the top: the newest albums of the artists
  you hearted (or of the whole library while you've hearted none), by
  their **full release date**, shown on each card ("May 27, 2024"; "Apr
  2021" or "2021" when the tags only say that much). Navidrome reads the
  whole date from your files' DATE tag; Octo only showed the year.

## 0.4.1

- **Stats page** (sidebar › Your music › Stats): your plays, hours listened,
  songs and artists, then your top 10 artists, albums and songs. "All
  time" uses Navidrome's play counts from every device (Symfonium too);
  "This year", "This month" and "Last 7 days" use the plays logged on this
  computer, which started when ter0music first played. Play and Shuffle
  play your top songs; a click on a song plays from it, on an artist or
  album opens it.
- **Romanized search**: typing in Latin letters finds names written in
  Hangul or Japanese kana: "jeon somi" finds 전소미, "jisoo" 지수,
  "yorushika" ヨルシカ. Kanji and Chinese characters still need to be
  typed as they are.
- The backup card says where the daily copies really are.

## 0.4.0

- **The player is a strip along the bottom**, Sonor's way, under the
  sidebar, the page and the panel: the cover and the song on the left (title,
  artist, and the album on its own line, then the heart), the controls over
  the progress line in the middle, and on the right the quality, Lyrics,
  Queue and Info, the volume (always a line now; click the speaker to mute)
  and More. In a narrow window the panels move into More.
- **Queue buttons**: Autoplay (lit while on), Clear upcoming and Remove
  played sit on the queue's summary line; Ctrl+Z brings cleared songs back.
- **Playlist covers from the app**: on a playlist's page, hover the cover
  for a picture button (choose a JPEG, PNG, WebP or GIF; it goes up to
  Navidrome, so Symfonium shows it too) and, once it has one, a bin to go
  back to the made cover. Right-click the cover for the same two.
- **Backup of folders and order**: Settings › Across your devices ›
  Folders and order: Export saves your folders, custom order and
  ter0music's settings to a file; Import puts them back, finding playlists
  by name if their ids changed. A copy is also kept each day, the last 14,
  in the settings folder's backups (the card says where).
- **Sidebar your way**: right-click Songs, Albums, Artists, Genres, Library
  health, Recently played, Recently added or Favorites to move it up or
  down, or hide it. Settings › Appearance › Sidebar shows hidden ones again
  and resets the order. A group with everything hidden goes away.
- **A playlist's cover in the sidebar plays it** (a play sign shows over it
  under the pointer); the name still opens it.
- **Search like Spotify**: the search box sits in the middle of the top bar
  (Ctrl+K still reaches it), and what you type shows on the Search page as
  you type, with All / Songs / Albums / Artists / Playlists. Typing an
  artist's name puts the artist first as the **Top result**, with Play. The
  list under the box keeps your recent searches and the > commands.
- **Artist page**: "Popular" in place of Top songs, with a switch: Mixed
  (Last.fm's ranking and your own plays together, the default), Yours (your
  most played) or Last.fm. "Fans also like" in place of Similar artists.
  About moves to the foot of the page, with Read more and links to Last.fm,
  MusicBrainz (when Navidrome knows the artist's id) and Spotify.

## 0.3.3

- **Folders, the way you'd expect**: drop a playlist (or a folder) between
  other playlists and it goes to their level: among the top-level ones it
  leaves its folder, among a folder's it joins that folder. The top part of
  a folder's row drops just above the folder; the rest drops into it.
  Outside Custom order the row lights instead of showing a line, since only
  the folder changes.
- **Playlist pages** no longer say "By ter0zak" or Private/Public; Settings ›
  Appearance › Covers › "Show who made a playlist" brings them back.

## 0.3.2

- **Playlist folders**, kept by the app (Navidrome keeps none): "+" ›
  New folder, right-click a playlist › Move to folder, drag playlists onto
  a folder, right-click a folder to rename or delete it. Folders can be
  dragged too: onto another folder to go inside it, onto the Playlists
  title to go back to the top, or (in Custom order) between playlists.
  Nothing changes on Navidrome or in Symfonium.
- **Year folders are real folders now**: filled by name, but a playlist you
  move by hand stays where you put it, and a year folder you delete isn't
  made again.
- **Fix**: dragging in Custom order no longer forgets the playlists inside
  a closed folder.
- **Artists in rounded squares**; Settings › Appearance › Covers › "Round
  artist pictures" brings the circles back.
- **Refresh button** at the top right: Refresh reads playlists and the
  library again; Scan for new music has Navidrome look for new files, then
  refreshes when it's done.
- The scrollbar no longer covers the Playlists "+".

## 0.3.1

- **Monthly playlists by year**: "26_04 April Change Up" shows as "April
  Change Up" in a 2026 folder ("26 HoF" as "HoF", "26_12" as "December").
  Only in the app; the names on Navidrome stay. Switch in the sort menu.
- **Releases on one shelf**: an artist's albums, singles, EPs, compilations
  and live releases together, newest first; "Split by type" beside the
  shelf's title goes back to Octo's shelves.
- **Page headers** like Spotify's, Sonor's and Feishin's: a bigger picture,
  Play and Shuffle right under the name, the filters on their own line.
- The sidebar has no Home row (the logo is Home) and no Folders row.

## 0.3.0

- **ter0music theme**, the new default: OLED black, white words, and
  Catppuccin Mocha's Pink as the accent (Mauve and Flamingo beside it). The
  ambient glow keeps its blur, in pink and mauve while nothing plays. Put in
  place once; Settings > Appearance still offers Octo's themes.
- **Home logo**: ter0music's mark and name at the top left on every page;
  a click goes Home, out of Settings or the full player too.
- **Favorites as a playlist**: at the top of the sidebar's playlists with
  its own cover (a pink heart), and a playlist's header on its page.
- **Your own playlist covers**: a cover uploaded in Navidrome (0.61 and
  later) shows in the app; playlists without one keep the designed cover.
- **Scrobble glow** now hugs the bar as the toolbar's lyric glow does, and
  follows it as it grows under the pointer.
- The playlist sort menu's last row fits: "Save as custom order".

## 0.2.2

- **Scrobble glow**: once a song counts as a play (half the song or four
  minutes, as Last.fm counts), the played part of the progress bar turns to
  the accent with one soft glow, and keeps a faint one to the song's end.
- **Window snapping with KDE**: dragging the title bar or an edge is handed
  to KWin, so dragging to the top of the screen maximizes, to a side tiles,
  with KWin's own previews.
- **Tidal colours on the quality badge**: gold for hi-res (24-bit, or above
  48 kHz), teal for CD quality (16-bit at 44.1 or 48 kHz), grey for lossy.
  A converted song keeps its colour, with the card's rate after it in grey.

## 0.2.1
- **Custom order is locked:** dragging arranges playlists only while the sort
  is Custom, so another sort never changes it. "Make this the custom order"
  starts it from the order shown.
- **Sort either way:** click the sort in use again to turn it around (A to Z /
  Z to A, newest / oldest first...); the direction shows beside it. "Reverse"
  is always in the menu too.
- **Player bar:** "Artist · Album" under the title, each its own link.
- **Sound and Settings** moved to the top right, in the title bar.
- **Quality badge** in the player bar, after Tidal's: the song's format
  ("FLAC 24/96") in the accent when the sound card runs at the song's own rate,
  or "FLAC 16/44.1 → 48" when another app holds the card at another rate.
  It reads the card's real rate; hover for the details.

## 0.2.0
- **Custom playlist order:** drag playlists in the sidebar (several at once with
  Ctrl or Shift), with a line showing where they land. "Custom" joins the sort menu.
- **Play counts go up as you listen:** the Plays column, the Info panel and
  sorting by plays update the moment a play counts, as Navidrome does.
- **Songs play at their own sample rate:** 44.1, 48, 96 kHz… instead of
  everything converted to 48 kHz. A short gap only when the rate changes.
  Needs PipeWire's allowed rates (set up 2026-12-12).
- **Maximize respects the Plasma panel:** the title bar's maximize button asks
  KWin, like Meta+Shift+Up, instead of covering the panel.
- Version numbers are ter0music's own (this file).

## 0.1.0
- Rebranded from Octo Player: name, icon, About credit, own settings folder,
  no self-updates.
- Native KDE tray: right-click menu (song, Play/Pause, Next, Previous, Open,
  Mini player, Restart, Quit), no white border, left click shows or hides,
  middle click plays or pauses, the wheel changes the volume.
- Close to tray on by default.
- Playlist sort button: name, recently updated, recently created, most songs.
- Live (internet) radio hidden; crash reports go to ter0music's own repository.
