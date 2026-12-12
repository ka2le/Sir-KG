package dev.kalle.training

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sign

enum class Mode { Prepare, Live, Past }
/** The value being adjusted, and the untouched sets underneath it that follow along. */
data class EditTarget(val setId: String, val field: Field, val followers: Set<String>)
/** How a card sits in a superset: its tag (A1), its colour and whether the cards above and below share it. */
class Link(val tag: String? = null, val color: Color? = null, val above: Boolean = false, val below: Boolean = false)
/** While choosing superset partners: whether this card is the one being linked from, and whether it already joined. */
class Linking(val source: Boolean, val joined: Boolean, val color: Color, val sourceName: String)

private val RowHeight = 48.dp
private val LastWidth = 74.dp
private val Gap = 6.dp
private val CheckWidth = 48.dp

/** Set-row column widths, shared by the header so "kg" and "reps" sit over their numbers. */
private class Columns(total: Dp, check: Boolean) {
    val check = if (check) CheckWidth else 0.dp
    private val flex = total - LastWidth - this.check - Gap * (if (check) 3 else 2)
    val weight = flex / 1.8f
    val reps = flex - weight
}

/**
 * One exercise occurrence. The name opens its records and history; the plate opens its settings;
 * holding the card drags it to a new place. Superset partners share a coloured rail in the margin.
 */
@Composable fun ExerciseCard(
    o: Occurrence, ordinal: Int, mode: Mode, book: Book, history: History, editing: EditTarget?, records: Set<String>, link: Link, linking: Linking?,
    canLink: Boolean, modifier: Modifier = Modifier,
    open: () -> Unit, replace: () -> Unit, remove: () -> Unit, startLink: () -> Unit, leaveLink: () -> Unit, toggleLink: () -> Unit, endLink: () -> Unit,
    adjust: (SetRow, Field) -> Unit, value: (SetRow, Field, String) -> Unit, close: () -> Unit, useLast: (SetRow, SetRow) -> Unit,
    toggle: (SetRow) -> Unit, addSet: () -> Unit, removeSet: (SetRow, Int) -> Unit,
) {
    var menu by remember { mutableStateOf(false) }
    val title = o.displayName.ifBlank { uiText("Exercise", "Övning") }
    val finished = mode != Mode.Prepare && o.sets.isNotEmpty() && o.sets.all { it.done }
    val rail = link.color
    val outline = when { linking?.source == true -> linking.color; linking?.joined == true -> linking.color.copy(alpha = .6f); else -> null }
    Column(modifier.fillMaxWidth()
        .drawBehind {
            // The superset rail runs in the margin and joins partners across the gap between cards.
            if (rail == null) return@drawBehind
            val x = -9.dp.toPx(); val w = 3.dp.toPx()
            val top = if (link.above) -6.dp.toPx() else 14.dp.toPx()
            val bottom = if (link.below) size.height + 6.dp.toPx() else size.height - 14.dp.toPx()
            drawRect(rail, Offset(x, top), Size(w, bottom - top))
            drawRect(rail, Offset(x, 22.dp.toPx()), Size(9.dp.toPx(), 2.dp.toPx()))
        }
        .clip(CardShape).background(Panel)
        .then(if (outline != null) Modifier.border(1.5.dp, outline, CardShape) else Modifier)
        .padding(start = 12.dp, end = 8.dp, bottom = 2.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val c = Columns(maxWidth, mode != Mode.Prepare)
            Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.width(LastWidth + Gap + c.weight), verticalAlignment = Alignment.CenterVertically) {
                    link.tag?.let { tag ->
                        Text(tag, Modifier.padding(end = 8.dp).clip(Tag).background(rail ?: Sky).padding(horizontal = 6.dp, vertical = 2.dp),
                            color = Night, fontSize = 12.sp, style = Figures, maxLines = 1)
                    }
                    if (finished) Glyph(Mark.Check, Sky, Modifier.padding(end = 6.dp).size(14.dp).semantics { contentDescription = uiText("All sets done", "Alla set klara") })
                    Text(title, Modifier.weight(1f).clip(Soft).clickable(onClickLabel = uiText("Records and history", "Rekord och historik"), onClick = open).padding(vertical = 10.dp),
                        color = if (finished) Ink.copy(alpha = .75f) else Ink, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text("kg", Modifier.padding(start = 4.dp, end = 12.dp), color = Quiet, fontSize = 13.sp)
                }
                Spacer(Modifier.width(Gap))
                Row(Modifier.width(c.reps), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(Modifier.weight(1f))
                    Text("reps", Modifier.padding(end = 12.dp), color = Quiet, fontSize = 13.sp)
                    if (mode == Mode.Prepare) Trailing(title, linking, menu, { menu = it }, link.tag != null, canLink, replace, open, remove, startLink, leaveLink, toggleLink, endLink)
                }
                if (mode != Mode.Prepare) {
                    Spacer(Modifier.width(Gap))
                    Box(Modifier.width(c.check), contentAlignment = Alignment.Center) {
                        Trailing(title, linking, menu, { menu = it }, link.tag != null, canLink, replace, open, remove, startLink, leaveLink, toggleLink, endLink)
                    }
                }
            }
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val c = Columns(maxWidth, mode != Mode.Prepare)
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                o.sets.forEachIndexed { index, row ->
                    key(row.id) {
                        val target = editing?.takeIf { it.setId == row.id }
                        val last = history.done(o.exerciseId, ordinal, index)
                        SetLine(row, index, mode, c, last, row.done && row.id in records, target?.field, o, book,
                            adjust = { field -> adjust(row, field) }, value = { v -> target?.let { value(row, it.field, v) } }, close = close,
                            useLast = { l -> useLast(row, l) }, toggle = { toggle(row) }, remove = { removeSet(row, index) })
                    }
                }
            }
        }
        AddAction("Set", Mark.Plus, description = (if (AppLanguage.swedish) "Lägg till ett set i $title" else "Add a set to $title"), action = addSet)
    }
}

