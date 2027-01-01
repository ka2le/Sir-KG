package dev.kalle.training

import android.view.MotionEvent
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

internal val Occurrence.nextSet get() = sets.indexOfFirst { !it.done }

/** Manual swipes cycle through remaining occurrences in workout order, even within a superset. */
internal fun List<Occurrence>.adjacentPending(from: String, step: Int): Occurrence? {
    val index = indexOfFirst { it.id == from }
    if (index < 0) return firstOrNull { it.nextSet >= 0 }
    for (offset in 1..size) {
        val candidate = this[Math.floorMod(index + step * offset, size)]
        if (candidate.nextSet >= 0) return candidate
    }
    return null
}

/** Stay on straight sets. Within a superset, complete the earliest outstanding round first. */
internal fun List<Occurrence>.nextPending(from: String? = null): Occurrence? {
    val anchor = firstOrNull { it.id == from }
    val start = anchor ?: firstOrNull { it.nextSet >= 0 } ?: return null
    val continuing = start.nextSet >= 0 || (start.group != null && any { it.group == start.group && it.nextSet >= 0 })
    val next = if (continuing) start else adjacentPending(start.id, 1) ?: return null
    if (next.group == null) return next
    val partners = filter { it.group == next.group && it.nextSet >= 0 }
    val round = partners.minOf { it.nextSet }
    val due = partners.filter { it.nextSet == round }
    return if (continuing && anchor != null) due.firstOrNull { indexOf(it) > indexOf(anchor) } ?: due.first()
        else due.first()
}

private data class Completion(val occurrence: String, val set: String, val previousTime: Long?)

