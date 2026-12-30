package vn.noteri.nav

import kotlinx.coroutines.flow.first
import androidx.compose.runtime.setValue
import vn.noteri.core.sound.UiSound
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import vn.noteri.App
import vn.noteri.core.design.NoteriTheme
import vn.noteri.feature.library.FolderHost
import vn.noteri.feature.library.LibraryHome
import vn.noteri.feature.library.LibraryViewModel
import vn.noteri.feature.library.LocalAnimatedScope
import vn.noteri.feature.library.LocalSharedScope
import vn.noteri.feature.library.SearchHost
import vn.noteri.feature.library.thumbs.InkThumbnails
import vn.noteri.feature.library.thumbs.LocalThumbnails
import vn.noteri.feature.editor.EditorHost
import vn.noteri.feature.calibrate.CalibrateHost
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import vn.noteri.feature.onboarding.PermissionsScreen
import vn.noteri.feature.settings.SettingsScreen

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun NoteriNavHost(onboardingDone: Boolean = true, startOn: Int = 0) {
    val nav = rememberNavController()
    val r = NoteriTheme.reducedMotion
    val container = (LocalContext.current.applicationContext as App).container
    // One instance for the whole graph: undo state and filters are shared by the library, folder and search screens.
    val vm: LibraryViewModel = viewModel(factory = LibraryViewModel.factory(container))
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // A typed note opens as a card over this screen; everything else is a screen of its own.
    val asCard: (String) -> Boolean = { id ->
        val card = container.library.kindNow(id) == vn.noteri.core.model.DocKind.NOTE && container.notes.isTyped(id)
        if (card) vn.noteri.feature.capture.QuickCapture.openFromApp(ctx, id)
        card
    }
    val openDoc: (String) -> Unit = { if (!asCard(it) && nav.openOnce(Route.Editor(it))) UiSound.Open.play() }
    val openFolder: (String?) -> Unit = { nav.navigate(Route.FolderView(it)) }
    val back = rememberSystemBack()
    CloseSoundOnPop(nav)
    val pdfImport = vn.noteri.feature.pdf.rememberPdfImport(container, openDoc)
    val thumbs = remember(container) { InkThumbnails(container) }
    CompositionLocalProvider(LocalThumbnails provides thumbs,
        vn.noteri.feature.pdf.LocalPdfImport provides pdfImport) {
    SharedTransitionLayout {
        NavHost(
            navController = nav,
            startDestination = if (onboardingDone) Route.Home else Route.Onboarding,
            enterTransition = Transitions.enter(r),
            exitTransition = Transitions.exit(r),
            popEnterTransition = Transitions.popEnter(r),
            popExitTransition = Transitions.popExit(r),
            predictivePopEnterTransition = Transitions.backEnter(r),
            predictivePopExitTransition = Transitions.backExit(r),
        ) {
            composable<Route.Home> {
                LeaveQuietly()
                Scoped(this@SharedTransitionLayout, this) {
                    LibraryHome(vm, { nav.navigate(Route.Settings) }, { nav.navigate(Route.Search) }, openDoc, openFolder)
                }
            }
            composable<Route.FolderView> { e ->
                val args = e.toRoute<Route.FolderView>()
                Scoped(this@SharedTransitionLayout, this) { FolderHost(vm, args.folderId, back, openDoc, openFolder) }
            }
            composable<Route.Search> {
                Scoped(this@SharedTransitionLayout, this) { SearchHost(vm, back, openDoc, openFolder, { id, page -> if (!asCard(id) && nav.openOnce(Route.Editor(id, page))) UiSound.Open.play() }) }
            }
            composable<Route.Editor> { e ->
                val args = e.toRoute<Route.Editor>()
                Scoped(this@SharedTransitionLayout, this) {
                    // One route for every document, so widgets, search and shortcuts need not know the kind.
                    val kind by androidx.compose.runtime.produceState(container.library.kindNow(args.docId), args.docId) {
                        if (value == null) value = container.library.getDoc(args.docId)?.kind ?: vn.noteri.core.model.DocKind.NOTEBOOK
                    }
                    when (kind) {
                        null -> Unit
                        vn.noteri.core.model.DocKind.TEXT -> vn.noteri.feature.text.TextHost(args.docId, onBack = { nav.popOwn(e) }, onOpenDoc = { if (!asCard(it)) nav.openLinked(args, it) })
                        // Search, links and older shortcuts still come through here: show the card and drop this screen.
                        vn.noteri.core.model.DocKind.NOTE if container.notes.isTyped(args.docId) -> androidx.compose.runtime.LaunchedEffect(e) {
                            nav.popOwn(e); vn.noteri.feature.capture.QuickCapture.openFromApp(ctx, args.docId)
                        }
                        else -> EditorHost(args.docId, args.page, onBack = { nav.popOwn(e) }, onCalibrate = { nav.navigate(Route.Calibrate) }, onOpenDoc = { if (!asCard(it)) nav.openLinked(args, it) })
                    }
                }
            }
            composable<Route.Settings> {
                SettingsScreen(onBack = back, onPermissions = { nav.navigate(Route.Permissions) },
                    onCalibrate = { nav.navigate(Route.Calibrate) })
            }
            composable<Route.Permissions> { PermissionsScreen(firstRun = false, onDone = { nav.popBackStack() }) }
            composable<Route.Calibrate> { CalibrateHost { nav.popBackStack() } }
            composable<Route.Onboarding> {
                PermissionsScreen(firstRun = true, onDone = {
                    nav.navigate(Route.Home) { popUpTo<Route.Onboarding> { inclusive = true } }
                })
            }
        }
    }
    if (onboardingDone) StartOn(startOn, container) { nav.openSingleTop(it) }
    vn.noteri.feature.pdf.PdfImportSheets(pdfImport)
    vn.noteri.feature.text.IncomingTexts(container) { id -> if (onboardingDone) nav.openSingleTop(Route.Editor(id)) }
    WidgetLinks(container, onboardingDone) { target -> if (target != null) nav.openSingleTop(target) }
    }
}

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
private fun Scoped(
    shared: androidx.compose.animation.SharedTransitionScope,
    anim: androidx.compose.animation.AnimatedVisibilityScope,
    content: @Composable () -> Unit,
) = CompositionLocalProvider(LocalSharedScope provides shared, LocalAnimatedScope provides anim, content = content)

