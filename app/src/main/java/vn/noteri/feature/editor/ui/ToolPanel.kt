package vn.noteri.feature.editor.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import vn.noteri.R
import vn.noteri.core.data.settings.BrushPref
import vn.noteri.core.data.settings.DockLayout
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Space
import vn.noteri.feature.editor.EditorUi
import vn.noteri.feature.editor.select.ObjectActions
import vn.noteri.feature.editor.select.SelAction
import vn.noteri.feature.editor.tools.MindPanel
import vn.noteri.feature.editor.tools.ToolKind

/** Popover of the active tool. Pens add "Lưu thành bút mới", the grip choice and "Canh nhanh". */
@Composable
fun ToolPanel(ui: EditorUi, layout: DockLayout, onBrush: (BrushPref) -> Unit, actions: ObjectActions, onAim: () -> Unit, onClose: () -> Unit) {
    val tool = ui.tool
    if (tool.kind == ToolKind.MIND) {
        MindPanel(ui.brushFor(tool), ui.mindEdge, ui.selection?.mindNodes?.let { it > 0 } == true, onBrush, actions.onMindEdge) { actions.onSelection(SelAction.TIDY); onClose() }
        return
    }
    BrushPanel(tool, ui.brushFor(tool), onBrush, if (tool.kind == ToolKind.TAPE) BrushColors() else BrushColors(ui.ink.recentColors, ui.ink.savedColors, actions.onToggleSaved), ui.ink.eraserWhole, actions.onEraserWhole)
    if (tool.kind != ToolKind.INK) return
    val key = ui.dockKey(layout)
    Column(verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(Space.xl)) {
            if (layout.canAdd) PanelAction(stringResource(R.string.dock_save_pen)) { actions.dock.onSavePen(); onClose() }
            if (layout.canRemove(key)) PanelAction(stringResource(R.string.dock_remove_pen)) { actions.dock.onRemovePen(key); onClose() }
        }
        // A rubber-tip pen reports as a finger: the grips shown are the ones of the input this user writes with.
        val stylus = ui.ink.stylusSeen
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Text(stringResource(R.string.grip_title), style = NoteriTheme.type.label, color = NoteriTheme.colors.ink2)
            PanelAction(stringResource(R.string.aim_quick), onClick = onAim)
        }
        GripChips(ui.ink, stylus, { actions.dock.onGrip(stylus, it) })
    }
}
