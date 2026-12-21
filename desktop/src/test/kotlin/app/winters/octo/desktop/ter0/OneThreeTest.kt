package app.winters.octo.desktop.ter0

import app.winters.octo.desktop.library.LibraryIndex
import app.winters.octo.desktop.library.librarySongsOfArtist
import app.winters.octo.desktop.nav.Page
import app.winters.octo.subsonic.Album
import app.winters.octo.subsonic.Artist
import app.winters.octo.subsonic.ArtistRef
import app.winters.octo.subsonic.Song
import app.winters.octo.subsonic.SonicMatch
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class OneThreeTest {
    private val day = LocalDate.of(2026, 3, 10)
    private val zone = ZoneId.of("America/New_York")
    private val now = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private val seed = Song("s", "Voice", artistId = "a", artist = "One", playCount = 30, musicBrainzId = "recording")
    private val release = Album("r", "Release", "One", "a", musicBrainzId = "release")
    private val singers = listOf(Artist("a", "One", musicBrainzId = "first"), Artist("b", "One", musicBrainzId = "second"))
    private val index = LibraryIndex(listOf(seed.copy(albumId = "r")), listOf(release), singers)

    @Test
    fun lastFmRowsShowTheirOwnCountsAndRetryUniqueNames() {
        val local = LibraryIndex(listOf(seed), listOf(release), singers.take(1))
        val artist = ChartEntry("One", "", 386, mbid = "other")
        val album = ChartEntry("Release", "One", 20, mbid = "group", artistIds = listOf("other"))
        val song = ChartEntry("Voice", "One", 1, mbid = "alternate", artistIds = listOf("other"))
        fun view(library: LibraryIndex) = lastFmView(listOf(artist), listOf(album), listOf(song), 19267, null, null, library)
        val stats = view(local)
        assertEquals(19267L, stats.plays)
        assertEquals("386 plays", stats.topArtists.single().sub)
        assertEquals("One · 20 plays", stats.topAlbums.single().sub)
        assertEquals("One · 1 play", stats.topSongs.single().sub)
        assertEquals(Page.Artist("a", "One"), stats.topArtists.single().open)
        assertEquals(Page.Album("r"), stats.topAlbums.single().open)
        assertEquals(seed, stats.topSongs.single().song)
        assertNull(view(index).topArtists.single().open)
        assertNull(view(index).topAlbums.single().open)
        assertNull(view(index).topSongs.single().song)
        assertNull(local.chartLibrary.album(album))
        val credits = listOf(singers.first(), singers.last().copy(roles = listOf("composer")))
        val withComposer = view(LibraryIndex(listOf(seed), listOf(release), credits))
        assertEquals(stats.topArtists.single().open, withComposer.topArtists.single().open)
        assertEquals(stats.topAlbums.single().open, withComposer.topAlbums.single().open)
        assertEquals(seed, withComposer.topSongs.single().song)
    }

    @Test
    fun noInstrumentalsAtAnyStage() {
        val tagged = listOf(
            seed.copy(id = "g", genres = listOf("Pop", "iNsTrUmEnTaL")),
            seed.copy(id = "m", genre = "Pop;Instrumentals"),
            seed.copy(id = "i", title = "Voice (Inst.)"),
            seed.copy(id = "j", title = "Voice [Instrumental Version]"),
            seed.copy(id = "l", title = "Voice - Instrumental"),
        )
        assertTrue(tagged.all { it.isInstrumental() })
        assertFalse(seed.copy(title = "Instinct").isInstrumental())
        val outsider = seed.copy(id = "other", playCount = 0)
        val safe = seed.copy(id = "ok", playCount = 1, musicBrainzId = "different")
        val songs = tagged + listOf(seed, outsider, safe)
        val all = LibraryIndex(songs, emptyList(), singers)
        val mixes = mixesOf(all, emptyList(), now)
        assertTrue(mixes.all { mix -> mix.seeds.none { it.isInstrumental() } })
        val matches = tagged.map { seed.copy(id = it.id) } + outsider.copy(genre = "Instrumental") + safe + safe
        assertEquals(listOf(safe), matches.mixSongs(all))
        for (kind in MixKind.entries) {
            val mix = Mix("mix", "One Mix", "", kind, listOf(seed, tagged.first()), day)
            val tracks = assembleMix(mix, songs.associateBy { it.id }, listOf(matches.map { SonicMatch(it, .9) }), now = now)
            assertTrue(tracks.all { it.song.id in setOf("ok", "s") })
            if (kind != MixKind.Rediscover) {
                assertEquals(1, tracks.count { it.song.id == "ok" })
                assertTrue(tracks.last().why.contains("Voice"))
            }
        }
    }

    @Test
    fun externalHistoryRotatesArtistsAndHeartsOnlyNudgeScores() {
        val songs = (1..20).map { seed.copy(id = "s$it", artistId = "a$it", playCount = it.toLong()) } +
            listOf(seed.copy(id = "second", artistId = "a1", playCount = 25), seed.copy(id = "new", playCount = 0))
        val library = LibraryIndex(songs, emptyList(), emptyList())
        val remote = MixListens(mapOf("s3" to 12L), mapOf("a9" to 30L))
        fun cards(date: LocalDate) = mixesOf(library, emptyList(), now, history = remote, day = date)
        val first = cards(day)
        assertEquals("s3", first.first().seeds.first().id)
        val ids = first.filter { it.kind == MixKind.Artist }.map { it.id }
        assertEquals(20, ids.distinct().size)
        assertEquals(listOf("artist:a1", "artist:a3", "artist:a9"), ids.take(3))
        assertEquals(ids, cards(day).drop(2).map { it.id })
        assertNotEquals(ids, cards(day.plusDays(1)).drop(2).map { it.id })
        assertEquals(1.0, preference(seed), .001)
        assertEquals(1.16, preference(seed.copy(userRating = 5, starred = "yes")), .001)
        assertEquals(.94, preference(seed.copy(userRating = 1)), .001)
        val old = seed.copy(id = "old", played = "2025-01-01T12:00:00Z")
        val dated = LibraryIndex(listOf(seed, old), emptyList(), singers)
        assertEquals(listOf(old), mixesOf(dated, emptyList(), now).single { it.kind == MixKind.Rediscover }.seeds)
    }

    @Test
    fun albumMembershipAndRecordingCreditsAreIndependent() {
        val guest = seed.copy(id = "guest", albumId = "r", artistId = "b", artists = listOf(ArtistRef("b", "One")))
        val library = LibraryIndex(listOf(guest), listOf(release), singers)
        assertEquals(listOf(guest), librarySongsOfArtist(library, "a", listOf(release)))
        assertEquals(Page.Artist("b", "One"), allTimeStats(library.songs).topArtists.single().open)
        assertEquals("artist:b", mixesOf(library, emptyList(), now).last().id)
        assertEquals("One · second", chartArtistNames(index)["b"])
        val match = index.chartLibrary
        assertNull(match.artist(ChartEntry("One", "", 1)))
        assertNull(match.song(ChartEntry("Voice", "One", 1, mbid = "another")))
        assertNull(match.song(ChartEntry("Voice", "One", 1, artistIds = listOf("second"))))
        assertEquals("s", match.song(ChartEntry("Alias", "Other", 1, mbid = "RECORDING"))?.id)
    }

    @Test
    fun chartLookupsFollowTheLibrarySnapshot() {
        val original = index.chartLibrary
        val row = ChartEntry("Alias", "Other", 1, mbid = "recording")
        assertSame(original, index.takingIn(emptyList(), emptyList()).chartLibrary)
        assertEquals("Voice", original.song(row)?.title)
        assertEquals(210_000L, original.averageDurationMs)

        val refreshed = index.takingIn(listOf(seed.copy(title = "New title", duration = 180)), emptyList())
        assertNotSame(original, refreshed.chartLibrary)
        assertEquals("New title", refreshed.chartLibrary.song(row)?.title)
        assertEquals(180_000L, refreshed.chartLibrary.averageDurationMs)
        assertNull(LibraryIndex(emptyList(), emptyList(), emptyList()).chartLibrary.song(row))
        assertEquals("Voice", original.song(row)?.title)
    }

    @Test
    fun artistPhotosRequireTheRightIdAndImageHost() {
        val url = "https://r2.theaudiodb.com/images/media/artist/thumb/test.jpg"
        val data = """{"artists":[{"strMusicBrainzID":"First","strArtistThumb":"$url","strArtistFanart":"https://invalid.example/image","strArtistFanart2":"$url"}]}"""
        assertEquals(listOf(url), artistPhotos(data, "first"))
        assertTrue(artistPhotos(data, "second").isEmpty())
    }

    private fun MockWebServer.reader(user: String = "music fan") =
        ListenBrainz(OkHttpClient(), user, url("/1/").toString(), RequestPace(0))

    private fun MockWebServer.payload(content: String) {
        enqueue(MockResponse.Builder().body("""{"payload":{$content}}""").build())
    }

    @Test
    fun listenBrainzReadsPublicChartsAndPreservesUnmatchedRows() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            assertTrue(runCatching { server.reader("").review(index, null) }.isFailure)
            assertEquals(0, server.requestCount)
            server.payload(""""count":45""")
            server.payload(""""artists":[{"artist_mbid":"first","artist_name":"One","listen_count":20},{"artist_mbid":"second","artist_name":"One","listen_count":7}],"total_artist_count":9""")
            server.payload(""""releases":[{"release_mbid":"release","release_name":"Alias","listen_count":25}]""")
            server.payload(""""recordings":[{"recording_mbid":"recording","track_name":"Alias","listen_count":11},{"recording_mbid":"other","track_name":"Voice","artist_name":"One","listen_count":8}],"total_recording_count":18""")
            val view = server.reader().review(index, null)
            assertEquals(45L, view.plays)
            assertEquals(9, view.artists)
            assertEquals(18, view.songs)
            assertNotEquals(view.topArtists[0].title, view.topArtists[1].title)
            assertEquals(Page.Artist("b", "One"), view.topArtists[1].open)
            assertEquals(Page.Album("r"), view.topAlbums.single().open)
            assertEquals("s", view.topSongs[0].song?.id)
            assertNull(view.topSongs[1].song)
            assertEquals(8L, view.topSongs[1].plays)
            assertEquals("https://musicbrainz.org/recording/other", view.topSongs[1].url)
            val calls = List(4) { server.takeRequest() }
            assertTrue(calls.all { it.method == "GET" && it.url.encodedPath.contains("/user/music%20fan/") && it.headers["Authorization"] == null })
            assertTrue(calls.drop(1).all { it.url.queryParameter("range") == "all_time" })
            server.payload(""""count":12""")
            repeat(3) { server.enqueue(MockResponse.Builder().code(204).build()) }
            server.payload(""""listens":[]""")
            val pending = server.reader().review(index, null)
            assertTrue(pending.chartsPending)
            assertEquals(12L, pending.plays)
        }
    }

    @Test
    fun missingChartsUseHistoryAndCombineTaggedAndUntaggedListens() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            server.payload(""""count":2""")
            repeat(3) { server.enqueue(MockResponse.Builder().code(204).build()) }
            server.payload(""""listens":[
                {"listened_at":200,"track_metadata":{"artist_name":"One","track_name":"Voice","release_name":"Release"}},
                {"listened_at":100,"track_metadata":{"artist_name":"ONE","track_name":"Voice","release_name":"Release",
                    "additional_info":{"artist_mbids":["first"],"recording_mbid":"recording","release_mbid":"edition"}}}
            ]""")
            val progress = mutableListOf<Long>()
            val view = server.reader().review(index, null) { done, _ -> progress.add(done) }
            assertEquals(listOf(0L, 2L), progress)
            assertFalse(view.chartsPending)
            assertEquals(1, view.artists)
            assertEquals(1, view.songs)
            assertEquals("One", view.topArtists.single().title)
            assertEquals(2L, view.topArtists.single().plays)
            assertEquals(2L, view.topAlbums.single().plays)
            assertEquals(Page.Album("r"), view.topAlbums.single().open)
            assertEquals(2L, view.topSongs.single().plays)
            assertEquals("s", view.topSongs.single().song?.id)
        }
    }

    @Test
    fun fanRecommendationsResolveLocalArtistsAndRemoveDuplicatesAndSelf() {
        val eunha = Artist("local-eunha", "Eunha")
        val umji = Artist("local-umji", "Umji")
        val suggestions = listOf(
            Artist("remote-eunha", "Eunha"),
            Artist("remote-umji", "Umji"),
            Artist("duplicate-umji", "UMJI"),
            Artist("remote-dowoon", "Dowoon"),
        )
        assertEquals(listOf(umji to true, suggestions.last() to false),
            fanRecommendations(eunha, suggestions, listOf(eunha, umji)))
    }

    @Test
    fun refreshReusesAllTimeHistoryAndCountsOnlyNewListens() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val cache = ChartCache()
            val reader = server.reader()
            suspend fun refresh() = cache.review(index, StatsSource.ListenBrainz, listOf("music fan"), null, true) {
                reader.review(index, null, history = it)
            }
            fun missingCharts(count: Int) {
                server.payload(""""count":$count""")
                repeat(3) { server.enqueue(MockResponse.Builder().code(204).build()) }
            }
            fun listen(at: Int) = """{"listened_at":$at,"track_metadata":{"artist_name":"One","track_name":"Voice"}}"""
            missingCharts(2)
            server.payload(""""listens":[${listen(200)},${listen(100)}]""")
            assertEquals(2L, refresh().plays)
            server.payload(""""count":2""")
            assertEquals(2L, refresh().plays)
            assertEquals(6, server.requestCount)
            server.payload(""""count":3""")
            server.payload(""""listens":[${listen(300)},${listen(200)}]""")
            assertEquals(3L, refresh().topSongs.single().plays)
            repeat(7) { server.takeRequest() }
            assertEquals("2", server.takeRequest().url.queryParameter("count"))
            server.payload(""""count":1""")
            server.payload(""""listens":[${listen(100)}]""")
            assertEquals(1L, refresh().topSongs.single().plays)
        }
    }

    @Test
    fun interruptedHistoryResumesBeforeTheOldestCompletedPage() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val reader = server.reader()
            val history = ReviewHistory()
            fun charts() {
                server.payload(""""count":1001""")
                repeat(3) { server.enqueue(MockResponse.Builder().code(204).build()) }
            }
            fun listen(at: Int) = """{"listened_at":$at,"track_metadata":{"artist_name":"One","track_name":"Voice"}}"""
            charts()
            server.payload(""""listens":[${(1001 downTo 2).joinToString(",") { listen(it) }}]""")
            server.enqueue(MockResponse.Builder().code(503).build())
            assertTrue(reader.review(index, null, history = history).chartsPending)
            server.payload(""""count":1001""")
            server.payload(""""listens":[${listen(1)}]""")
            val progress = mutableListOf<Long>()
            val view = reader.review(index, null, history = history) { done, _ -> progress.add(done) }
            assertEquals(listOf(1000L, 1001L), progress)
            assertEquals(1001L, view.topSongs.single().plays)
            repeat(7) { server.takeRequest() }
            assertEquals("2", server.takeRequest().url.queryParameter("max_ts"))
        }
    }

    @Test
    fun chartMatchingHandlesPunctuationAndAlternateEditions() {
        val artist = singers.first().copy(name = "Girl’s Group")
        val library = LibraryIndex(listOf(seed.copy(artist = artist.name)),
            listOf(release.copy(name = "28 Reasons", artist = artist.name)), listOf(artist))
        val album = ChartEntry("28 Reasons - The 1st Mini Album", "Girl's Group", 7, mbid = "alternate")
        val song = ChartEntry("Voice", "Girl's Group", 5, mbid = "alternate")
        val view = chartView(emptyList(), listOf(album), listOf(song), 7, null, null, library)
        assertEquals(Page.Album("r"), view.topAlbums.single().open)
        assertEquals("s", view.topSongs.single().song?.id)
        assertEquals(chartKey("LATE O' CLOCK"), chartKey("LATE O’ CLOCK"))
    }

    @Test
    fun listenBrainzMatchesReleaseGroupsPromotionalTitlesAndRemasteredCollaborations() {
        val single = Album("synk", "SYNK : PARALLEL LINE", "aespa", musicBrainzId = "local-release")
        val group = Album("group", "Local title", "Other", musicBrainzId = "local-pressing", musicBrainzReleaseGroupId = "group-mbid")
        val pressure = Song("pressure", "Under Pressure - Remastered 2011",
            artist = "Queen • David Bowie", musicBrainzId = "remastered-recording")
        val other = pressure.copy(id = "live", title = "Under Pressure (Live)", musicBrainzId = "live-recording")
        val library = LibraryIndex(listOf(pressure, other), listOf(single, group), emptyList()).chartLibrary
        val digital = ChartEntry("SYNK : PARALLEL LINE - Special Digital Single", "aespa", 822, mbid = "alternate-release")
        assertEquals("synk", library.listenBrainzAlbum(digital)?.id)
        assertEquals("group", library.listenBrainzAlbum(
            ChartEntry("Different edition title", "Other", 13, mbid = "another-pressing", releaseGroupId = "group-mbid")
        )?.id)
        assertEquals("pressure", library.listenBrainzSong(
            ChartEntry("Under Pressure", "Queen", 284, mbid = "original-recording")
        )?.id)
        assertNull(library.listenBrainzSong(ChartEntry("Under Pressure (Demo)", "Queen", 4)))
    }

    @Test
    fun listenBrainzPrefersTheNamedAlbumAndMatchesAnUnambiguousRecordingAlias() {
        val stayc = Artist("stayc", "STAYC")
        val girls = Artist("girls", "Girls’ Generation", musicBrainzId = "girls-mbid")
        val original = Album("original", "STEREOTYPE", stayc.name, stayc.id, musicBrainzId = "stereotype")
        val japanese = Album("japanese", "STAY ALIVE", stayc.name, stayc.id, musicBrainzId = "stay-alive")
        val originalSong = Song("song", "STEREOTYPE", albumId = original.id, artist = stayc.name, artistId = stayc.id)
        val alternateSong = Song("alternate", "STEREOTYPE (Japanese ver.)", albumId = japanese.id,
            artist = stayc.name, artistId = stayc.id, musicBrainzId = "japanese-song")
        val genie = Song("genie", "소원을 말해봐 (Genie)", artist = girls.name, artistId = girls.id, musicBrainzId = "local-genie")
        val library = LibraryIndex(listOf(originalSong, alternateSong, genie), listOf(original, japanese), listOf(stayc, girls))
        val album = ChartEntry("STEREOTYPE", "STAYC", 197, mbid = "stay-alive")
        val song = ChartEntry("STEREOTYPE", "STAYC", 197, mbid = "japanese-song", releaseId = "stay-alive")
        val alias = ChartEntry("Genie", "Girls' Generation", 40, mbid = "mapped-genie", artistIds = listOf("girls-mbid"))
        val view = chartView(emptyList(), listOf(album), listOf(song, alias), 237, null, null, library)
        assertEquals(Page.Album(original.id), view.topAlbums.single().open)
        assertEquals(listOf("song", "genie"), view.topSongs.map { it.song?.id })

        val plainGenie = genie.copy(id = "another", title = "Genie", musicBrainzId = "other-local-genie")
        val ambiguous = LibraryIndex(library.songs + plainGenie, library.albums, library.artists)
        assertNull(ambiguous.chartLibrary.listenBrainzSong(alias))
    }

    @Test
    fun calendarReviewsPageBackAcrossDaylightSavingAndKeepOutsideListens() = runBlocking {
        MockWebServer().use { server ->
            server.start()
            val range = checkNotNull(statsRange(StatsPeriod.Month, today = day))
            val from = range.fromMs(zone) / 1000
            val until = range.toMs(zone) / 1000
            fun listen(sec: Long) = """{"listened_at":$sec,"track_metadata":{"artist_name":"One","track_name":"Voice","release_name":"Release","mbid_mapping":{"artists":[{"artist_mbid":"second","artist_credit_name":"One"}],"recording_mbid":"other","release_mbid":"release"}}}"""
            server.payload(""""listens":[${(1..1000).joinToString(",") { listen(until - it) }}]""")
            server.payload(""""listens":[${listen(until - 1000)},${listen(from)},${listen(from - 1)}]""")
            val view = server.reader().review(index, range, zone)
            assertEquals(1001L, view.plays)
            assertEquals(1L, view.bars.first().second)
            assertEquals(1000L, view.bars.last().second)
            assertEquals(Page.Artist("b", "One"), view.topArtists.single().open)
            assertNull(view.topSongs.single().song)
            assertEquals("$until", server.takeRequest().url.queryParameter("max_ts"))
            assertEquals("${until - 1000}", server.takeRequest().url.queryParameter("max_ts"))
        }
    }

    @Test
    fun cacheIsScopedToTheAccountLibraryPeriodAndSource() = runBlocking {
        val cache = ChartCache()
        var runs = 0
        suspend fun read(user: String = "first", src: StatsSource = StatsSource.LastFm, lib: LibraryIndex = index, period: StatsRange? = null) =
            cache.review(lib, src, listOf(user), period) {
                runs++
                allTimeStats(lib.songs)
            }
        read()
        read()
        assertEquals(1, runs)
        read(src = StatsSource.ListenBrainz)
        read(period = statsRange(StatsPeriod.Year))
        read(user = "second")
        read(lib = LibraryIndex(emptyList(), emptyList(), emptyList()), user = "second")
        assertEquals(5, runs)
    }
}
