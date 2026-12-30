package vn.noteri.feature.text

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ScrollView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import vn.noteri.App
import vn.noteri.R
import vn.noteri.core.design.GoogleSansFlex
import vn.noteri.core.design.InkColors
import vn.noteri.core.design.LightColors
import vn.noteri.core.design.NoteriColors
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Shapes
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.TextDims
import vn.noteri.core.design.components.IconTap
import vn.noteri.core.design.components.IconTapBack
import vn.noteri.core.design.components.pressScale
import vn.noteri.core.design.horizontalSafeArea
import vn.noteri.feature.library.NameDialog
import vn.noteri.feature.library.docBounds
import vn.noteri.feature.library.untitledStamp

/** Route entry of a text document: owns the ViewModel, saves on pause. */
@Composable
fun TextHost(docId: String, onBack: () -> Unit, onOpenDoc: (String) -> Unit = {}) {
    val context = LocalContext.current
    val container = (context.applicationContext as App).container
    val vm: TextViewModel = viewModel(key = "text-$docId", factory = TextViewModel.factory(container, docId))
    val ui by vm.ui.collectAsState()
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) { vm.save() }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { vm.save(row = true) }
    val failed = stringResource(R.string.save_failed)
    LaunchedEffect(ui.saveError) { if (ui.saveError > 0) android.widget.Toast.makeText(context, failed, android.widget.Toast.LENGTH_LONG).show() }
    val openLinked by androidx.compose.runtime.rememberUpdatedState(onOpenDoc)
    val gone = stringResource(R.string.link_unknown)
    LaunchedEffect(vm) { vm.openDoc.collect { id -> if (id != null) openLinked(id) else android.widget.Toast.makeText(context, gone, android.widget.Toast.LENGTH_SHORT).show() } }
    val links = remember(vm) { TextLinks(vn.noteri.feature.links.LinkOps(vm::linkable, vm::backlinks, vm::openId), vm::pick, vm::openLink) }
    TextScreen(ui, vm.history, { vm.text }, { vm.text = it }, vm::edited, vm.recalled, vm::rename, onBack, Modifier.docBounds(docId, page = true), links = links)
}

/** Links of a text document: [onPicked] returns the source to insert, [onTap] gets the name between the brackets. */
class TextLinks(val ops: vn.noteri.feature.links.LinkOps, val onPicked: (vn.noteri.core.model.Doc, String) -> String, val onTap: (String) -> Unit)

private enum class TextSheet { NONE, EXPORT, RENAME, LINK }