/** "Mở app vào": once per cold start, and never over something the user asked for (a widget, a shared file). */
@Composable
private fun StartOn(where: Int, c: vn.noteri.AppContainer, go: (Route) -> Unit) {
    var done by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (done) return@LaunchedEffect
        done = true
        if (where == 0 || c.incomingLink.value != null || c.incomingPdf.value != null || c.incomingText.value != null) return@LaunchedEffect
        if (where == 1) c.pendingAction.value = "today"
        else c.library.docs.first().filter { it.openedAt > it.createdAt && it.kind != vn.noteri.core.model.DocKind.AUDIO }.maxByOrNull { it.openedAt }?.let { go(Route.Editor(it.id)) }
    }
}

/** Turns a widget's `noteri://` link into a route once (docs and folders need the library, so onboarding goes first). */
@Composable
private fun WidgetLinks(c: vn.noteri.AppContainer, ready: Boolean, go: (Route?) -> Unit) {
    val link = c.incomingLink
    val u by link.collectAsState()
    androidx.compose.runtime.LaunchedEffect(u, ready) {
        val uri = u ?: return@LaunchedEffect
        if (!ready) return@LaunchedEffect
        link.value = null
        val id = uri.lastPathSegment
        when (uri.host) {
            "doc" -> if (id != null) go(Route.Editor(id, uri.getQueryParameter("page")?.toIntOrNull() ?: 0))
            "folder" -> if (id != null) go(Route.FolderView(id))
            "new" -> {
                val d = c.library.createDoc(vn.noteri.core.model.DocKind.NOTEBOOK, "", vn.noteri.core.model.Paper(), null)
                go(Route.Editor(d.id, 0))
            }
            "record" -> { c.pendingAction.value = "record"; go(null) }
            "today" -> { c.pendingAction.value = "today"; go(null) }
            else -> go(null)
        }
    }
}
