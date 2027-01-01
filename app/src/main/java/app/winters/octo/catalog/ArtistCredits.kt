package app.winters.octo.catalog

import app.winters.octo.device.DEVICE

data class ArtistCredit(val id: String, val name: String, val byName: Boolean = false)

// Fallback separators when structured OpenSubsonic/tag `artists` are absent.
// Avoids splitting on `&` because single artists and duos frequently contain `&`
// in their canonical name (e.g. "Red Velvet - IRENE & SEULGI", "Angus & Julia Stone",
// "Above & Beyond"). Real multi-artist tracks joined with `&` carry separate entries
// in structured `artists` metadata and are resolved from there directly.
private val CreditSeparators = Regex("""\s+(?:•|feat\.?|ft\.?|featuring)\s+|\s*,\s+""", RegexOption.IGNORE_CASE)

/** Splits a display artist string into individual artist names when structured credits are absent. */
fun splitArtistCreditNames(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(CreditSeparators)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

internal fun extractStructuredArtistNames(copies: List<SourceTrackEntity>): List<String> {
    val ordered = copies.sortedBy { if (it.sourceId == DEVICE) 1 else 0 }
    return fullestCredit(ordered.map { splitLines(it.artists) })
        .distinctBy { searchKey(it).ifEmpty { it.lowercase() } }
}

internal suspend fun resolveArtistCreditNames(
    structured: List<String>,
    hasCopies: Boolean,
    fallbackId: String?,
    fallbackName: String?,
    lookupByKeys: suspend (List<String>) -> List<ArtistEntity>,
): List<ArtistCredit> {
    val fromStructured = structured.isNotEmpty()
    val names: List<String> = if (fromStructured) {
        structured
    } else {
        val raw = fallbackName?.takeIf { it.isNotBlank() }
        if (raw != null) {
            val fullKey = searchKey(raw)
            if (fullKey.isNotEmpty()) {
                val fullCandidates = lookupByKeys(listOf(fullKey))
                val fullMatch = fullCandidates.firstOrNull { it.id == fallbackId } ?: fullCandidates.singleOrNull()
                if (fullMatch != null) return listOf(ArtistCredit(fullMatch.id, fullMatch.name))
            }
            splitArtistCreditNames(raw)
        } else {
            emptyList()
        }
    }
    if (names.isEmpty()) {
        val id = fallbackId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val name = fallbackName?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(ArtistCredit(id, name))
    }
    val keys = names.map { searchKey(it) }.filter { it.isNotEmpty() }.distinct()
    val byKey = if (keys.isEmpty()) emptyMap() else lookupByKeys(keys).groupBy { it.searchKey }
    val resolved = ArrayList<ArtistCredit>(names.size)
    val seenIds = HashSet<String>()
    for (name in names) {
        val key = searchKey(name)
        val candidates = byKey[key].orEmpty()
        val match = candidates.firstOrNull { it.id == fallbackId } ?: candidates.singleOrNull()
        if (match != null && seenIds.add(match.id)) {
            resolved += ArtistCredit(match.id, match.name)
        } else if (fromStructured && candidates.isEmpty() && hasCopies && seenIds.add("credit:${key.ifEmpty { name.lowercase() }}")) {
            resolved += ArtistCredit(name, name, byName = true)
        }
    }
    if (resolved.isEmpty() && !fallbackId.isNullOrBlank() && !fallbackName.isNullOrBlank()) {
        resolved += ArtistCredit(fallbackId, fallbackName)
    }
    return resolved
}

/**
 * Resolves all credited artists for a track against the local `artist` table,
 * preserving credit order and falling back to [fallbackId]/[fallbackName].
 *
 * Trusts structured `artists` metadata (OpenSubsonic `song.artists` or file
 * `ARTISTS` tags) whenever present—even for a single artist—and only falls
 * back to string splitting when structured credits are absent and the full
 * display name does not match a known artist.
 */
suspend fun resolveTrackArtistCredits(
    catalog: CatalogDao,
    sourceDao: SourceDao,
    trackId: String,
    fallbackId: String?,
    fallbackName: String?,
): List<ArtistCredit> {
    val copies = sourceDao.copies(trackId)
    return resolveArtistCreditNames(
        structured = extractStructuredArtistNames(copies),
        hasCopies = copies.isNotEmpty(),
        fallbackId = fallbackId,
        fallbackName = fallbackName,
        lookupByKeys = catalog::artistsWithKeys,
    )
}

/**
 * Resolves credited artists for an album against the local `artist` table,
 * matching the full artist name first before falling back to string splitting.
 */
suspend fun resolveAlbumArtistCredits(
    catalog: CatalogDao,
    artistId: String,
    artistName: String,
): List<ArtistCredit> = resolveArtistCreditNames(
    structured = emptyList(),
    hasCopies = false,
    fallbackId = artistId,
    fallbackName = artistName,
    lookupByKeys = catalog::artistsWithKeys,
)
