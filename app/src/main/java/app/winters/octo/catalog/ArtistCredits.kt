package app.winters.octo.catalog

data class ArtistCredit(val id: String, val name: String, val byName: Boolean = false)

private val CreditSeparators = Regex("""\s+(?:•|feat\.?|ft\.?|featuring)\s+|\s*[,&]\s+""", RegexOption.IGNORE_CASE)

/** Splits a display artist string into individual artist names when structured credits are absent. */
fun splitArtistCreditNames(raw: String): List<String> {
    if (raw.isBlank()) return emptyList()
    return raw.split(CreditSeparators)
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .distinct()
}

/**
 * Resolves all credited artists for a track against the local `artist` table,
 * preserving credit order and falling back to [fallbackId]/[fallbackName].
 */
suspend fun resolveTrackArtistCredits(
    catalog: CatalogDao,
    sourceDao: SourceDao,
    trackId: String,
    fallbackId: String?,
    fallbackName: String?,
): List<ArtistCredit> {
    val copies = sourceDao.copies(trackId)
    val structured = copies.flatMap { splitLines(it.artists) }.distinct()
    val names: List<String> = if (structured.size > 1) {
        structured
    } else {
        val split = fallbackName?.let(::splitArtistCreditNames).orEmpty()
        if (split.size > 1) split else structured.ifEmpty { split }
    }
    if (names.isEmpty()) {
        val id = fallbackId?.takeIf { it.isNotBlank() } ?: return emptyList()
        val name = fallbackName?.takeIf { it.isNotBlank() } ?: return emptyList()
        return listOf(ArtistCredit(id, name))
    }
    val keys = names.map { searchKey(it) }.filter { it.isNotEmpty() }.distinct()
    val byKey = if (keys.isEmpty()) emptyMap() else catalog.artistsWithKeys(keys).groupBy { it.searchKey }
    val resolved = ArrayList<ArtistCredit>(names.size)
    val seenIds = HashSet<String>()
    for (name in names) {
        val key = searchKey(name)
        val candidates = byKey[key].orEmpty()
        val match = candidates.firstOrNull { it.id == fallbackId } ?: candidates.singleOrNull()
        if (match != null && seenIds.add(match.id)) {
            resolved += ArtistCredit(match.id, match.name)
        } else if (candidates.isEmpty() && copies.isNotEmpty() && seenIds.add("credit:$key")) {
            resolved += ArtistCredit(name, name, byName = true)
        }
    }
    if (resolved.isEmpty() && !fallbackId.isNullOrBlank() && !fallbackName.isNullOrBlank()) {
        resolved += ArtistCredit(fallbackId, fallbackName)
    }
    return resolved
}