/** Stateless apart from the open sheet and the study mode; screenshot tests draw it with plain values. */
@Composable
fun TextScreen(
    ui: TextUi, history: TextHistory, text: () -> CharSequence, onBuffer: (CharSequence) -> Unit, onEdited: () -> Unit,
    recalled: MutableMap<String, String>, onRename: (String) -> Unit, onBack: () -> Unit, modifier: Modifier = Modifier, startStudy: Boolean = false,
    links: TextLinks? = null,
) {
    val c = NoteriTheme.colors
    var sheet by remember { mutableStateOf(TextSheet.NONE) }
    /** The text as it was when "Học" was pressed; null = editing. */
    var study by remember { mutableStateOf<String?>(if (startStudy) text().toString() else null) }
    var editor by remember { mutableStateOf<MdEditText?>(null) }
    val title = ui.title.ifBlank { if (ui.createdAt == 0L) "" else stringResource(R.string.untitled_stamp, remember(ui.createdAt) { untitledStamp(ui.createdAt) }) }
    Box(modifier.fillMaxSize().background(c.bg)) {
        // Under the study screen the editor stays alive, so cursor, scroll and undo are as they were.
        Column(Modifier.fillMaxSize().statusBarsPadding().horizontalSafeArea()) {
            Row(Modifier.fillMaxWidth().heightIn(min = Sizes.topBar).padding(horizontal = Space.xs), verticalAlignment = Alignment.CenterVertically) {
                IconTapBack(onBack)
                val rename = stringResource(R.string.action_rename)
                Text(title, style = NoteriTheme.type.headline, color = c.ink, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.touch).clickable(enabled = !ui.failed) { sheet = TextSheet.RENAME }
                        .semantics { role = Role.Button; contentDescription = "$rename: $title" }.padding(horizontal = Space.xs).wrapContentHeight(Alignment.CenterVertically))
                if (!ui.loading && !ui.failed) {
                    StudyButton { editor?.let(::hideKeyboard); study = text().toString() }
                    IconTap(NoteriIcons.Download, stringResource(R.string.export_title), { editor?.let(::hideKeyboard); sheet = TextSheet.EXPORT })
                }
            }
            when {
                ui.loading -> Unit
                ui.failed -> Text(stringResource(R.string.text_open_failed), style = NoteriTheme.type.body, color = c.ink2, modifier = Modifier.padding(Space.screen))
                else -> Column(Modifier.weight(1f).imePadding().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.weight(1f).widthIn(max = TextDims.columnMax).fillMaxWidth()) {
                        MdEditor(text, history, onBuffer, onEdited, shown = study == null, onLink = { links?.onTap?.invoke(it) }) { editor = it }
                    }
                    FormatBar(ui.canUndo, ui.canRedo, onLink = links?.let { { editor?.let(::hideKeyboard); sheet = TextSheet.LINK } }) { act -> editor?.let { act(it) } }
                }
            }
        }
        study?.let { s ->
            // Before the study screen, so its own steps back come first.
            BackHandler { study = null }
            StudyScreen(s, recalled, { study = null }, Modifier.fillMaxSize().background(c.bg))
        }
    }
    when (sheet) {
        TextSheet.NONE -> Unit
        TextSheet.LINK -> links?.let { l ->
            vn.noteri.feature.links.LinkSheet(l.ops, onPick = { d, t ->
                sheet = TextSheet.NONE
                editor?.let { it.apply(TextPatches.link(it.text, it.selectionStart.coerceAtLeast(0), it.selectionEnd.coerceAtLeast(0), l.onPicked(d, t))) }
            }) { sheet = TextSheet.NONE }
        }
        TextSheet.EXPORT -> TextExportSheet(title, { text().toString() }) { sheet = TextSheet.NONE }
        TextSheet.RENAME -> NameDialog(stringResource(R.string.action_rename), title, stringResource(R.string.save), { onRename(it); sheet = TextSheet.NONE }, { sheet = TextSheet.NONE })
    }
}

@Composable
private fun StudyButton(onClick: () -> Unit) {
    val c = NoteriTheme.colors
    Box(Modifier.heightIn(min = Sizes.touch).pressScale(onClick, role = Role.Button).padding(vertical = Space.xs), contentAlignment = Alignment.Center) {
        Text(stringResource(R.string.study), style = NoteriTheme.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.onAccent, maxLines = 1,
            modifier = Modifier.background(c.accent, Shapes.capsule).padding(horizontal = Space.l, vertical = Space.s))
    }
}

