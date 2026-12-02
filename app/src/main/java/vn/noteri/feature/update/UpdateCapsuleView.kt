package vn.noteri.feature.update

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.material

/** The current capsule state of the app's update controller (also drives the dot on the gear). */
@Composable
fun rememberUpdateCapsule(): UpdateCapsule {
    val ctx = LocalContext.current
    val controller = remember { (ctx.applicationContext as? App)?.container?.updates } ?: return UpdateCapsule.None
    val state by controller.capsule.collectAsStateWithLifecycle()
    return state
}

/** Small floating capsule on the Library header: "Bản mới đã sẵn sàng" / "Có bản mới". Tap opens the update dialog. */
@Composable
fun UpdateCapsuleView(state: UpdateCapsule, modifier: Modifier = Modifier) {
    if (state == UpdateCapsule.None) return
    val ctx = LocalContext.current
    val controller = remember { (ctx.applicationContext as? App)?.container?.updates } ?: return
    val c = NoteriTheme.colors
    Text(
        stringResource(if (state == UpdateCapsule.Ready) R.string.update_capsule_ready else R.string.update_capsule_offer),
        style = NoteriTheme.type.label, color = c.accent,
        modifier = modifier.material(Shapes.capsule).heightIn(min = Sizes.touchMin)
            .clickable(onClick = controller::openDialog).semantics { role = Role.Button }
            .padding(horizontal = Space.l, vertical = Space.m),
    )
}