@Composable internal fun FloatingWorkout(store: Store, target: MutableState<EditTarget?>,
                                         move: (Float, Float) -> Unit, close: () -> Unit,
                                         returnToWorkout: () -> Unit, resizeWidth: (Float) -> Unit) {
    val book = store.book
    val session = book.sessions.firstOrNull { it.id == book.activeId }
    if (session == null) {
        LaunchedEffect(Unit) { close() }
        return
    }
    val rows = session.exercises
    var selected by remember(session.id) { mutableStateOf(rows.nextPending()?.id) }
    var undo by remember(session.id) { mutableStateOf<Completion?>(null) }
    val o = rows.firstOrNull { it.id == selected && it.nextSet >= 0 } ?: rows.nextPending()
    val history = remember(book) { History(book, session.started, session.id) }
    val editor = SetEditor(store, session.id, rows, history, target, LocalFocusManager.current, LocalHapticFeedback.current) { id, adjust, change ->
        val update: (Book) -> Book = { b ->
            val current = b.sessions.first { it.id == session.id }
            b.session(current.copy(exercises = current.exercises.map { if (it.id == id) change(it) else it }))
        }
        if (adjust) store.adjust(update) else store.change(update)
    }
    fun navigate(step: Int) {
        if (o == null) return
        target.value = null
        selected = rows.adjacentPending(o.id, step)?.id
    }
    val canSwipe = rows.count { it.nextSet >= 0 } > 1
    val swipe = if (!canSwipe) Modifier else Modifier.pointerInput(o?.id, rows) {
        var distance = 0f
        detectHorizontalDragGestures(onDragStart = { distance = 0f }, onDragEnd = {
            if (distance < -40.dp.toPx()) navigate(1)
            if (distance > 40.dp.toPx()) navigate(-1)
        }) { change, dx -> change.consume(); distance += dx }
    }
    LaunchedEffect(undo) {
        if (undo != null) { delay(6500); undo = null }
    }

    var setLimit by remember(session.id) { mutableIntStateOf(1) }
    val pending = o?.sets?.indices?.filter { !o.sets[it].done }.orEmpty()
    // Keep an open editor reachable even if the user shrinks the window over its row.
    val activeIndex = pending.indexOfFirst { o?.sets?.get(it)?.id == target.value?.setId }
    val visible = pending.take(maxOf(setLimit, activeIndex + 1))
    fun Occurrence.label(index: Int) = "Set ${index + 1}/${sets.size}"
    val scroll = rememberScrollState()
    LaunchedEffect(o?.id, undo) { if (target.value == null) scroll.scrollTo(0) }
    Box(Modifier.fillMaxWidth().clip(CardShape).background(Panel).border(1.dp, Hairline, CardShape)) {
        Column {
            WorkoutHeader(o, rows, session.lastCompleted.takeIf { book.rest }, move, returnToWorkout, close,
                if (canSwipe) swipe.semantics(mergeDescendants = true) {
                    customActions = listOf(
                        CustomAccessibilityAction(uiText("Previous exercise", "Föregående övning")) { navigate(-1); true },
                        CustomAccessibilityAction(uiText("Next exercise", "Nästa övning")) { navigate(1); true })
                } else Modifier)
            val cells = Modifier.fillMaxWidth().padding(start = 7.dp, end = 26.dp)
            if (o != null) FloatingColumns(visible.singleOrNull()?.let { o.label(it) }, swipe.then(cells))
            Column(Modifier.weight(1f, fill = false).then(cells).verticalScroll(scroll).padding(bottom = 5.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                if (o != null) for (index in visible) {
                    val row = o.sets[index]
                    val last = history.done(o.exerciseId, rows.ordinal(o), index)
                    val field = target.value?.takeIf { it.setId == row.id }?.field
                    key(row.id) {
                        val setLabel = if (visible.size > 1) o.label(index) else null
                        FloatingSet(o, index, setLabel, book, last, field, editor, swipe, { target.value = null }) {
                            editor.toggle(o, row)
                            val updated = store.book.sessions.firstOrNull { it.id == session.id }?.exercises
                            if (updated?.firstOrNull { it.id == o.id }?.sets?.any { it.id == row.id && it.done } == true) {
                                target.value = null
                                undo = Completion(o.id, row.id, session.lastCompleted)
                                selected = updated.nextPending(o.id)?.id
                            }
                        }
                    }
                }
                store.error?.let { error ->
                    Text(error, color = Danger, fontSize = 14.sp)
                    store.recoveryLabel?.let { QuietAction(it, action = store::retry) }
                }
            }
            // Keep Undo reachable when an expanded list would otherwise push it off screen.
            undo?.let { completed ->
                val previous = rows.firstOrNull { it.id == completed.occurrence } ?: return@let
                val position = previous.sets.indexOfFirst { it.id == completed.set } + 1
                Row(Modifier.padding(start = 7.dp, end = 26.dp), verticalAlignment = Alignment.CenterVertically) {
                    Glyph(Mark.Check, Sky, Modifier.size(16.dp))
                    Text("Set $position · ${previous.displayName}", Modifier.weight(1f).padding(start = 6.dp), color = Quiet,
                        fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    QuietAction(uiText("Undo", "Ångra")) {
                        target.value = null
                        store.change { b ->
                            val current = b.sessions.first { it.id == session.id }
                            b.session(current.copy(lastCompleted = completed.previousTime, exercises = current.exercises.map { exercise ->
                                if (exercise.id != previous.id) exercise else exercise.copy(sets = exercise.sets.map {
                                    if (it.id == completed.set) it.copy(done = false) else it
                                })
                            }))
                        }
                        selected = previous.id
                        undo = null
                    }
                }
            }
        }
        if (o != null) {
            val step = with(LocalDensity.current) { (floatingRowHeight() + 4.dp).toPx() }
            var rowsHigh by remember { mutableFloatStateOf(1f) }
            Canvas(Modifier.align(Alignment.BottomEnd).size(26.dp).windowDrag({ dx, dy ->
                resizeWidth(dx)
                rowsHigh = (rowsHigh + dy / step).coerceIn(1f, pending.size.toFloat())
                if (dy != 0f) setLimit = rowsHigh.roundToInt()
            }, start = { rowsHigh = visible.size.toFloat() })
                .semantics { contentDescription = uiText("Resize floating workout", "Ändra storlek på flytande pass") }) {
                for (inset in listOf(5.dp, 10.dp)) {
                    val edge = size.width - inset.toPx()
                    drawLine(Quiet, Offset(edge, 5.dp.toPx()), Offset(5.dp.toPx(), edge), 1.5.dp.toPx())
                }
            }
        }
    }
}

@Composable private fun WorkoutHeader(o: Occurrence?, rows: List<Occurrence>, rest: Long?,
                                     move: (Float, Float) -> Unit, restore: () -> Unit, close: () -> Unit,
                                     swipe: Modifier) {
    val context = LocalContext.current
    val size = with(LocalDensity.current) { 22.dp.roundToPx() }
    val icon = remember(context, size) { context.getDrawable(R.mipmap.ic_launcher)!!.toBitmap(size, size).asImageBitmap() }
    val action = Modifier.size(44.dp, 36.dp).clip(Soft)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(36.dp).windowDrag(move)
            .semantics { contentDescription = uiText("Drag to move workout", "Dra för att flytta passet") },
            contentAlignment = Alignment.Center) {
            Glyph(Mark.Grip, Quiet, Modifier.size(21.dp))
        }
        Box(Modifier.weight(1f)) {
            // Only the title itself captures exercise swipes. Spare header space moves the window.
            Spacer(Modifier.matchParentSize().windowDrag(move))
            Row(swipe.heightIn(min = 36.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite },
                verticalAlignment = Alignment.CenterVertically) {
                if (o != null) {
                    val groups = remember(rows) { Supersets(rows) }
                    groups.index(o)?.let { group ->
                        Text(groups.tag(o).orEmpty(), Modifier.padding(end = 4.dp).clip(Tag).background(linkColor(group))
                            .padding(horizontal = 4.dp, vertical = 1.dp), color = Night, fontSize = 11.sp, style = Figures)
                    }
                }
                Text(o?.displayName?.ifBlank { uiText("Exercise", "Övning") } ?: uiText("All sets done", "Alla set klara"),
                    Modifier.padding(vertical = 2.dp), color = Ink, fontSize = 15.sp, lineHeight = 17.sp,
                    fontWeight = FontWeight.SemiBold, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (rest != null) {
            val time = clock(rememberWorkoutTime(rest).longValue - rest)
            Row(Modifier.windowDrag(move).padding(start = 4.dp).clip(Tag).background(Raised)
                .semantics(mergeDescendants = true) { contentDescription = uiText("Rest $time", "Vila $time") }
                .padding(horizontal = 6.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Mark.Clock, Sky, Modifier.padding(end = 4.dp).size(13.dp))
                Text(time, color = Sky, fontSize = 13.sp, style = Figures, maxLines = 1)
            }
        }
        Box(action.clickable(role = Role.Button, onClick = restore).semantics {
            contentDescription = uiText("Return to workout", "Tillbaka till passet")
        }, contentAlignment = Alignment.Center) { Image(icon, null, Modifier.size(22.dp)) }
        Box(action.clickable(role = Role.Button, onClick = close).semantics {
            contentDescription = uiText("Close floating workout", "Stäng flytande pass")
        }, contentAlignment = Alignment.Center) {
            Glyph(Mark.Plus, Ink, Modifier.size(20.dp).rotate(45f))
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable private fun Modifier.windowDrag(drag: (Float, Float) -> Unit, start: () -> Unit = {}): Modifier {
    val previous = remember { android.graphics.PointF() }
    return pointerInteropFilter { event ->
        if (event.actionMasked == MotionEvent.ACTION_DOWN) start()
        if (event.actionMasked == MotionEvent.ACTION_MOVE) drag(event.rawX - previous.x, event.rawY - previous.y)
        previous.set(event.rawX, event.rawY)
        true
    }
}