/** The header's control: the settings plate normally; while linking, a link toggle. */
@Composable private fun Trailing(title: String, linking: Linking?, menu: Boolean, show: (Boolean) -> Unit, linked: Boolean, canLink: Boolean,
                                 replace: () -> Unit, open: () -> Unit, remove: () -> Unit, startLink: () -> Unit, leaveLink: () -> Unit, toggleLink: () -> Unit, endLink: () -> Unit) {
    when {
        linking?.source == true -> Tool(Mark.Link, (if (AppLanguage.swedish) "Slutför kopplingen för $title" else "Finish linking $title"), tint = linking.color, action = endLink)
        linking != null -> {
            val label = if (linking.joined) (if (AppLanguage.swedish) "Koppla loss $title från ${linking.sourceName}" else "Unlink $title from ${linking.sourceName}") else (if (AppLanguage.swedish) "Kombinera $title med ${linking.sourceName} i ett superset" else "Superset $title with ${linking.sourceName}")
            Box(Modifier.size(48.dp).clip(Soft).toggleable(linking.joined, role = Role.Checkbox, onValueChange = { toggleLink() }).semantics { contentDescription = label },
                contentAlignment = Alignment.Center) {
                Box(Modifier.size(38.dp).clip(Tag).background(if (linking.joined) linking.color else Raised), contentAlignment = Alignment.Center) {
                    Glyph(Mark.Link, if (linking.joined) Night else linking.color, Modifier.size(22.dp))
                }
            }
        }
        else -> Box {
            Tool(Mark.Plate, (if (AppLanguage.swedish) "Inställningar för $title" else "$title settings"), tint = Quiet) { show(true) }
            DropdownMenu(menu, { show(false) }, shape = Soft, containerColor = Raised) {
                if (canLink) MenuItem(if (linked) uiText("Superset: add or remove…", "Ändra superset…") else uiText("Superset with…", "Superset med…")) { show(false); startLink() }
                if (linked) MenuItem(uiText("Leave superset", "Lämna superset")) { show(false); leaveLink() }
                MenuItem(uiText("Replace exercise", "Byt övning")) { show(false); replace() }
                MenuItem(uiText("Records & history", "Rekord och historik")) { show(false); open() }
                MenuItem(uiText("Remove from workout", "Ta bort från passet"), danger = true) { show(false); remove() }
            }
        }
    }
}

/**
 * One set: last time, weight, reps and the check. Last time reads 18kg×4; tapping it puts those
 * values in this set. A done set is marked off: its row lights up and the check fills. Swipe the
 * row sideways to reveal Delete; swipe far enough and let go to delete it.
 */
