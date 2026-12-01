package vn.noteri.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import vn.noteri.R
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.material
import vn.noteri.core.sound.soundClick

/** Floating circular "+" (Tạo mới) on the material surface. */
@Composable
fun AddButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val add = stringResource(R.string.add_new)
    Box(
        modifier.size(Sizes.addButton).material(Shapes.capsule).soundClick().clickable(onClick = onClick)
            .semantics { role = Role.Button; contentDescription = add },
        contentAlignment = Alignment.Center,
    ) { Icon(NoteriIcons.Plus, null, tint = NoteriTheme.colors.accent, modifier = Modifier.size(Sizes.icon)) }
}
