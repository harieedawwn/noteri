package vn.noteri.feature.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.core.content.ContextCompat
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.Desk
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.deskFill
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LargeTitleScaffold

/**
 * "Cho phép để Noteri làm được hết việc". [firstRun] marks onboarding done when leaving; from Settings it is just a list.
 * Never blocks the app: "Để sau" always works.
 */
@Composable
fun PermissionsScreen(firstRun: Boolean, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val settings = remember { (ctx.applicationContext as App).container.settings }
    val scope = rememberCoroutineScope()
    val c = NoteriTheme.colors
    var tick by remember { mutableIntStateOf(0) }
    // Special-access queue: after the runtime dialog, open each missing system page one by one.
    var queue by remember { mutableStateOf(emptyList<PermissionItem>()) }

    fun next() {
        val item = queue.firstOrNull() ?: return
        queue = queue.drop(1)
        val intent = item.settingsIntent(ctx)
        if (intent == null || item.granted(ctx)) next() else openSafely(ctx, intent)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        tick++
        queue = PermissionItem.entries.filter { it.special && !it.granted(ctx) }
        next()
    }
    // Rows ask for their own permission only; a second refusal ("don't ask again") is sent to the app details page.
    var asked by rememberSaveable { mutableStateOf(emptyList<String>()) }
    val single = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { tick++ }
    fun requestOne(item: PermissionItem) {
        val activity = ctx.findActivity()
        val blocked = item.name in asked && activity != null && item.runtime.any {
            ContextCompat.checkSelfPermission(ctx, it) != PackageManager.PERMISSION_GRANTED && !activity.shouldShowRequestPermissionRationale(it)
        }
        if (blocked) openSafely(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", ctx.packageName, null)))
        else { asked = asked + item.name; single.launch(item.runtime.toTypedArray()) }
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { tick++; if (queue.isNotEmpty()) next() } }
        owner.lifecycle.addObserver(o)
        onDispose { owner.lifecycle.removeObserver(o) }
    }
    fun finish() { scope.launch { if (firstRun) settings.setOnboardingDone(); onDone() } }

    Desk {
        LargeTitleScaffold(
            title = stringResource(R.string.perm_title),
            onBack = if (firstRun) null else ({ onDone() }),
            bottomPadding = Sizes.touch * 3,
        ) {
            items(PermissionItem.entries, key = { it.name }) { item ->
                @Suppress("UNUSED_EXPRESSION") tick
                PermissionRow(item, item.granted(ctx)) {
                    val intent = item.settingsIntent(ctx)
                    if (item.special) { if (intent != null) openSafely(ctx, intent) }
                    else requestOne(item)
                }
            }
        }
        @Suppress("UNUSED_EXPRESSION") tick
        val allGranted = PermissionItem.entries.all { it.granted(ctx) }
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().deskFill().navigationBarsPadding()
                .padding(horizontal = Space.screen, vertical = Space.m),
        ) {
            if (allGranted && !firstRun) {
                Box(Modifier.fillMaxWidth().heightIn(min = Sizes.touch), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.perm_all_granted), style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Normal), color = c.ink2, textAlign = TextAlign.Center)
                }
            } else if (allGranted) {
                Box(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).background(c.accent, Shapes.button).clickable { finish() }, contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.perm_start), style = NoteriTheme.type.headline, color = c.onAccent)
                }
            } else Box(
                Modifier.fillMaxWidth().heightIn(min = Sizes.touch).background(c.accent, Shapes.button)
                    .clickable {
                        val req = PermissionItem.runtimeToRequest(ctx)
                        if (req.isNotEmpty()) launcher.launch(req)
                        else { queue = PermissionItem.entries.filter { it.special && !it.granted(ctx) }; next() }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(stringResource(R.string.perm_allow_all), style = NoteriTheme.type.headline, color = c.onAccent)
            }
            if (firstRun && !allGranted) {
                Box(Modifier.fillMaxWidth().heightIn(min = Sizes.touch).clickable { finish() }, contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.later), style = NoteriTheme.type.headline.copy(fontWeight = FontWeight.Normal), color = c.ink2, textAlign = TextAlign.Center)
                }
            }
        }
    }
}

@Composable
private fun PermissionRow(item: PermissionItem, granted: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().padding(bottom = Space.s).background(c.surface, Shapes.card)
            .clickable(enabled = !granted, onClick = onClick).padding(Space.l),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(Sizes.iconTile).background(c.surface2, Shapes.field), contentAlignment = Alignment.Center) {
            Icon(item.icon, null, tint = c.accent, modifier = Modifier.size(Sizes.iconSmall))
        }
        Column(Modifier.weight(1f).padding(horizontal = Space.m)) {
            Text(stringResource(item.title), style = NoteriTheme.type.headline, color = c.ink)
            Text(stringResource(item.reason), style = NoteriTheme.type.label, color = c.ink2, modifier = Modifier.padding(top = Space.xs))
        }
        Text(
            stringResource(if (granted) R.string.perm_granted else R.string.perm_allow),
            style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = if (granted) c.ink2 else c.accent,
        )
    }
}

/** Starts a system page; a ROM or work profile without it must not crash the app. */
private fun openSafely(ctx: Context, intent: Intent) { runCatching { ctx.startActivity(intent) } }

private tailrec fun Context.findActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