@Composable private fun SetLine(row: SetRow, index: Int, mode: Mode, c: Columns, last: SetRow?, record: Boolean, active: Field?, o: Occurrence, book: Book,
                                adjust: (Field) -> Unit, value: (String) -> Unit, close: () -> Unit, useLast: (SetRow) -> Unit, toggle: () -> Unit, remove: () -> Unit) {
    val position = index + 1
    val done = row.done && mode != Mode.Prepare
    val drag = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    val delete by rememberUpdatedState(remove)
    var width by remember { mutableFloatStateOf(1f) }
    val past = abs(drag.value) > width * .4f
    LaunchedEffect(past) { if (past) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove) }
    Box(Modifier.fillMaxWidth().height(RowHeight).onSizeChanged { width = it.width.toFloat() }.semantics {
        customActions = listOf(CustomAccessibilityAction((if (AppLanguage.swedish) "Ta bort set $position" else "Delete set $position")) { delete(); true })
    }) {
        if (drag.value != 0f) Row(Modifier.matchParentSize().clip(PlateShape).background(if (past) Color(0xFFE0544B) else Brake),
            horizontalArrangement = if (drag.value < 0) Arrangement.End else Arrangement.Start, verticalAlignment = Alignment.CenterVertically) {
            Text(uiText("Delete", "Ta bort"), Modifier.padding(horizontal = 20.dp), color = Ink, fontSize = 16.sp, fontWeight = if (past) FontWeight.Bold else FontWeight.SemiBold)
        }
        Row(Modifier.fillMaxSize().offset { IntOffset(drag.value.roundToInt(), 0) }
            .pointerInput(row.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            if (abs(drag.value) > width * .4f) { drag.animateTo(sign(drag.value) * width, tween(140)); delete() }
                            else drag.animateTo(0f, tween(180))
                        }
                    },
                    onDragCancel = { scope.launch { drag.animateTo(0f, tween(180)) } }) { change, amount -> change.consume(); scope.launch { drag.snapTo(drag.value + amount) } }
            }
            // Shapes are drawn rather than clipped, so a record's medal can sit over the plate's corner.
            .then(if (drag.value != 0f) Modifier.background(Panel, PlateShape) else Modifier)
            .then(if (done) Modifier.background(Sky.copy(alpha = .13f), PlateShape) else Modifier),
            horizontalArrangement = Arrangement.spacedBy(Gap), verticalAlignment = Alignment.CenterVertically) {
            LastCell(last, done, Modifier.width(LastWidth)) { useLast(it) }
            Box(Modifier.width(c.weight)) {
                ValueCell(row.weight.decimalLabel(), active == Field.Weight, done, (if (AppLanguage.swedish) "Vikt, set $position: ${row.weight.decimalLabel().ifBlank { "tomt" }} kg" else "Weight, set $position: ${row.weight.ifBlank { "empty" }} kg"), Modifier.fillMaxWidth(), { adjust(Field.Weight) }, automatic = !row.manualWeight) { plate ->
                    WeightTape(row, o, book, last, plate, value, remove, close)
                }
                if (record) Medal(Modifier.align(Alignment.TopStart).offset((-8).dp, (-5).dp).zIndex(1f).size(20.dp).semantics { contentDescription = uiText("Personal best", "Personbästa") })
            }
            ValueCell(row.reps, active == Field.Reps, done, (if (AppLanguage.swedish) "Repetitioner, set $position: ${row.reps.ifBlank { "tomt" }}" else "Reps, set $position: ${row.reps.ifBlank { "empty" }}"), Modifier.width(c.reps), { adjust(Field.Reps) }, automatic = !row.manualReps) { plate ->
                RepsTape(row, o, book, last, plate, value, remove, close)
            }
            if (mode != Mode.Prepare) SetCheck(row.done, (if (AppLanguage.swedish) "Markera setet som klart, ${row.spoken()}" else "Complete set ${row.spoken()}"), toggle)
        }
    }
}

/** Last time at this set position as 18kg×4. Tap it to use those values again. */
@Composable private fun LastCell(last: SetRow?, done: Boolean, modifier: Modifier, use: (SetRow) -> Unit) {
    Box(modifier.fillMaxHeight().then(if (last != null) Modifier.clip(PlateShape).clickable(onClickLabel = uiText("Use last time's values", "Använd förra passets värden")) { use(last) }
        .semantics { contentDescription = (if (AppLanguage.swedish) "Förra gången ${last.spoken()}" else "Last time ${last.spoken()}") } else Modifier).padding(start = 2.dp, end = 4.dp), contentAlignment = Alignment.CenterStart) {
        if (last != null) SetFigure(last, color = if (done) Quiet.copy(alpha = .7f) else Quiet, size = 15.sp, min = 10.sp)
    }
}

