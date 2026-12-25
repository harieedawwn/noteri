package vn.noteri.feature.calendar.drag

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import java.time.LocalDate

/** A new event being drawn on the hour grid. */
@Immutable data class Draft(val day: LocalDate, val start: Int, val end: Int)

/** What the calendar does when a gesture ends or something needs to be felt. */
interface DragCallbacks {
    fun canWrite(): Boolean
    fun lifted()
    fun ticked()
    fun refused(why: Refusal)
    fun dropped(item: DragItem, to: Landing)
    fun drafted(d: Draft)
    fun openDay(day: LocalDate)
}

/**
 * The one long-press gesture of all calendar views: an item is picked up, an empty hour starts a new event, a day opens its
 * sheet. It lives above the pagers, so turning a page never interrupts it. Positions are relative to [HitTargets.container].
 */
@Stable
class CalendarDrag(private val hourPx: Float, private val callbacks: () -> DragCallbacks) {
    val hits = HitTargets()
    var held by mutableStateOf<DragItem?>(null)
        private set
    /** Where it lands if released now; its box on screen is [landRect]. */
    var landing by mutableStateOf<Landing?>(null)
        private set
    var landRect by mutableStateOf<Rect?>(null)
        private set
    /** True from the release until the card has settled into [landRect]. */
    var settling by mutableStateOf(false)
        private set
    var draft by mutableStateOf<Draft?>(null)
        private set
    var refusedKey by mutableStateOf<String?>(null)
        private set
    /** Counts refusals so the same item can shake twice. */
    var refusals by mutableStateOf(0)
        private set
    val shake = Animatable(0f)
    var x by mutableFloatStateOf(0f)
        private set
    var y by mutableFloatStateOf(0f)
        private set
    /** Finger down and holding an item or a draft. */
    var active by mutableStateOf(false)
        private set
    /** Top of the hour grid inside the body, set by the hours view, so scrolling starts below its header. */
    var hoursTop by mutableFloatStateOf(0f)

    /** The finger has left the spot where it pressed. Until then nothing lands, scrolls or turns a page. */
    var travelled by mutableStateOf(false)
        private set
    private var pressed = Offset.Zero

    val heldKey: String? get() = held?.key
    private var grabMin = 0f
    private var place: HitNode? = null
    private var placeRect = Rect.Zero
    private var placeTop = 0f

    /** Long press at [p]. True = the gesture is ours until the finger lifts. */
    fun lift(p: Offset): Boolean {
        clear()
        x = p.x; y = p.y; pressed = p
        val cb = callbacks()
        when (val t = hits.at(p)) {
            is HitTarget.Item -> {
                val why = t.item.refusal(cb.canWrite())
                if (why != null) { refusedKey = t.item.key; refusals++; cb.refused(why); return true }
                pickUp(t.item, p)
                cb.lifted()
            }
            is HitTarget.Hours -> {
                find(p)
                val start = draftStart(minuteAt(p.y))
                draft = Draft(t.day, start, start + DRAFT_MIN); active = true
                landRect = rectOf(start, DRAFT_MIN)
                cb.lifted()
            }
            is HitTarget.AllDay -> cb.openDay(t.day)
            is HitTarget.Day -> cb.openDay(t.day)
            HitTarget.Panel, null -> return false
        }
        return true
    }

    private fun pickUp(item: DragItem, p: Offset) {
        held = item; active = true
        find(p)
        val start = item.start
        // Grabbed on the timeline: keep the finger at the same spot of the block. From a chip or a row: hold it by its first quarter hour.
        grabMin = if (start != null && place?.target is HitTarget.Hours) minuteAt(p.y) - start else STEP_MIN.toFloat()
        landing = Landing(item.day, start)
    }

    fun move(p: Offset) {
        if (!active) return
        x = p.x; y = p.y
        if (!travelled) { if ((p - pressed).getDistance() < hourPx * STEP_MIN / MIN_PER_HOUR) return; travelled = true }
        retarget(force = false)
    }

    /** Works out the landing again; [force] after a scroll or page turn, when the boxes moved under a still finger. */
    fun retarget(force: Boolean) {
        if (!active || !travelled) return
        if (force || place?.isAttached != true || !placeRect.contains(x, y)) find(Offset(x, y))
        val d = draft
        if (d != null) {
            if ((place?.target as? HitTarget.Hours)?.day != d.day) return
            val end = draftEnd(d.start, minuteAt(y))
            if (end != d.end) { draft = d.copy(end = end); callbacks().ticked() }
            landRect = rectOf(d.start, end - d.start)
            return
        }
        val item = held ?: return
        val next = when (val t = place?.target) {
            is HitTarget.Hours -> Landing(t.day, if (item is DragItem.OfEvent && item.event.allDay) null else dropStart(minuteAt(y) - grabMin, item.start, item.duration))
            is HitTarget.AllDay -> Landing(t.day, if (item is DragItem.OfTodo) null else item.start)
            is HitTarget.Day -> Landing(t.day, item.start)
            else -> return
        }
        landRect = if (place?.target is HitTarget.Hours && next.start != null) rectOf(next.start, item.duration) else placeRect
        if (next != landing) { landing = next; callbacks().ticked() }
    }

    fun drop() {
        val d = draft
        val item = held
        val to = landing
        active = false
        when {
            d != null -> callbacks().drafted(d) // stays drawn until the form closes
            travelled && item != null && to != null && landRect != null -> { settling = true; callbacks().dropped(item, to) }
            else -> clear()
        }
    }

    /** The system took the gesture away: nothing changes. */
    fun cancel() = clear()

    fun clear() {
        held = null; landing = null; landRect = null; settling = false; draft = null; active = false
        place = null; placeRect = Rect.Zero; travelled = false
    }

    fun shaken() { refusedKey = null }

    private fun find(p: Offset) {
        val n = hits.place(p) ?: return // over the gutter or a header: the last place still counts
        place = n
        placeRect = hits.visible(n) ?: Rect.Zero
        placeTop = hits.full(n)?.top ?: 0f
    }

    private fun minuteAt(py: Float): Float = (py - placeTop) / hourPx * MIN_PER_HOUR

    private fun rectOf(start: Int, duration: Int): Rect {
        val full = place?.let { hits.full(it) } ?: return placeRect
        val top = full.top + start / MIN_PER_HOUR * hourPx
        return Rect(full.left, top, full.right, top + maxOf(duration, STEP_MIN).coerceAtMost(DAY_MIN - start.coerceAtLeast(0)) / MIN_PER_HOUR * hourPx)
    }

    private fun Rect.contains(px: Float, py: Float) = px >= left && px < right && py >= top && py < bottom

    private companion object { const val MIN_PER_HOUR = 60f }
}