/** The platform editor in a ScrollView (for flings); [shown] false keeps it alive but out of sight and out of reach. */
@SuppressLint("ClickableViewAccessibility")
@Composable
private fun MdEditor(text: () -> CharSequence, history: TextHistory, onBuffer: (CharSequence) -> Unit, onEdited: () -> Unit, shown: Boolean, onLink: (String) -> Unit, onView: (MdEditText) -> Unit) {
    val c = NoteriTheme.colors
    val style = NoteriTheme.type.headline
    val density = LocalDensity.current
    val look = rememberMdLook(c, with(density) { (style.fontSize * TextDims.INDENT_EM).roundToPx() })
    val hint = stringResource(R.string.text_doc_hint)
    // A long text is styled off the main thread; the screen is empty for those few frames, never half styled.
    val first by produceState<SpannableStringBuilder?>(null) {
        val source = text().toString()
        value = withContext(Dispatchers.Default) { SpannableStringBuilder(source).also { MdStyler(look).all(it) } }
    }
    val ready = first ?: return
    val pad = with(density) { Space.screen.roundToPx() }
    AndroidView(
        factory = { ctx ->
            val edit = MdEditText(ctx, history).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, style.fontSize.value)
                setLineSpacing(0f, TextDims.LINE_SPACING)
                setPadding(pad, pad / 2, pad, pad * 4)
                this.hint = hint
                styler = MdStyler(look)
                open(ready)
                onBuffer(editableText)
                onView(this)
            }
            ScrollView(ctx).apply {
                isFillViewport = true
                addView(edit, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
                // The keyboard opened: keep the cursor in sight.
                addOnLayoutChangeListener { _, _, t, _, b, _, ot, _, ob -> if (b - t < ob - ot && edit.hasFocus()) edit.post { edit.bringPointIntoView(edit.selectionEnd) } }
            }
        },
        update = { v ->
            val edit = v.getChildAt(0) as MdEditText
            edit.styler = MdStyler(look)
            edit.onEdited = onEdited
            edit.onLink = onLink
            edit.typeface = look.regular
            edit.setTextColor(look.ink); edit.setHintTextColor(look.dim)
            edit.highlightColor = c.accent.copy(alpha = TextDims.CLOZE_ALPHA).toArgb()
            if (android.os.Build.VERSION.SDK_INT >= 29) edit.textCursorDrawable?.mutate()?.let { it.setTint(look.accent); edit.textCursorDrawable = it }
            v.visibility = if (shown) View.VISIBLE else View.INVISIBLE
        },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
internal fun rememberMdLook(c: NoteriColors, indent: Int): MdLook {
    val fonts = LocalFontFamilyResolver.current
    val regular = fonts.resolve(GoogleSansFlex, FontWeight.Normal).value as Typeface
    val bold = fonts.resolve(GoogleSansFlex, FontWeight.Bold).value as Typeface
    return remember(c, indent, regular, bold) {
        MdLook(c.ink.toArgb(), c.ink2.toArgb(), c.accent.toArgb(), c.accent.copy(alpha = TextDims.CLOZE_ALPHA).toArgb(), c.surface2.toArgb(), regular, bold, Typeface.MONOSPACE, indent)
    }
}

/** Paper colours for the PDF, whatever the app theme. */
@Composable
internal fun rememberPaperLook(): MdLook {
    val base = rememberMdLook(LightColors, PAPER_INDENT)
    return remember(base) { base.copy(ink = Color.Black.toArgb(), cloze = InkColors.highlighter.toArgb()) }
}

/** The slim row above the keyboard. Taps never take the focus, so the keyboard stays. */
@Composable
internal fun FormatBar(canUndo: Boolean, canRedo: Boolean, onLink: (() -> Unit)? = null, act: ((MdEditText) -> Unit) -> Unit) {
    val c = NoteriTheme.colors
    Row(
        Modifier.fillMaxWidth().background(c.surface).horizontalScroll(rememberScrollState()).padding(horizontal = Space.xs),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconTap(NoteriIcons.Heading, stringResource(R.string.text_heading), { act { it.apply(TextPatches.heading(it.text, it.selectionStart)) } })
        IconTap(NoteriIcons.Bold, stringResource(R.string.text_bold), { act { it.apply(TextPatches.wrap(it.text, it.selectionStart, it.selectionEnd, "**")) } })
        IconTap(NoteriIcons.List, stringResource(R.string.text_list), { act { it.apply(TextPatches.bullets(it.text, it.selectionStart, it.selectionEnd)) } })
        IconTap(NoteriIcons.CheckBox, stringResource(R.string.text_check), { act { it.apply(TextPatches.check(it.text, it.selectionStart)) } })
        IconTap(NoteriIcons.Tape, stringResource(R.string.text_cloze), { act { it.apply(TextPatches.wrap(it.text, it.selectionStart, it.selectionEnd, "==")) } })
        if (onLink != null) IconTap(NoteriIcons.Link, stringResource(R.string.text_link), onLink)
        IconTap(NoteriIcons.Undo, stringResource(R.string.editor_undo), { act { it.undo() } }, Modifier.alpha(if (canUndo) 1f else DIM))
        IconTap(NoteriIcons.Redo, stringResource(R.string.editor_redo), { act { it.redo() } }, Modifier.alpha(if (canRedo) 1f else DIM))
    }
}

private fun hideKeyboard(v: View) {
    (v.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).hideSoftInputFromWindow(v.windowToken, 0)
    v.clearFocus()
}

private const val DIM = 0.35f
/** Points per indent step on an A4 page. */
private const val PAPER_INDENT = 16
