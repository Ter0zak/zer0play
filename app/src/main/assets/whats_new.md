## 1.2.2

- Fixed Now Playing and track artist credits splitting single artists containing `&` (such as `Red Velvet - IRENE & SEULGI` or `Angus & Julia Stone`) by trusting structured OpenSubsonic/tag `artists` metadata directly while keeping multi-artist `&` collaborations individually linked.

## 1.2.1

- Open credited artists from your local library and credited tracks before calling the server.
- Named online artist links now pass the artist name hint for faster local matching, and slow server artist lookups time out after 8 seconds with a Retry option.

## 1.2.0

- Tap individual credited artists in Now Playing, or choose one from **Go to artist** in a track’s long-press menu.

## 1.1.10

- **Track-only artists in the library**: server syncs now retain artists who only appear on individual song credits (without owning an album), and library merging keeps those artists and their song counts instead of dropping them.
- **Local artist routing & pre-resync fallback**: opening an online artist link (including similar-artist links matched by server-scoped ID) routes directly to the local artist page when available. If you have not run a full resync yet, any credited tracks already in your library remain visible and playable from the artist page instead of showing *Not in your library*.

## 1.1.9

- **Artist track credits & similar artists**: artist pages now include tracks where the artist is credited alongside other artists, and similar-artist links match library artists by ID first without duplicate or self entries.
- **Retry all failed downloads**: added a **Retry all downloads** button on the Downloads screen whenever failed downloads are present so you can re-queue them together in one tap.

## 1.1.8

- **Background offline downloads**: added a `dataSync` foreground service with a silent live progress notification so downloads keep running with the screen off even when music is paused.
- **End-to-end 24-bit/float DSP**: upgraded the deck audio pipeline (DSP, speed changes, silence skipping, resampling, and mixing) to 32-bit float so 24-bit tracks keep full precision without 16-bit down-conversion.

## 1.1.7

- **Hi-Res USB audio (Android 14+)**: negotiates supported USB DAC/dongle mixer formats (preferring 96 kHz, with automatic fallback when unplugged) so Hi-Res tracks aren't forced down to 48 kHz on supported USB-C dongles.
- **Live quality badge**: reports the actual active AudioTrack output sample rate and updates live on USB plug/unplug.

## 1.1.6

- **New palettes & OLED mode**: replaced the 5 non-0ledpuccin themes with **Cherry**, **Abyss**, **Ember**, **Saffron**, and **Bloom**, and added a persistent **OLED mode** toggle in Settings → Appearance → Theme for pure `#000000` backgrounds on dark themes.
- **Unified Mix header**: replaced the text buttons and hid "Downloaded only" on Mix pages in favor of clean circular **Download**, **Refresh**, and **Save as playlist** buttons matching Playlists and Desktop.
- **Long-press downloads**: hold any Album, Playlist, or Playlist Folder to **Keep downloaded** or **Remove download(s)** directly from the menu.
- **Cleaner top edge**: removed the frosted top status-bar blur band across all screens.

## 1.1.5

- **Integrated folder icons**: removed the opaque box behind playlist folder icons for a cleaner, larger accent-tinted folder icon.

## 1.1.4

- **3-way queue actions**: **Play next** plays right after the current track, **Add to queue** appends to the end of *Next from you* (before the rest of the album or playlist), and **Play last** appends to the very end of the queue.

## 1.1.3

- Long-pressing any Album or Artist now includes **Rate** so you can set or clear 1–5★ ratings right from the menu.

## 1.0.4

- The AudioMuse Mix Star has a new look on the splash screen and in Now Playing.
- Now Playing has a cleaner layout, smoother cover-color transitions, and a subtle play/pause artwork animation. Up next shows the remaining queue time.
- Artist pages have full-bleed artwork and links to playlists featuring the artist. Album pages suggest similar releases from your library by genre.
- Adding a song already in a playlist shows a duplicate warning.
- Downloads shows offline, audio cache, and cover cache sizes, with one-tap cache clearing. Download directly from playlist and mix headers, or filter Songs and mix tracks to downloads.
- Playback settings offer optional Bluetooth auto-resume.

**Your mixes**, **romanized lyrics**, **Android Auto covers & star ratings**, and **5-star ratings on Artist & Album pages**.

## Home & Mixes

- **Your mixes.** Daily Mix, Discover Mix, Rediscover Mix, and rotating Artist Mixes powered by AudioMuse and your listening history, with optional TheAudioDB artist photos.
- **New from artists you love.** Top shelf on Home sorted by full Navidrome release dates.

## Now Playing & Lyrics

- **Romanized lyrics.** Inline romanization for Hangul, Hiragana, Katakana, and CJK in both synced and plain lyrics (toggleable in Settings → Lyrics).
- **Seamless lyrics dock.** Edge-to-edge gradient bottom dock with a scrubbable top progress bar and swipe-to-skip.
- **AudioMuse Similar songs.** Playable Similar Songs right in Now Playing, with duplicate filtering and an instrumental/tagged-track skip toggle in Settings → Playback.
- **Swipeable mini-player & zero-flash back.** Swipe left/right on the mini-player to skip tracks, and return straight to Now Playing without flashing Home underneath.

## Library, Artists & Albums

- **Artist pages.** Unified horizontal Releases row, 5-song top list, Appears On shelf, and per-artist clickable links on multi-artist tracks and albums.
- **5-star Artist & Album ratings.** Interactive tap-and-drag star ratings right beside the Favorites heart, synced with Navidrome.
- **Bidirectional song swipe & snappy playlists.** Swipe right for Play Next or left for Add to Queue, and instant Add to Playlist dismissal.
- **Auto year folders & portable layout sync.** Automatic `YY_MM` / `YY HoF` year folders and `zer0play-layout-v1` JSON folder & pin export/import in Settings → Backup and restore.

## Android Auto

- **Fast custom & generated covers.** Serves custom Navidrome playlist covers first and renders designed gradient & mix covers instantaneously with disk caching.
- **Star ratings while driving.** Displays track stars in Android Auto metadata and adds a one-tap Star cycle button (`0 → 4★ → 5★ → 0`).
