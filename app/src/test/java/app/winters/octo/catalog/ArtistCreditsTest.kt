package app.winters.octo.catalog

import app.winters.octo.device.DEVICE
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class ArtistCreditsTest {
    private fun artist(id: String, name: String) = ArtistEntity(
        id = id,
        sourceId = "server:navidrome",
        name = name,
        searchKey = searchKey(name),
        sortKey = sortKey(name),
        albumCount = 1,
        songCount = 5,
        artwork = null,
    )

    private fun copy(sourceId: String, artists: String) = SourceTrackEntity(
        id = "$sourceId:1",
        sourceId = sourceId,
        nativeId = "1",
        title = "Monster",
        searchKey = "monster",
        sortKey = "monster",
        artist = "Red Velvet - IRENE & SEULGI",
        artistId = "$sourceId:a1",
        album = "Monster",
        albumId = "$sourceId:al1",
        trackNo = 1,
        discNo = 1,
        year = 2020,
        durationMs = 178_000,
        addedAt = 0,
        mimeType = "audio/flac",
        sizeBytes = 1000,
        artwork = null,
        uri = null,
        albumOrder = 0,
        relinkKey = "",
        genre = "",
        artists = artists,
    )

    @Test
    fun singleStructuredArtistWithAmpersandIsNotSplit() = runBlocking {
        val duo = artist("a1", "Red Velvet - IRENE & SEULGI")
        val seulgi = artist("a2", "SEULGI")
        val catalog = listOf(duo, seulgi)

        val resolved = resolveArtistCreditNames(
            structured = listOf("Red Velvet - IRENE & SEULGI"),
            hasCopies = true,
            fallbackId = duo.id,
            fallbackName = "Red Velvet - IRENE & SEULGI",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )

        assertEquals(listOf(ArtistCredit("a1", "Red Velvet - IRENE & SEULGI")), resolved)
    }

    @Test
    fun twoStructuredArtistsWithAmpersandDisplayStringStayTwoCredits() = runBlocking {
        val first = artist("a1", "Skrillex")
        val second = artist("a2", "Diplo")
        val catalog = listOf(first, second)

        val resolved = resolveArtistCreditNames(
            structured = listOf("Skrillex", "Diplo"),
            hasCopies = true,
            fallbackId = first.id,
            fallbackName = "Skrillex & Diplo",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )

        assertEquals(
            listOf(
                ArtistCredit("a1", "Skrillex"),
                ArtistCredit("a2", "Diplo"),
            ),
            resolved,
        )
    }

    @Test
    fun structuredCollabWithAmpersandInOneArtistNameKeepsBothIntact() = runBlocking {
        val duo = artist("a1", "Red Velvet - IRENE & SEULGI")
        val guest = artist("a2", "TAEYEON")
        val catalog = listOf(duo, guest)

        val resolved = resolveArtistCreditNames(
            structured = listOf("Red Velvet - IRENE & SEULGI", "TAEYEON"),
            hasCopies = true,
            fallbackId = duo.id,
            fallbackName = "Red Velvet - IRENE & SEULGI & TAEYEON",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )

        assertEquals(
            listOf(
                ArtistCredit("a1", "Red Velvet - IRENE & SEULGI"),
                ArtistCredit("a2", "TAEYEON"),
            ),
            resolved,
        )
    }

    @Test
    fun structuredUnindexedGuestKeepsByNameCredit() = runBlocking {
        val main = artist("a1", "Juice WRLD")
        val catalog = listOf(main)

        val resolved = resolveArtistCreditNames(
            structured = listOf("Juice WRLD", "The Weeknd"),
            hasCopies = true,
            fallbackId = main.id,
            fallbackName = "Juice WRLD & The Weeknd",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )

        assertEquals(
            listOf(
                ArtistCredit("a1", "Juice WRLD"),
                ArtistCredit("The Weeknd", "The Weeknd", byName = true),
            ),
            resolved,
        )
    }

    @Test
    fun fallbackWithoutStructuredCreditsPrefersExactArtistAndDoesNotSplitAmpersand() = runBlocking {
        val duo = artist("a1", "Angus & Julia Stone")
        val tyler = artist("a2", "Tyler, The Creator")
        val catalog = listOf(duo, tyler)

        val resolvedDuo = resolveArtistCreditNames(
            structured = emptyList(),
            hasCopies = true,
            fallbackId = duo.id,
            fallbackName = "Angus & Julia Stone",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )
        assertEquals(listOf(ArtistCredit("a1", "Angus & Julia Stone")), resolvedDuo)

        val resolvedTyler = resolveArtistCreditNames(
            structured = emptyList(),
            hasCopies = true,
            fallbackId = tyler.id,
            fallbackName = "Tyler, The Creator",
            lookupByKeys = { keys -> catalog.filter { it.searchKey in keys } },
        )
        assertEquals(listOf(ArtistCredit("a2", "Tyler, The Creator")), resolvedTyler)

        assertEquals(listOf("Above & Beyond"), splitArtistCreditNames("Above & Beyond"))
        assertEquals(listOf("GD&T.O.P"), splitArtistCreditNames("GD&T.O.P"))
        assertEquals(listOf("Drake", "Rihanna"), splitArtistCreditNames("Drake feat. Rihanna"))
        assertEquals(listOf("Metro Boomin", "Future"), splitArtistCreditNames("Metro Boomin, Future"))
    }

    @Test
    fun extractStructuredArtistNamesPicksFullestCopyOverCombinedDeviceTag() {
        val deviceCopy = copy(DEVICE, "Skrillex & Diplo")
        val serverCopy = copy("server:navidrome", "Skrillex\nDiplo")

        assertEquals(
            listOf("Skrillex", "Diplo"),
            extractStructuredArtistNames(listOf(deviceCopy, serverCopy)),
        )
    }
}
