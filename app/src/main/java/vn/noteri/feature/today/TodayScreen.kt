package vn.noteri.feature.today

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.launch
import vn.noteri.R
import vn.noteri.core.data.today.TodayCard
import vn.noteri.core.data.today.cardType
import vn.noteri.core.design.NoteriIcons
import vn.noteri.core.design.NoteriTheme
import vn.noteri.core.design.Motion
import vn.noteri.core.design.Sizes
import vn.noteri.core.design.Space
import vn.noteri.core.design.components.LargeTitleScaffold
import vn.noteri.core.design.components.UndoSnack
import vn.noteri.feature.today.cards.CardEnv
import vn.noteri.feature.today.cards.CardRegistry

/** Hôm nay: week strip + a grid of cards, with edit-layout mode, day sheet and event/card sheets. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TodayScreen(vm: TodayViewModel, onSettings: () -> Unit) {
    val selected by vm.selected.collectAsState()
    val cards by vm.cards.collectAsState()
    val editing by vm.editing.collectAsState()
    val marks by vm.marks.collectAsState()
    val todos by vm.todos.collectAsState()
    val undo by vm.undo.collectAsState()
    val today = vm.today
    val scope = rememberCoroutineScope()
    val pager = rememberPagerState(WEEK_CENTER) { WEEK_PAGES }
    var daySheet by remember { mutableStateOf<java.time.LocalDate?>(null) }
    var addEvent by remember { mutableStateOf(false) }
    var addCard by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        vm.onPermissionResult(r[Manifest.permission.READ_CALENDAR] == true)
    }
    val env = remember(vm) { CardEnv(vm, { launcher.launch(arrayOf(Manifest.permission.READ_CALENDAR, Manifest.permission.WRITE_CALENDAR)) }, { addEvent = true }) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val o = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) vm.onResume() }
        owner.lifecycle.addObserver(o); onDispose { owner.lifecycle.removeObserver(o) }
    }
    val rows = remember(cards) { layoutRows(cards) }
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val datedTodos = remember(todos) { todos.mapNotNull { it.date }.toSet() }
    Box(Modifier.fillMaxWidth()) {
        LargeTitleScaffold(
            title = stringResource(R.string.tab_today), subtitle = selected.longVi(), onGear = onSettings,
            bottomPadding = Sizes.tabBarHeight + Space.xxxl + nav,
        ) {
            item(key = "week") {
                Box(Modifier.padding(bottom = Space.s)) {
                    WeekStrip(pager, today, selected, marks, { datedTodos.contains(it.toString()) }, vm::select, { daySheet = it })
                }
            }
            if (selected != today) item(key = "back") {
                TextAction(stringResource(R.string.today_back_to_today), { vm.select(today); scope.launch { pager.animateScrollToPage(WEEK_CENTER, animationSpec = Motion.emphasized()) } })
            }
            if (editing) item(key = "edit-bar") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextAction(stringResource(R.string.today_add_card), { addCard = true })
                    TextAction(stringResource(R.string.today_edit_done), { vm.editing.value = false })
                }
            }
            rows.forEach { row ->
                item(key = row.joinToString("+") { it.id }) {
                    Row(Modifier.fillMaxWidth().padding(bottom = Space.gridH), horizontalArrangement = Arrangement.spacedBy(Space.gridH)) {
                        row.forEach { card -> Box(Modifier.weight(1f)) { CardSlot(card, cards, editing, env) } }
                    }
                }
            }
            if (!editing) item(key = "edit-link") { TextAction(stringResource(R.string.today_edit_layout), { vm.editing.value = true }) }
        }
        undo?.let {
            UndoSnack(
                stringResource(R.string.today_todo_deleted, it.todo.text), stringResource(R.string.undo), vm::undoDelete, vm::clearUndo,
                Modifier.align(Alignment.BottomCenter).padding(bottom = nav + Sizes.tabBarGap * 2 + Sizes.tabBarHeight, start = Space.screen, end = Space.screen),
            )
        }
    }
    daySheet?.let { DaySheet(it, vm, marks[it.toString()]) { daySheet = null } }
    if (addEvent) AddEventSheet(selected, vm) { addEvent = false }
    if (addCard) AddCardSheet(addableTypes(cards), { vm.addCard(it); addCard = false }) { addCard = false }
}

/** A card, plus reorder/remove controls and an interaction shield while editing the layout. */
@Composable
private fun CardSlot(card: TodayCard, all: List<TodayCard>, editing: Boolean, env: CardEnv) {
    val spec = card.cardType()?.let { CardRegistry[it] } ?: return
    Box {
        spec.content(card, env)
        if (editing) {
            Box(Modifier.matchParentSize().pointerInput(Unit) {
                awaitEachGesture { while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() } }
            })
            val i = all.indexOfFirst { it.id == card.id }
            Row(Modifier.align(Alignment.TopEnd).padding(Space.s), horizontalArrangement = Arrangement.spacedBy(Space.xs)) {
                Handle(NoteriIcons.Chevron, R.string.today_card_move_up, -90f, i > 0) { env.vm.moveCard(card.id, -1) }
                Handle(NoteriIcons.Chevron, R.string.today_card_move_down, 90f, i < all.lastIndex) { env.vm.moveCard(card.id, 1) }
                Handle(NoteriIcons.Close, R.string.today_card_remove, 0f, true) { env.vm.removeCard(card.id) }
            }
        }
    }
}

@Composable
private fun Handle(icon: androidx.compose.ui.graphics.vector.ImageVector, label: Int, rotate: Float, enabled: Boolean, onClick: () -> Unit) {
    val c = NoteriTheme.colors
    val cd = stringResource(label)
    Box(
        Modifier.size(Sizes.touchMin).graphicsLayer { alpha = if (enabled) 1f else 0.3f }.background(c.materialOpaque, CircleShape)
            .clickable(enabled = enabled, onClick = onClick).semantics { role = Role.Button; contentDescription = cd },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = c.ink, modifier = Modifier.size(Sizes.iconSmall).graphicsLayer { rotationZ = rotate }) }
}