/** A value plate: the plain number, right-aligned. Tapping it opens the tape on top of it. */
@Composable private fun ValueCell(text: String, active: Boolean, done: Boolean, description: String, modifier: Modifier, click: () -> Unit, automatic: Boolean, tape: @Composable (Dp) -> Unit) {
    val empty = text.isBlank()
    val density = LocalDensity.current
    var plate by remember { mutableStateOf(0.dp) }
    Box(modifier.height(RowHeight).onSizeChanged { plate = with(density) { it.width.toDp() } }) {
        Box(Modifier.matchParentSize().clip(PlateShape).background(when { active -> Raised; done -> Color.Transparent; else -> Raised.copy(alpha = .6f) })
            .then(if (active) Modifier.border(2.dp, Sky, PlateShape) else Modifier)
            .clickable(onClickLabel = uiText("Adjust", "Justera"), onClick = click).semantics { contentDescription = description }.padding(horizontal = 12.dp),
            contentAlignment = Alignment.CenterEnd) {
            // Large font sizes on a narrow phone shrink the number rather than clip it.
            BasicText(if (empty) "–" else text, style = Figures.copy(color = when { empty -> Quiet; done -> Sky; automatic -> Ink.copy(alpha = .84f); else -> Ink }, fontSize = 22.sp), maxLines = 1, softWrap = false,
                autoSize = TextAutoSize.StepBased(minFontSize = 13.sp, maxFontSize = 22.sp, stepSize = 1.sp))
        }
        if (active && plate > 0.dp) tape(plate)
    }
}

/** The check: an outline until the set is done, then filled sky. */
@Composable private fun SetCheck(done: Boolean, description: String, toggle: () -> Unit) {
    Box(Modifier.size(CheckWidth, RowHeight).clip(PlateShape).toggleable(value = done, role = Role.Checkbox, onValueChange = { toggle() }).semantics { contentDescription = description },
        contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(32.dp)) {
            val path = checkPath(size.minDimension / 24f)
            if (done) drawPath(path, Sky) else drawPath(path, Quiet.copy(alpha = .8f), style = Stroke(1.6.dp.toPx()))
        }
    }
}

@Composable private fun WeightTape(row: SetRow, o: Occurrence, book: Book, last: SetRow?, plate: Dp, set: (String) -> Unit, remove: () -> Unit, close: () -> Unit) {
    val best = remember(book, o.exerciseId) { book.bests(o.exerciseId).heaviest?.set?.load() }
    val lastKg = last?.load()
    // Keep typed off-step values on this tape until it closes, so indices do not shift mid-drag.
    val entered = remember(row.id) { mutableSetOf<Double>() }
    val values = remember(row.id, row.load()) {
        row.load()?.takeIf { it !in Scale.weights }?.let { entered.add(it) }
        Scale.weights(entered.toList() + listOfNotNull(lastKg, best))
    }
    val labels = remember(values) { values.map { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() } }
    ValueTape(labels, values.nearest(row.load() ?: 0.0), row.weight,
        TapeMarks(lastKg?.let { v -> values.indexOf(v) }?.takeIf { it >= 0 }, best?.let { v -> values.indexOf(v) }?.takeIf { it >= 0 }),
        level = { i -> val v = values[i]; if (v % 5.0 == 0.0) 2 else if (v % 1.0 == 0.0) 1 else 0 }, description = uiText("Weight in kg", "Vikt i kg"), plateWidth = plate,
        remove = remove, dismiss = close, type = set) { i -> set(labels[i]) }
}

@Composable private fun RepsTape(row: SetRow, o: Occurrence, book: Book, last: SetRow?, plate: Dp, set: (String) -> Unit, remove: () -> Unit, close: () -> Unit) {
    val lastReps = last?.count()
    val bestReps = remember(book, o.exerciseId, row.weight) { book.mostReps(o.exerciseId, row.load())?.set?.count() }
    val entered = remember(row.id) { mutableSetOf<Int>() }
    val values = remember(row.id, row.count()) {
        row.count()?.takeIf { it !in Scale.reps }?.let { entered.add(it) }
        Scale.reps(entered.toList() + listOfNotNull(lastReps, bestReps))
    }
    val labels = remember(values) { values.map { it.toString() } }
    ValueTape(labels, values.nearestCount(row.count() ?: 8), row.reps,
        TapeMarks(lastReps?.let { v -> values.indexOf(v) }?.takeIf { it >= 0 }, bestReps?.let { v -> values.indexOf(v) }?.takeIf { it >= 0 }),
        level = { i -> if (values[i] % 5 == 0) 2 else 1 }, description = uiText("Repetitions", "Repetitioner"), plateWidth = plate,
        remove = remove, dismiss = close, type = set, decimal = false) { i -> set(values[i].toString()) }
}

// ---- Exercise records and history -----------------------------------------------------------

