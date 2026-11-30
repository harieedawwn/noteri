package vn.noteri.nav

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import vn.noteri.core.design.components.LargeTitleScaffold

/** Placeholder for routes that later phases fill in. */
@Composable
internal fun StubScreen(@StringRes title: Int, onBack: () -> Unit) {
    LargeTitleScaffold(title = stringResource(title), onBack = onBack) {}
}
