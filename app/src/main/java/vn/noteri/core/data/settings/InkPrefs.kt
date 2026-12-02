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
import kotlinx.coroutines.flow.map
import vn.noteri.core.model.InkTool
import vn.noteri.core.model.PenOffset

private val Context.inkStore by preferencesDataStore("ink")

/** Per-tool brush choice. */
data class BrushPref(val argb: Int, val size: Float)

/** Everything the editor input pipeline and tool dock read ("Viết và vẽ" settings). */
data class InkSettings(
    val stylusOffset: PenOffset = PenOffset.Identity,
    val fingerOffset: PenOffset = PenOffset.Identity,
    val drawWithFinger: Boolean = false,
    val palmRejection: Boolean = true,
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
)

class InkPrefs(private val context: Context) {
    val flow: Flow<InkSettings> = context.inkStore.data.map { p ->
        InkSettings(
            stylusOffset = PenOffset.fromFloats(floats(p[STYLUS]), p[STYLUS_ON] ?: false),
            fingerOffset = PenOffset.fromFloats(floats(p[FINGER]), p[FINGER_ON] ?: false),
            drawWithFinger = p[FINGER_DRAW] ?: false,
            palmRejection = p[PALM] ?: true,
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
            snap = (p[SNAP] ?: 1).coerceIn(0, 2),
        )
    }

    suspend fun current() = flow.first()

    suspend fun setOffset(stylus: Boolean, v: PenOffset) = edit {
        it[if (stylus) STYLUS else FINGER] = v.toFloats().joinToString(",")
        it[if (stylus) STYLUS_ON else FINGER_ON] = v.enabled
    }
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
    suspend fun setSnap(v: Int) = edit { it[SNAP] = v.coerceIn(0, 2) }

    suspend fun setBrush(tool: InkTool, pref: BrushPref, recent: List<Int>) = edit {
        it[intPreferencesKey("color_${tool.name}")] = pref.argb
        it[floatPreferencesKey("size_${tool.name}")] = pref.size
        it[RECENT] = recent.joinToString(",") { c -> (c.toLong() and 0xFFFFFFFFL).toString() }
    }

    private fun floats(s: String?) = s?.split(',')?.mapNotNull { it.toFloatOrNull() }?.toFloatArray()

    private suspend fun edit(block: (MutablePreferences) -> Unit) { context.inkStore.edit { block(it) } }

    private companion object {
        val STYLUS = stringPreferencesKey("pen_offset_stylus")
        val FINGER = stringPreferencesKey("pen_offset_finger")
        val STYLUS_ON = booleanPreferencesKey("pen_offset_stylus_on")
        val FINGER_ON = booleanPreferencesKey("pen_offset_finger_on")
        val FINGER_DRAW = booleanPreferencesKey("draw_with_finger")
        val PALM = booleanPreferencesKey("palm_rejection")
        val STYLUS_SEEN = booleanPreferencesKey("stylus_seen")
        val SMOOTH = floatPreferencesKey("smoothing")
        val RECENT = stringPreferencesKey("recent_colors")
        val SAVED = stringPreferencesKey("saved_colors")
        const val MAX_SAVED = 24
        val ERASER = floatPreferencesKey("eraser_size")
        val ERASER_WHOLE = booleanPreferencesKey("eraser_whole")
        val SNAP = intPreferencesKey("snap_level")
    }
}