@Composable fun ExercisePage(book: Book, exercise: String, focusNew: Boolean, focused: () -> Unit, edit: (Exercise) -> Unit, open: (Session) -> Unit, back: () -> Unit) {
    val e = book.exercises.firstOrNull { it.id == exercise }
    val historic = book.sessions.flatMap { it.exercises }.firstOrNull { it.exerciseId == exercise }
    val best = remember(book, exercise) { book.bests(exercise) }
    val records = remember(book, exercise) { book.records(exercise) }
    val holders = remember(best) { setOfNotNull(best.heaviest?.set?.id, best.volume?.set?.id, best.estimate?.set?.id) }
    val requester = remember { FocusRequester() }
    LaunchedEffect(focusNew) { if (focusNew && e != null) { requester.requestFocus(); focused() } }
    Column(Modifier.fillMaxSize().verticalScroll(savedScroll("exercise-$exercise"))) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 16.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool(Mark.Back, uiText("Back", "Tillbaka"), action = back)
            if (e != null) TitleField(e.displayName, { edit(e.copy(name = it)) }, uiText("Exercise name", "Övningens namn"), Modifier.weight(1f).focusRequester(requester), size = 24.sp)
            else Text(historic?.displayName ?: uiText("Exercise", "Övning"), Modifier.weight(1f), fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
        }
        HudRule(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp))
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (e != null) {
                Pills(equipment, e.equipment, label = ::categoryLabel) { edit(e.copy(equipment = it)) }
                Pills(parts, e.part, label = ::categoryLabel) { edit(e.copy(part = it)) }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecordTile(uiText("Heaviest", "Tyngst"), best.heaviest?.let { number(it.set.load()!!).decimalLabel() }, best.heaviest, Modifier.weight(1f))
                RecordTile(uiText("Set volume", "Volym per set"), best.volume?.let { number(it.set.load()!! * it.set.count()!!).decimalLabel() }, best.volume, Modifier.weight(1f))
                RecordTile(uiText("Est. 1RM", "Beräknat 1RM"), best.estimate?.let { number(it.set.estimate()).decimalLabel() }, best.estimate, Modifier.weight(1f))
            }
            Text(uiText("Estimated 1RM uses Epley: kg × (1 + reps ÷ 30). A single rep counts its actual load.", "1RM beräknas med Epleys formel, kg × (1 + reps ÷ 30). Vid en repetition används den faktiska vikten."), color = Quiet, fontSize = 13.sp, lineHeight = 18.sp)
            Text(tabLabel("History"), Modifier.padding(top = 8.dp), fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            if (records.isEmpty()) Text(uiText("Completed sets appear here, one per row.", "Här visas genomförda set, ett per rad."), color = Quiet, fontSize = 15.sp)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                records.groupBy { it.session.id }.forEach { (_, list) ->
                    val s = list.first().session
                    Column(Modifier.fillMaxWidth().clip(CardShape).background(Panel).clickable(onClickLabel = uiText("Open session", "Öppna pass")) { open(s) }.padding(start = 14.dp, end = 14.dp, top = 10.dp, bottom = 8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(shortDate(s.started), Modifier.padding(end = 10.dp), color = Sky, fontSize = 13.sp, style = Figures)
                            Text(s.name.ifBlank { uiText("Workout", "Träningspass") }, Modifier.weight(1f), color = Quiet, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        list.forEach { r ->
                            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("Set ${r.occurrence.sets.indexOfFirst { it.id == r.set.id } + 1}", Modifier.width(56.dp), color = Quiet, fontSize = 13.sp)
                                SetFigure(r.set, Modifier.weight(1f), size = 17.sp)
                                if (r.set.id in holders) Medal(Modifier.size(18.dp).semantics { contentDescription = uiText("Personal best", "Personbästa") })
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable private fun RecordTile(label: String, value: String?, record: Record?, modifier: Modifier) {
    Column(modifier.clip(CardShape).background(Panel).padding(horizontal = 10.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (value != null) Medal(Modifier.padding(end = 4.dp).size(14.dp))
            Text(label, color = Quiet, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(Modifier.padding(top = 6.dp), verticalAlignment = Alignment.Bottom) {
            Text(value ?: "—", color = if (value == null) Quiet else Ink, fontSize = 22.sp, style = Figures, maxLines = 1)
            if (value != null) Text("kg", Modifier.padding(start = 3.dp, bottom = 3.dp), color = Quiet, fontSize = 12.sp)
        }
        if (record != null) {
            SetFigure(record.set, Modifier.padding(top = 2.dp), color = Quiet, size = 13.sp, min = 9.sp)
            Text(shortDate(record.session.started), color = Quiet, fontSize = 12.sp, style = Figures, maxLines = 1)
        }
    }
}
