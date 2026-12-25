package vn.noteri.core.data.settings

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.combine
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PenGrips
import vn.noteri.core.model.PenOffset

private val Context.inkStore by preferencesDataStore("ink", produceMigrations = { listOf(GripMigration(it)) })

/** Per-tool brush choice. */
data class BrushPref(val argb: Int, val size: Float)

/**
 * Where the tool dock sits: [edge] −1 left, 0 bottom, +1 right, [TOP], or [FLOAT] away from the edges; [frac] 0..1 along
 * that edge (left to right at the bottom and top, top to bottom on the sides). Floating: [frac] across, [fracY] down.
 * Stored per orientation as `edge:frac` or `3:frac:fracY`.
 */
data class DockPos(val edge: Int = 0, val frac: Float = 0.5f, val fracY: Float = 0.5f) {
    /** Only the side docks are columns. */
    val vertical get() = edge == -1 || edge == 1
    fun encode() = if (edge == FLOAT) "$edge:$frac:$fracY" else "$edge:$frac"

    companion object {
        const val TOP = 2
        const val FLOAT = 3

        fun parse(s: String?): DockPos {
            val p = s?.split(':') ?: return DockPos()
            val e = p.getOrNull(0)?.toIntOrNull()?.let { if (it in -1..FLOAT) it else it.coerceIn(-1, 1) } ?: return DockPos()
            val f = p.getOrNull(1)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f
            return if (e == FLOAT) DockPos(e, f, p.getOrNull(2)?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 0.5f) else DockPos(e, f)
        }
    }
}

/** Everything the editor input pipeline and tool dock read ("Viết và vẽ" settings). */
data class InkSettings(
    /** Offsets in effect for the grip in use and the screen rotation now, taken from [stylusGrips] / [fingerGrips]. */
    val stylusOffset: PenOffset = PenOffset.Identity,
    val fingerOffset: PenOffset = PenOffset.Identity,
    val drawWithFinger: Boolean = false,
    /** Off until a stylus is first seen (not everyone starts with a pen); the user's own choice always wins. */
    val palmRejection: Boolean = false,
    val stylusSeen: Boolean = false,
    /** 0 = crisp (default) … 1 = very smooth. Maps to brush epsilon. */
    val smoothing: Float = 0f,
    val brushes: Map<InkTool, BrushPref> = emptyMap(),
    val recentColors: List<Int> = emptyList(),
    /** Colours the user kept with "Lưu màu hiện tại"; unlike [recentColors] they stay until removed. */
    val savedColors: List<Int> = emptyList(),
    val eraserSize: Float = 16f,
    /** Eraser popup: "Cả nét" (true, whole strokes) or "Từng phần". */
    val eraserWhole: Boolean = true,
    /** "Hít căn chỉnh": 0 off, 1 medium, 2 strong ([vn.noteri.feature.editor.select.SnapLevel] ordinal). */
    val snap: Int = 1,
    /** Multi-finger tap mapping, see `GestureMap` ("" = defaults). */
    val gestureMap: String = "",
    val dockPortrait: DockPos = DockPos(),
    val dockLandscape: DockPos = DockPos(),
    /** False until the user drags the landscape dock: phone landscape then defaults to the left edge (P32). */
    val dockLandscapeSet: Boolean = false,
    /** "Chế độ mượt" (Cài đặt → Hiệu năng): lighter caching and chrome for slow devices; ink quality never drops. */
    val smooth: Boolean = false,
    /** "Giữ bút để nắn hình": snap a stroke to a line or shape when the pen rests at its end. Off by default. */
    val holdToShape: Boolean = false,
    val stylusGrips: PenGrips = PenGrips(),
    val fingerGrips: PenGrips = PenGrips(),
    /** Surface.ROTATION_* the offsets above belong to. */
    val rotation: Int = 0,
    /** Favourite pens, order and hidden tools; null until the user changes something. */
    val dock: DockLayout? = null,
) {
    fun grips(stylus: Boolean) = if (stylus) stylusGrips else fingerGrips
}

class InkPrefs(private val context: Context) {
    val flow: Flow<InkSettings> = combine(context.inkStore.data, DisplayRotation.flow(context)) { p, rotation ->
        val stylus = PenGrips.parse(p[STYLUS_GRIPS]) ?: PenGrips()
        val finger = PenGrips.parse(p[FINGER_GRIPS]) ?: PenGrips()
        val m = context.resources.displayMetrics
        InkSettings(
            stylusOffset = stylus.offsetFor(rotation, m.widthPixels.toFloat(), m.heightPixels.toFloat()),
            fingerOffset = finger.offsetFor(rotation, m.widthPixels.toFloat(), m.heightPixels.toFloat()),
            stylusGrips = stylus, fingerGrips = finger, rotation = rotation,
            dock = DockLayout.parse(p[DOCK]),
            drawWithFinger = p[FINGER_DRAW] ?: false,
            palmRejection = p[PALM] ?: (p[STYLUS_SEEN] ?: false),
            stylusSeen = p[STYLUS_SEEN] ?: false,
            smoothing = p[SMOOTH] ?: 0f,
            brushes = InkTool.entries.mapNotNull { t ->
                val c = p[intPreferencesKey("color_${t.name}")] ?: return@mapNotNull null
                t to BrushPref(c, p[floatPreferencesKey("size_${t.name}")] ?: 0f)
            }.toMap(),
            recentColors = p[RECENT]?.split(',')?.mapNotNull { it.toLongOrNull()?.toInt() } ?: emptyList(),
            savedColors = p[SAVED]?.split(',')?.mapNotNull { it.toLongOrNull()?.toInt() } ?: emptyList(),
            eraserSize = p[ERASER] ?: 16f,
            eraserWhole = p[ERASER_WHOLE] ?: true,
            smooth = p[SMOOTH_MODE] ?: lowEndDevice,
            holdToShape = p[HOLD_SHAPE] ?: false,
            snap = (p[SNAP] ?: 1).coerceIn(0, 2),
            gestureMap = p[GESTURE_MAP] ?: "",
            dockPortrait = DockPos.parse(p[DOCK_PORTRAIT]),
            dockLandscape = DockPos.parse(p[DOCK_LANDSCAPE]),
            dockLandscapeSet = p[DOCK_LANDSCAPE] != null,
        )
    }

