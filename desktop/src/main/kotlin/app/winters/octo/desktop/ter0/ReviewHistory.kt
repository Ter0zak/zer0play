package app.winters.octo.desktop.ter0

import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.sync.Mutex

// Each ChartCache owns one history for its current library, profiles and time
// zone. Keep the two services separate and never store raw API responses.
internal class ReviewHistory {
    val lastFm = HistoryDays<Long>()
    val allTimeLock = Mutex()
    var allTimeChartsMissingUntil = Instant.EPOCH
    var allTimeBrainz: AllTimeHistory? = null
    val brainz = HistoryDays<List<ListenCredit>>(maxWeight = 40_000) { it.size }
}

// Track empty days too. Fetch adjacent missing days together, then publish
// only after the whole missing interval succeeds. All ends are exclusive.
internal class HistoryDays<T : Any>(
    private val maxWeight: Int = 730,
    private val now: () -> Long = System::currentTimeMillis,
    private val weight: (T) -> Int = { 1 },
) {
    private data class Saved<T>(val until: Long, val data: T)
    private val saved = LinkedHashMap<LocalDate, Saved<T>>()
    private var size = 0

    @Synchronized
    private fun known(day: LocalDate): T? = saved[day]?.takeIf { now() < it.until }?.data

    @Synchronized
    private fun keep(day: LocalDate, today: LocalDate, value: T) {
        val cost = weight(value)
        if (cost > maxWeight) return
        val lifetime = if (day < today) 86_400_000L else 300_000L
        val previous = saved.put(day, Saved(now() + lifetime, value))
        size += cost - (previous?.let { weight(it.data) } ?: 0)
        while (saved.size > 730 || size > maxWeight) {
            size -= weight(saved.remove(saved.keys.first())!!.data)
        }
    }

    @Synchronized
    fun invalidate(start: LocalDate, end: LocalDate) {
        saved.entries.removeAll { (day, entry) ->
            val remove = day >= start && day < end
            if (remove) size -= weight(entry.data)
            remove
        }
    }

    fun complete(start: LocalDate, end: LocalDate): List<T>? {
        val result = mutableListOf<T>()
        var day = start
        while (day < end) {
            result += known(day) ?: return null
            day = day.plusDays(1)
        }
        return result
    }

    suspend fun read(
        start: LocalDate, end: LocalDate, today: LocalDate, empty: T,
        fetch: suspend (LocalDate, LocalDate) -> Map<LocalDate, T>,
    ): Map<LocalDate, T> {
        val result = linkedMapOf<LocalDate, T>()
        val stop = minOf(end, today.plusDays(1))
        var day = start
        while (day < stop) {
            val hit = known(day)
            if (hit != null) {
                result[day] = hit
                day = day.plusDays(1)
                continue
            }
            var next = day.plusDays(1)
            while (next < stop && known(next) == null) next = next.plusDays(1)
            val loaded = fetch(day, next)
            while (day < next) {
                val value = loaded[day] ?: empty
                result[day] = value
                keep(day, today, value)
                day = day.plusDays(1)
            }
        }
        return result
    }
}
