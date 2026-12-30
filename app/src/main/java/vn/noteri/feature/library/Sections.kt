package vn.noteri.feature.library

import vn.noteri.core.model.DocKind
import vn.noteri.core.design.components.KindLine
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.PaperColors
import androidx.compose.foundation.layout.fillMaxSize
import vn.noteri.feature.library.thumbs.LocalThumbnails
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import vn.noteri.R
import vn.noteri.core.design.Motion
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.model.Doc

/** Sections of the library the user can fold away; [key] is what [vn.noteri.core.data.settings.LibraryPrefs] stores. */
enum class LibrarySection(val key: String) { FOLDERS("folders"), REOPEN("reopen"), NOTES("notes") }

/** How the library looks: folded sections and grid or list. Remembered between starts. */
class LibraryLook(
    val folded: Set<String> = emptySet(), val list: Boolean = false,
    val onFold: (LibrarySection) -> Unit = {}, val onList: (Boolean) -> Unit = {},
) {
    fun open(s: LibrarySection) = s.key !in folded
}

/** A heading that folds its section: the whole row is the target, the arrow turns. [actions] sit at the right end. */
@Composable
internal fun FoldHeading(text: String, open: Boolean, onToggle: () -> Unit, actions: @Composable RowScope.() -> Unit = {}) {
    val c = NoteriTheme.colors
    val turn by animateFloatAsState(if (open) 0f else -90f, Motion.standard(if (NoteriTheme.reducedMotion) 0 else Motion.SHORT_MS), label = "fold")
    val state = stringResource(if (open) R.string.section_open else R.string.section_folded)
    Row(Modifier.fillMaxWidth().padding(top = Space.s), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).clip(Shapes.field).clickable(role = Role.Button, onClick = onToggle).heightIn(min = Sizes.touchMin)
                .semantics { heading(); stateDescription = state },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.xs),
        ) {
            Text(text, style = NoteriTheme.type.title, color = c.ink)
            Icon(NoteriIcons.ChevronDown, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall).graphicsLayer { rotationZ = turn })
        }
        actions()
    }
}

/** A small icon button at the end of a [FoldHeading]. */
@Composable
internal fun HeadingAction(icon: ImageVector, label: String, onClick: () -> Unit) {
    Box(Modifier.size(Sizes.touchMin).clip(Shapes.field).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = label },
        contentAlignment = Alignment.Center) { Icon(icon, null, tint = NoteriTheme.colors.ink2, modifier = Modifier.size(Sizes.iconSmall)) }
}

/** One note in list view: small cover, title, when. The same gestures as the grid cell. */
@Composable
fun DocRow(doc: Doc, onOpen: () -> Unit, onMore: () -> Unit, modifier: Modifier = Modifier) {
    val c = NoteriTheme.colors
    val more = stringResource(R.string.more)
    Row(
        modifier.fillMaxWidth().clip(Shapes.field).clickable(onClick = onOpen).padding(vertical = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Space.m),
    ) {
        Box(Modifier.size(Sizes.rowCoverWidth, Sizes.rowCoverHeight).clip(Shapes.rowCover).background(c.surface2), contentAlignment = Alignment.TopCenter) {
            val note = doc.kind == DocKind.NOTE && LocalThumbnails.current.note(doc) != null
            if (note || doc.kind == DocKind.AUDIO) Box(Modifier.fillMaxSize().background(if (note) PaperColors.all[doc.paper.colorIndex.coerceIn(0, PaperColors.all.lastIndex)] else c.ink), Alignment.Center) {
                Icon(kindIcon(doc.kind), null, tint = if (note) InkColors.all[0] else c.bg, modifier = Modifier.size(Sizes.icon))
            } else LocalThumbnails.current.Thumbnail(doc, Modifier.docBounds(doc.id).fillMaxWidth())
        }
        Column(Modifier.weight(1f)) {
            Text(displayTitle(doc), style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
            KindLine(kindIcon(doc.kind), docSubtitle(doc))
        }
        Box(Modifier.size(Sizes.touchMin).clip(Shapes.field).clickable(role = Role.Button, onClick = onMore).semantics { contentDescription = more },
            contentAlignment = Alignment.Center) { Icon(NoteriIcons.More, null, tint = c.ink2, modifier = Modifier.size(Sizes.iconSmall)) }
    }
}
