package vn.noteri.feature.calendar

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import vn.noteri.core.data.today.AgendaItem
import vn.noteri.core.data.today.agendaOrder
import vn.noteri.core.data.today.firstDate
import vn.noteri.core.data.today.lastDate
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/**
 * Calendar events by month. Months stay in memory once read, so going back to one shows it at once; a refresh keeps the old
 * events on screen until the new ones replace them.
 */
class EventMonths(private val load: suspend (LocalDate, LocalDate) -> Map<LocalDate, List<AgendaItem>>) {
    private val _events = MutableStateFlow<Map<LocalDate, List<AgendaItem>>>(emptyMap())
    val events: StateFlow<Map<LocalDate, List<AgendaItem>>> = _events.asStateFlow()
    private val fresh = HashSet<YearMonth>()
    private val lock = Mutex()
    @Volatile private var generation = 0

    /** Reads the months around [center] that are missing or out of date, in one query. */
    suspend fun show(center: YearMonth) = lock.withLock {
        val need = (-PREFETCH..PREFETCH).map { center.plusMonths(it) }.filter { it !in fresh }
        if (need.isEmpty()) return@withLock
        val gen = generation
        val from = need.first().atDay(1)
        val to = need.last().atEndOfMonth()
        val read = load(from, to)
        if (gen != generation) return@withLock // something was written meanwhile: whoever wrote it asks again
        _events.update { old -> old.filterKeys { it < from || it > to } + read }
        var m = need.first()
        while (m <= need.last()) { fresh += m; m = m.plusMonths(1) }
    }

    /** Marks everything as out of date (still shown) and reads the months around [center] again. */
    suspend fun refresh(center: YearMonth) {
        generation++
        lock.withLock { fresh.clear() }
        show(center)
    }

    /** Shows [new] in place of [old] right away, before the provider has been asked. [new] null = removed. */
    fun replace(old: AgendaItem, new: AgendaItem?, zone: ZoneId) {
        generation++
        _events.update { map ->
            val out = HashMap(map)
            days(old, zone).forEach { d -> out[d] = out[d].orEmpty().filterNot { it.eventId == old.eventId && it.begin == old.begin } }
            if (new != null) days(new, zone).forEach { d -> out[d] = (out[d].orEmpty() + new).agendaOrder() }
            out
        }
    }

    fun clear() { generation++; _events.value = emptyMap() }

    private fun days(e: AgendaItem, zone: ZoneId): Sequence<LocalDate> {
        val last = e.lastDate(zone)
        return generateSequence(e.firstDate(zone)) { it.plusDays(1) }.takeWhile { it <= last }
    }

    companion object { const val PREFETCH = 2L }
}
