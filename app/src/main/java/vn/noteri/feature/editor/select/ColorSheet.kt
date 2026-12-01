package vn.noteri.feature.editor.select

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.design.DayColors
import vn.noteri.core.design.EditorTokens
import vn.noteri.core.design.FolderColors
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.pressScale
import vn.noteri.feature.library.NoteriSheet

/** Colours for recolouring: the ink defaults, then folder/day colours and greys. */
val RecolorChoices: List<Int> =
    (InkColors.all + FolderColors.all.map { it.front } + DayColors.all + listOf(Color.Black, Color.DarkGray, Color.Gray))
        .map { it.toArgb() }.distinct()

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoices(colors: List<Int>, selected: Int?, onPick: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(Space.xs), verticalArrangement = Arrangement.spacedBy(Space.xs)) {
        val label = stringResource(R.string.editor_color)
        for (col in colors) {
            val c = NoteriTheme.colors
            val on = col == selected
            Box(
                Modifier.size(Sizes.touchMin).pressScale({ onPick(col) }, role = Role.Button)
                    .semantics { contentDescription = label; this.selected = on },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(EditorTokens.swatchBig)
                        .then(if (on) Modifier.border(EditorTokens.swatchRing, c.accent, CircleShape) else Modifier)
                        .background(Color(col), CircleShape).border(Sizes.hairline, c.line, CircleShape),
                )
            }
        }
    }
}

/** "Đổi màu": recolours the whole selection. */
@Composable
fun ColorSheet(onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    NoteriSheet(onDismiss, stringResource(R.string.sel_color)) {
        ColorChoices(RecolorChoices, null) { onPick(it); onDismiss() }
    }
}