    suspend fun current() = flow.first()

    /** Saves [v] for the grip in use and the current rotation. */
    suspend fun setOffset(stylus: Boolean, v: PenOffset) = editGrips(stylus) { it.with(DisplayRotation.now(context), v) }
    suspend fun editGrips(stylus: Boolean, change: (PenGrips) -> PenGrips) = edit {
        val key = if (stylus) STYLUS_GRIPS else FINGER_GRIPS
        it[key] = change(PenGrips.parse(it[key]) ?: PenGrips()).encode()
    }
    suspend fun setDock(v: DockLayout) = edit { it[DOCK] = v.encode() }
    suspend fun setDrawWithFinger(v: Boolean) = edit { it[FINGER_DRAW] = v }
    suspend fun setPalmRejection(v: Boolean) = edit { it[PALM] = v }
    suspend fun markStylusSeen() = edit { it[STYLUS_SEEN] = true }
    suspend fun setSmoothing(v: Float) = edit { it[SMOOTH] = v.coerceIn(0f, 1f) }
    /** Adds [argb] to the saved colours, or removes it when it is already there. */
    suspend fun toggleSavedColor(argb: Int) = edit {
        val cur = it[SAVED]?.split(',')?.mapNotNull { s -> s.toLongOrNull()?.toInt() } ?: emptyList()
        val next = if (argb in cur) cur - argb else (cur + argb).takeLast(MAX_SAVED)
        it[SAVED] = next.joinToString(",") { c -> (c.toLong() and 0xFFFFFFFFL).toString() }
    }
    suspend fun setEraserSize(v: Float) = edit { it[ERASER] = v }
    suspend fun setEraserWhole(v: Boolean) = edit { it[ERASER_WHOLE] = v }
    suspend fun setSmoothMode(v: Boolean) = edit { it[SMOOTH_MODE] = v }
    suspend fun setHoldToShape(v: Boolean) = edit { it[HOLD_SHAPE] = v }

    /** Default of "Chế độ mượt": on for low-RAM devices and phones with under 4 GB. */
    private val lowEndDevice: Boolean by lazy {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val info = android.app.ActivityManager.MemoryInfo().also { am.getMemoryInfo(it) }
        am.isLowRamDevice || (info.totalMem in 1 until LOW_END_BYTES)
    }
    suspend fun setGestureMap(v: String) = edit { it[GESTURE_MAP] = v }
    suspend fun setDockPos(landscape: Boolean, v: DockPos) = edit { it[if (landscape) DOCK_LANDSCAPE else DOCK_PORTRAIT] = v.encode() }
    suspend fun setSnap(v: Int) = edit { it[SNAP] = v.coerceIn(0, 2) }

    suspend fun setBrush(tool: InkTool, pref: BrushPref, recent: List<Int>) = edit {
        it[intPreferencesKey("color_${tool.name}")] = pref.argb
        it[floatPreferencesKey("size_${tool.name}")] = pref.size
        it[RECENT] = recent.joinToString(",") { c -> (c.toLong() and 0xFFFFFFFFL).toString() }
    }

    private suspend fun edit(block: (MutablePreferences) -> Unit) { context.inkStore.edit { block(it) } }

    private companion object {
        val STYLUS_GRIPS = GripMigration.key(stylus = true)
        val FINGER_GRIPS = GripMigration.key(stylus = false)
        val DOCK = stringPreferencesKey("dock_layout")
        val FINGER_DRAW = booleanPreferencesKey("draw_with_finger")
        val PALM = booleanPreferencesKey("palm_rejection")
        val STYLUS_SEEN = booleanPreferencesKey("stylus_seen")
        val SMOOTH = floatPreferencesKey("smoothing")
        val RECENT = stringPreferencesKey("recent_colors")
        val SAVED = stringPreferencesKey("saved_colors")
        const val MAX_SAVED = 24
        val ERASER = floatPreferencesKey("eraser_size")
        val ERASER_WHOLE = booleanPreferencesKey("eraser_whole")
        val SMOOTH_MODE = booleanPreferencesKey("smooth_mode")
        val HOLD_SHAPE = booleanPreferencesKey("hold_to_shape")
        const val LOW_END_BYTES = 4L * 1024 * 1024 * 1024
        val SNAP = intPreferencesKey("snap_level")
        val GESTURE_MAP = stringPreferencesKey("gesture_map")
        val DOCK_PORTRAIT = stringPreferencesKey("dock_portrait")
        val DOCK_LANDSCAPE = stringPreferencesKey("dock_landscape")
    }
}

