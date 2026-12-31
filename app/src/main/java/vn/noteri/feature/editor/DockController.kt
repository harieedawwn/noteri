package vn.noteri.feature.editor

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.data.settings.InkPrefs
import vn.noteri.feature.editor.tools.ToolRegistry
import vn.noteri.feature.editor.tools.ToolSpec
import vn.noteri.feature.editor.ui.DockOps

/**
 * Favourite pens and dock order of the open editor. Changes show at once ([EditorUi.dockLocal], [EditorUi.toolBrushes])
 * and are written to [InkPrefs] behind them, so the next stroke never waits for the disk.
 */
class DockController(private val ui: MutableStateFlow<EditorUi>, private val prefs: InkPrefs, private val scope: CoroutineScope, private val onSwitch: () -> Unit = {}) {
    private val layout get() = ui.value.dockLayout

    val ops = DockOps(
        onPen = ::usePen, onLayout = ::setLayout, onPenSize = ::setSize, onSavePen = ::savePen, onRemovePen = ::removePen,
        onGrip = { stylus, i -> scope.launch { prefs.editGrips(stylus) { it.use(i) } } },
        onOffset = { stylus, o -> scope.launch { prefs.setOffset(stylus, o) } },
        onGrips = { stylus, g -> scope.launch { prefs.editGrips(stylus) { g } } },
    )

    private fun usePen(key: String) {
        val p = layout.pen(key) ?: return
        onSwitch()
        val tool = ToolRegistry.forInk(p.tool)
        freeze()
        ui.update { it.copy(toolId = tool.id, lastInk = tool.id, penKey = key, toolBrushes = it.toolBrushes + (tool.id to BrushPref(p.argb, p.size))) }
        store(tool, BrushPref(p.argb, p.size))
    }

    /** New colour or size for [tool]: the active favourite changes with it. */
    fun setBrush(tool: ToolSpec, pref: BrushPref) = apply(tool, pref, save = true)

    private fun setSize(size: Float, save: Boolean) {
        val u = ui.value
        if (u.tool.ink != null) apply(u.tool, u.brushFor(u.tool).copy(size = size), save)
    }

    private fun apply(tool: ToolSpec, pref: BrushPref, save: Boolean) {
        val ink = tool.ink ?: return
        freeze()
        val key = ui.value.dockKey(layout)
        ui.update { it.copy(toolBrushes = it.toolBrushes + (tool.id to pref)) }
        val pen = layout.pen(key)
        if (pen != null && pen.tool == ink) { ui.update { it.copy(penKey = key) }; setLayout(layout.update(key, ink, pref.argb, pref.size), save) }
        if (save) store(tool, pref)
    }

    private fun store(tool: ToolSpec, pref: BrushPref) {
        val recent = (listOf(pref.argb) + ui.value.ink.recentColors).distinct().filter { it !in tool.colors }.take(EditorViewModel.RECENT)
        scope.launch { prefs.setBrush(tool.ink ?: return@launch, pref, recent) }
    }

    private fun savePen() {
        val u = ui.value
        val ink = u.tool.ink ?: return
        if (!layout.canAdd) return
        val b = u.brushFor(u.tool)
        val (next, key) = layout.add(ink, b.argb, b.size, u.dockKey(layout))
        ui.update { it.copy(penKey = key) }
        setLayout(next, save = true)
    }

    private fun removePen(key: String) {
        val l = layout
        if (!l.canRemove(key)) return
        val next = l.remove(key)
        setLayout(next, save = true)
        (next.shown.firstOrNull { next.pen(it)?.tool == l.pen(key)?.tool } ?: next.shown.firstOrNull { next.pen(it) != null } ?: next.pens.first().key).let(::usePen)
    }

    /** The first-start dock is derived from the current brushes; it must stop following them once pens are switched. */
    private fun freeze() { if (ui.value.dockLocal == null) setLayout(layout, save = ui.value.ink.dock == null) }

    private fun setLayout(l: DockLayout, save: Boolean) {
        ui.update { it.copy(dockLocal = l) }
        if (save) scope.launch { prefs.setDock(l) }
    }
}
