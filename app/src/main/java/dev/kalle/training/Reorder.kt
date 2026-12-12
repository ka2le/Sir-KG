package dev.kalle.training

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Hold a card, then drag it up or down (Discgolf's player/course reorder). The list's own order
 * changes while dragging, so the card settles exactly where it is let go. Near the top or bottom
 * edge the list scrolls under the held card, because exercise cards are tall. Cards also offer
 * Move up / Move down accessibility actions.
 */
class ReorderState(val list: LazyListState, private val scope: CoroutineScope, private val edge: Float, private val keys: () -> List<Any>, private val move: (Int, Int) -> Unit) {
    var enabled = true
    var picked: () -> Unit = {}
    var dragging by mutableStateOf<Any?>(null); private set
    private var center by mutableFloatStateOf(0f)
    val offset: Float get() {
        val current = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == dragging } ?: return 0f
        return center - current.offset - current.size / 2f
    }
    fun start(key: Any): Boolean {
        if (!enabled) return false
        val hit = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key && it.key in keys() } ?: return false
        dragging = hit.key; center = hit.offset + hit.size / 2f
        return true
    }
    fun drag(dy: Float) { if (dragging == null) return; center += dy; swap(dy) }
    private fun swap(direction: Float) {
        val key = dragging ?: return
        val target = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key != key && it.key in keys() && center >= it.offset && center < it.offset + it.size } ?: return
        val order = keys()
        val from = order.indexOf(key); val to = order.indexOf(target.key)
        // Layout can still describe the old slots for a frame after a move. Never undo that
        // move against the finger's direction while waiting for the next layout.
        if (!((direction < 0 && to < from) || (direction > 0 && to > from))) return
        // A lazy list keeps its first visible item in place by key. When that item is one of the
        // pair, pin the scroll position instead, so the cards trade places rather than the list jumping.
        val first = list.firstVisibleItemIndex; val firstOffset = list.firstVisibleItemScrollOffset
        val firstKey = list.layoutInfo.visibleItemsInfo.firstOrNull()?.key
        move(from, to)
        if (firstKey == key || firstKey == target.key) scope.launch { list.scrollToItem(first, firstOffset) }
    }
    /** Called every frame while a card is held. */
    fun autoScroll() {
        if (dragging == null) return
        val info = list.layoutInfo
        val top = info.viewportStartOffset + edge; val bottom = info.viewportEndOffset - edge
        val step = when { center < top -> -((top - center).coerceAtMost(edge) / 5f); center > bottom -> (center - bottom).coerceAtMost(edge) / 5f; else -> 0f }
        if (step != 0f && list.dispatchRawDelta(step) != 0f) swap(step)
    }
    fun end() { dragging = null; center = 0f }
    fun moveBy(key: Any, step: Int) {
        val order = keys(); val from = order.indexOf(key)
        if (from >= 0 && from + step in order.indices) move(from, from + step)
    }
}

@Composable fun rememberReorder(list: LazyListState, keys: List<Any>, move: (Int, Int) -> Unit): ReorderState {
    val currentKeys by rememberUpdatedState(keys)
    val currentMove by rememberUpdatedState(move)
    val scope = rememberCoroutineScope()
    val edge = with(LocalDensity.current) { 72.dp.toPx() }
    val state = remember(list) { ReorderState(list, scope, edge, { currentKeys }, { a, b -> currentMove(a, b) }) }
    LaunchedEffect(state) {
        snapshotFlow { state.dragging != null }.collect { held ->
            while (held && state.dragging != null) { withFrameNanos { }; state.autoScroll() }
        }
    }
    return state
}

/** Configure the list; each card owns its gesture so the scroll container cannot steal its drag. */
fun Modifier.reorderable(state: ReorderState, enabled: Boolean = true, picked: () -> Unit = {}): Modifier {
    state.enabled = enabled; state.picked = picked
    return this
}

/** Put on each card: lifts the held card above its neighbours and follows the finger. */
@Composable fun Modifier.reorderItem(state: ReorderState, key: Any, label: String): Modifier {
    val lifted = state.dragging == key
    return this.pointerInput(state, key) {
        detectDragGesturesAfterLongPress(onDragStart = { if (state.start(key)) state.picked() }, onDragEnd = state::end, onDragCancel = state::end) { change, amount ->
            if (state.dragging == key) { change.consume(); state.drag(amount.y) }
        }
    }.zIndex(if (lifted) 1f else 0f)
        .graphicsLayer { translationY = if (lifted) state.offset else 0f }
        .then(if (lifted) Modifier.clip(CardShape).background(Raised).border(1.5.dp, Sky, CardShape) else Modifier)
        .semantics {
            customActions = listOf(
                CustomAccessibilityAction((if (AppLanguage.swedish) "Flytta upp $label" else "Move $label up")) { state.moveBy(key, -1); true },
                CustomAccessibilityAction((if (AppLanguage.swedish) "Flytta ned $label" else "Move $label down")) { state.moveBy(key, 1); true })
        }
}

/** Haptic tick when a card is picked up. */
@Composable fun pickedFeedback(): () -> Unit {
    val haptic = LocalHapticFeedback.current
    return { haptic.performHapticFeedback(HapticFeedbackType.LongPress) }
}
