package vn.noteri.feature.editor.ui

import vn.noteri.core.design.isNarrow
import vn.noteri.core.design.ToolIcons
import vn.noteri.core.design.isCompactHeight
import vn.noteri.core.design.horizontalSafeArea
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.IconTap
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.feature.library.ActionRow
import vn.noteri.feature.library.NoteriSheet
import vn.noteri.feature.settings.SettingsSwitch

/** Top bar: back, title, undo/redo, page counter (opens the page strip), ⋯ menu. */
@Composable
fun EditorTopBar(
    title: String, page: Int, pageCount: Int, canUndo: Boolean, canRedo: Boolean,
    onBack: () -> Unit, onUndo: () -> Unit, onRedo: () -> Unit, onPages: () -> Unit, onMore: () -> Unit,
    onRename: (() -> Unit)? = null,
    /** Whether this page is marked; the ribbon shows where there is room for it (elsewhere it is in the ⋯ menu). */
    marked: Boolean = false, onMark: (() -> Unit)? = null,
) {
    val c = NoteriTheme.colors
    Row(Modifier.fillMaxWidth().statusBarsPadding().horizontalSafeArea()
        .heightIn(min = if (isCompactHeight()) Sizes.topBarCompact else Sizes.topBar).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically) {
        IconTapBack(onBack)
        val renameLabel = stringResource(R.string.action_rename)
        Text(title, style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f).heightIn(min = Sizes.touch).then(
                if (onRename != null) Modifier.clickable(onClick = onRename).semantics { role = Role.Button; contentDescription = "$renameLabel: $title" } else Modifier)
                .padding(horizontal = Space.xs).wrapContentHeight(Alignment.CenterVertically))
        if (onMark != null && !isNarrow()) IconTap(if (marked) ToolIcons.Bookmark else NoteriIcons.Bookmark,
            stringResource(if (marked) R.string.mark_off else R.string.mark_on), onMark, tint = if (marked) c.accent else c.ink)
        IconTap(NoteriIcons.Undo, stringResource(R.string.editor_undo), onUndo, Modifier.alpha(if (canUndo) 1f else DIM))
        IconTap(NoteriIcons.Redo, stringResource(R.string.editor_redo), onRedo, Modifier.alpha(if (canRedo) 1f else DIM))
        val counter = stringResource(R.string.editor_page_counter, page + 1, maxOf(pageCount, page + 1))
        val pagesLabel = stringResource(R.string.editor_pages)
        Box(
            Modifier.heightIn(min = Sizes.touch).clickable(onClick = onPages)
                .semantics { role = Role.Button; contentDescription = "$pagesLabel, $counter" }
                .padding(horizontal = Space.s),
            contentAlignment = Alignment.Center,
        ) {
            Text(counter, style = NoteriTheme.type.label.copy(fontFeatureSettings = "tnum"), color = c.ink2, maxLines = 1)
        }
        IconTap(NoteriIcons.More, stringResource(R.string.editor_more), onMore)
    }
}

/** ⋯ menu: page actions, calibration and the two input switches. */
@Composable
fun EditorMenu(
    drawWithFinger: Boolean, palm: Boolean, single: Boolean, pdf: Boolean = false,
    lockCenter: Boolean = false, onLockCenter: (Boolean) -> Unit = {}, onFit: () -> Unit = {},
    onNewPage: () -> Unit, onDeletePage: () -> Unit, onCalibrate: () -> Unit,
    onFinger: (Boolean) -> Unit, onPalm: (Boolean) -> Unit, onExport: () -> Unit,
    /** Live pen-offset status under "Hiệu chỉnh bút" ("Đang bật: ngang +3,5 px, dọc −6,0 px" / "Chưa hiệu chỉnh"). */
    calibrationStatus: String? = null,
    /** Null = no tape in the document. */
    onCoverTapes: (() -> Unit)? = null, onOpenTapes: (() -> Unit)? = null,
    marked: Boolean = false, onMark: (() -> Unit)? = null, onLink: (() -> Unit)? = null, onAddPaper: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    NoteriSheet(onDismiss) {
        if (onMark != null) ActionRow(if (marked) ToolIcons.Bookmark else NoteriIcons.Bookmark, stringResource(if (marked) R.string.mark_off else R.string.mark_on), onMark)
        if (onLink != null) ActionRow(NoteriIcons.Link, stringResource(R.string.link_title), onLink)
        if (onCoverTapes != null) ActionRow(NoteriIcons.EyeOff, stringResource(R.string.tape_cover_all), onCoverTapes)
        if (onOpenTapes != null) ActionRow(NoteriIcons.Eye, stringResource(R.string.tape_open_all), onOpenTapes)
        ActionRow(NoteriIcons.Plus, stringResource(if (pdf) R.string.pdf_new_blank else R.string.editor_new_page), onNewPage)
        if (onAddPaper != null) ActionRow(NoteriIcons.TextDoc, stringResource(R.string.editor_add_paper), onAddPaper)
        ActionRow(NoteriIcons.Trash, stringResource(if (single) R.string.editor_clear_page else R.string.editor_delete_page),
            onDeletePage, danger = true)
        ActionRow(NoteriIcons.File, stringResource(R.string.editor_export), onExport)
        ActionRow(NoteriIcons.Pen, stringResource(R.string.editor_calibrate), onCalibrate)
        if (calibrationStatus != null) Text(calibrationStatus, style = NoteriTheme.type.caption, color = NoteriTheme.colors.ink2,
            modifier = Modifier.padding(start = Space.xxl + Space.m, bottom = Space.s))
        ActionRow(NoteriIcons.Fit, stringResource(R.string.editor_fit), onFit)
        SwitchRow(stringResource(R.string.editor_lock_center), lockCenter, onLockCenter)
        SwitchRow(stringResource(R.string.editor_draw_finger), drawWithFinger, onFinger)
        SwitchRow(stringResource(R.string.editor_palm), palm, onPalm)
    }
}

@Composable
private fun SwitchRow(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable { onChange(!on) },
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = NoteriTheme.type.body, color = NoteriTheme.colors.ink, modifier = Modifier.weight(1f).padding(end = Space.m))
        SettingsSwitch(on, onChange)
    }
}

private const val DIM = 0.35f
