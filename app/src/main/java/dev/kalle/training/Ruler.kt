package dev.kalle.training

import android.view.WindowManager

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.input.key.*
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.max
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/** Where last time's value and the personal best sit on the tape, when they are on it. */
class TapeMarks(val last: Int? = null, val best: Int? = null)

private val Step = 46.dp
private val TapeHeight = Step * 5
private val ShadowRoom = 10.dp
private val KeypadWidth = 156.dp
private val SwitchHeight = 48.dp
private val SwitchSpace = SwitchHeight + 4.dp

/** Keep the tape over its plate, with the keypad on the side with room. */
internal class OverPlate(private val windowCentre: Int, private val tapeOffset: Int, private val tapeWidth: Int,
                         private val switchSpace: Int = 0, private val placeAbove: (Boolean) -> Unit = {},
                         private val onShift: (Int) -> Unit) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = anchorBounds.left + anchorBounds.width / 2 - tapeOffset - tapeWidth / 2
        val centre = anchorBounds.top + anchorBounds.height / 2
        // Put the other field on the side with room, keeping the tape on its original anchor.
        val above = switchSpace > 0 && centre >= windowSize.height / 2
        placeAbove(above)
        val y = centre - windowCentre - if (above) switchSpace else 0
        val top = y.coerceIn(0, (windowSize.height - popupContentSize.height).coerceAtLeast(0))
        onShift(y - top)
        return IntOffset(x.coerceIn(0, (windowSize.width - popupContentSize.width).coerceAtLeast(0)), top)
    }
}

/** Continuous travel with a centred dwell at each value; release settles onto the nearest value. */
@Composable fun ValueTape(labels: List<String>, selected: Int, text: String, marks: TapeMarks, level: (Int) -> Int, description: String, plateWidth: Dp,
                          remove: (() -> Unit)?, dismiss: () -> Unit, type: (String) -> Unit, decimal: Boolean = true,
                          onShift: (Boolean) -> Unit = {}, other: String = "", switchField: (() -> Unit)? = null, select: (Int) -> Unit) {
    val density = LocalDensity.current
    val screen = LocalConfiguration.current.screenWidthDp.dp
    val context = LocalContext.current
    val view = LocalView.current
    val haptic = remember(context) { ScrollHaptics(context) }
    val choose by rememberUpdatedState(select)
    val current by rememberUpdatedState(selected)
    val latestLabels by rememberUpdatedState(labels)
    val latestText by rememberUpdatedState(text)
    val write by rememberUpdatedState(type)
    val entry = remember { ValueEntry() }
    val focus = remember { FocusRequester() }
    // A non-removable set lives inside the floating window. Keep its input on the
    // same side as the selected plate and give all remaining width to the tape.
    val inline = remove == null
    var keypadLeft by remember { mutableStateOf(!inline || !decimal) }
    if (!inline) Box(Modifier.width(plateWidth).height(0.dp).onGloballyPositioned {
        keypadLeft = it.positionInWindow().x + it.size.width / 2f > with(density) { screen.toPx() } / 2f
    })
    val width = minOf(max(plateWidth + 12.dp, 104.dp), screen - ShadowRoom * 2 - KeypadWidth - 8.dp)
    val numberEnd = if (inline) 10.dp else max(8.dp, 12.dp + (width - plateWidth) / 2)
    val windowCentre = with(density) { (ShadowRoom + TapeHeight / 2).roundToPx() }
    val tapeOffset = with(density) { (ShadowRoom + if (keypadLeft) KeypadWidth + 8.dp else 0.dp).roundToPx() }
    val tapeWidth = with(density) { width.roundToPx() }
    val scope = rememberCoroutineScope()
    var motion by remember { mutableStateOf<Job?>(null) }
    var position by remember { mutableFloatStateOf(selected.toFloat()) }
    var dragging by remember { mutableStateOf(false) }
    var origin by remember { mutableIntStateOf(selected) }
    var distance by remember { mutableFloatStateOf(0f) }
    val stepPx = with(density) { Step.toPx() }
    // Pointer callbacks may run more than once before recomposition updates selected.
    var chosen by remember { mutableIntStateOf(selected) }
    LaunchedEffect(selected, labels) {
        chosen = selected
        if (!dragging && motion?.isActive != true) position = selected.toFloat()
    }
    fun commit(index: Int) {
        if (index != chosen) { chosen = index; choose(index); haptic.tick(view) }
    }
    fun settle(index: Int) {
        motion?.cancel()
        val from = position
        dragging = false
        motion = scope.launch {
            animate(from, index.toFloat(), animationSpec = tween(120, easing = LinearOutSlowInEasing)) { value, _ -> position = value }
        }
    }
    fun stepTo(index: Int) {
        val at = index.coerceIn(latestLabels.indices)
        entry.scrolled()
        settle(at)
        commit(at)
    }
    fun release() {
        val at = position.roundToInt().coerceIn(latestLabels.indices)
        settle(at)
        commit(at)
    }
    fun enter(key: String) {
        if (decimal || key != ",") {
            motion?.cancel(); dragging = false; position = current.toFloat()
            write(entry.key(latestText, key))
        }
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
    var displacement by remember { mutableIntStateOf(0) }
    val shift by rememberUpdatedState(onShift)
    var above by remember { mutableStateOf(false) }
    val extra = if (switchField == null) 0 else with(density) { SwitchSpace.roundToPx() }
    val placement = remember(windowCentre, tapeOffset, tapeWidth, extra) {
        OverPlate(windowCentre, tapeOffset, tapeWidth, extra, { above = it }) {
            displacement = it
            shift(keypadLeft && it != 0)
        }
    }
    TapeHost(inline, placement, dismiss, above, keypadLeft, decimal, other, switchField) {
        // A right-hand keypad covers the check. Show the row cue in the exposed margin instead.
        val frame = if (inline) Modifier else Modifier.drawBehind {
            if (!keypadLeft && displacement != 0) {
                val y = windowCentre + displacement.toFloat()
                val x = size.width - ShadowRoom.toPx() / 2
                drawLine(Sky, Offset(x, y - 10.dp.toPx()), Offset(x, y + 10.dp.toPx()), 3.dp.toPx(), StrokeCap.Round)
            }
        }.padding(ShadowRoom).shadow(14.dp, Soft)
        Row(frame.clip(Soft).background(Panel).focusRequester(focus).onPreviewKeyEvent { event ->
            if (event.type != KeyEventType.KeyDown) false else when (event.key) {
                Key.Backspace -> { enter("⌫"); true }
                Key.Comma, Key.Period -> { enter(","); true }
                Key.Enter, Key.NumPadEnter -> { dismiss(); true }
                Key.DirectionUp -> { stepTo(current - 1); true }
                Key.DirectionDown -> { stepTo(current + 1); true }
                else -> event.utf16CodePoint.toChar().takeIf { it in '0'..'9' }?.let { enter(it.toString()); true } ?: false
            }
        }.focusable(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            if (keypadLeft) NumberPad(KeypadWidth, decimal, ::enter)
            val tape = if (inline) Modifier.weight(1f) else Modifier.width(width)
            Box(tape.height(TapeHeight).clip(Soft).background(Raised).border(1.5.dp, Sky.copy(alpha = .45f), Soft)
                .semantics {
                    contentDescription = description
                    stateDescription = text.editorLabel().ifBlank { uiText("empty", "tomt") }
                    customActions = listOf(
                        CustomAccessibilityAction(uiText("Increase", "Öka")) { if (current < labels.lastIndex) stepTo(current + 1); true },
                        CustomAccessibilityAction(uiText("Decrease", "Minska")) { if (current > 0) stepTo(current - 1); true })
                }
                .pointerInput(stepPx) {
                    detectVerticalDragGestures(onDragStart = {
                        motion?.cancel(); dragging = true; entry.scrolled()
                        origin = current
                        distance = TapeMotion.distance(position - origin)
                    }, onDragEnd = ::release, onDragCancel = ::release) { change, amount ->
                        change.consume()
                        distance = (distance - amount / stepPx).coerceIn(-origin.toFloat(), latestLabels.lastIndex.toFloat() - origin)
                        position = (origin + TapeMotion.position(distance)).coerceIn(0f, latestLabels.lastIndex.toFloat())
                        commit(position.roundToInt().coerceIn(latestLabels.indices))
                    }
                }) {
                Box(Modifier.align(Alignment.Center).fillMaxWidth().height(Step - 6.dp).padding(horizontal = 5.dp).clip(Soft).background(Sky))
                val middle = floor(position).toInt()
                val fraction = position - middle
                Column(Modifier.fillMaxWidth().wrapContentHeight(Alignment.Top, unbounded = true).height(Step * 7)
                    .offset { IntOffset(0, ((-1f - fraction) * stepPx).roundToInt()) }) {
                    for (offset in -3..3) {
                        val index = middle + offset
                        when {
                            index == -2 && remove != null -> EndCap(Modifier.fillMaxWidth().height(Step))
                            index == -1 && remove != null -> Row(Modifier.fillMaxWidth().height(Step).padding(horizontal = 5.dp, vertical = 3.dp).clip(Soft).background(Brake.copy(alpha = .22f))
                                .clickable(onClickLabel = uiText("Delete set", "Ta bort set"), role = Role.Button, onClick = remove).semantics { contentDescription = uiText("Delete set", "Ta bort set") },
                                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                                Glyph(Mark.Trash, Danger, Modifier.padding(end = 4.dp).size(17.dp))
                                Text(uiText("Delete", "Ta bort"), color = Danger, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                            index !in labels.indices -> Spacer(Modifier.height(Step))
                            else -> {
                                val on = index == selected
                                val label = (if (on) text.ifBlank { "–" } else labels[index]).editorLabel()
                                val font = (18f + 4f * (1f - abs(index - position)).coerceIn(0f, 1f)).sp
                                val action = if (on) uiText("Keep $label", "Behåll $label") else uiText("Use $label", "Använd $label")
                                TapeValue(label, font, level(index), on, marks.last == index, marks.best == index,
                                    Modifier.fillMaxWidth().height(Step).clickable(onClickLabel = action) {
                                        if (on) { write(latestText); dismiss() } else stepTo(index)
                                    }.padding(end = numberEnd))
                            }
                        }
                    }
                }
                Box(Modifier.align(Alignment.TopCenter).fillMaxWidth().height(20.dp).background(Brush.verticalGradient(listOf(Raised, Color.Transparent))))
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(20.dp).background(Brush.verticalGradient(listOf(Color.Transparent, Raised))))
            }
            if (!keypadLeft) NumberPad(KeypadWidth, decimal, ::enter)
        }
    }
}

@Composable private fun TapeHost(inline: Boolean, position: PopupPositionProvider, dismiss: () -> Unit,
                                 above: Boolean, keypadLeft: Boolean, decimal: Boolean, other: String,
                                 switchField: (() -> Unit)?, content: @Composable () -> Unit) {
    // Floating entry already has both editable plates directly above the tape.
    if (inline) return content()
    Popup(popupPositionProvider = position, onDismissRequest = dismiss,
        properties = PopupProperties(flags = WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL, dismissOnClickOutside = false)) {
        if (switchField == null) return@Popup content()
        Box {
            Box(if (above) Modifier.padding(top = SwitchSpace) else Modifier.padding(bottom = SwitchSpace)) { content() }
            Box(Modifier.matchParentSize()) {
                // The transparent part of the extra strip still behaves like every other outside tap.
                Spacer(Modifier.align(if (above) Alignment.TopCenter else Alignment.BottomCenter)
                    .fillMaxWidth().height(SwitchSpace).pointerInput(dismiss) { detectTapGestures { dismiss() } })
                Column(Modifier.fillMaxSize().padding(ShadowRoom),
                    horizontalAlignment = if (keypadLeft) Alignment.Start else Alignment.End,
                    verticalArrangement = if (above) Arrangement.Top else Arrangement.Bottom) {
                    CompanionPlate(other, decimal, switchField)
                }
            }
        }
    }
}

@Composable private fun CompanionPlate(other: String, toReps: Boolean, switchField: () -> Unit) {
    val action = if (toReps) uiText("Edit reps", "Ändra repetitioner") else uiText("Edit weight", "Ändra vikt")
    val value = other.editorLabel().ifBlank { "–" }
    val label = if (toReps) "$value reps" else "$value kg"
    Row(Modifier.width(KeypadWidth).height(SwitchHeight).shadow(4.dp, PlateShape).background(Raised)
        .border(1.dp, Sky.copy(alpha = .6f), PlateShape).clickable(onClickLabel = action, role = Role.Button, onClick = switchField)
        .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(Mark.Pen, Sky, Modifier.size(18.dp))
        Spacer(Modifier.weight(1f))
        BasicText(label, style = Figures.copy(color = Sky, fontSize = 17.sp), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = 17.sp, stepSize = 1.sp))
    }
}

@Composable private fun NumberPad(width: Dp, decimal: Boolean, enter: (String) -> Unit) {
    Column(Modifier.width(width), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf(if (decimal) "," else "", "0", "⌫")).forEach { keys ->
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                keys.forEach keyLoop@ { key ->
                    if (key.isEmpty()) { Spacer(Modifier.weight(1f).height(54.dp)); return@keyLoop }
                    Box(Modifier.weight(1f).height(54.dp).clip(PlateShape).background(Raised)
                        .clickable(role = Role.Button) { enter(key) }
                        .semantics { contentDescription = when (key) { "⌫" -> uiText("Backspace", "Radera en siffra"); "," -> uiText("Decimal comma", "Decimaltecken"); else -> (if (AppLanguage.swedish) "Siffra $key" else "Digit $key") } }, contentAlignment = Alignment.Center) {
                        Text(key, color = Ink, fontSize = 23.sp, style = Figures)
                    }
                }
            }
        }
    }
}

/** Keep the figure on its plate's end and centre lines. A crowded pair straddles the tick. */
@Composable private fun TapeValue(label: String, font: TextUnit, level: Int, on: Boolean, last: Boolean, best: Boolean, modifier: Modifier) {
    val minimumFigure = if (last) rememberTextMeasurer().measure(label, Figures.copy(fontSize = 11.sp)).size.width else 0
    Layout(modifier = modifier, content = {
        Tick(level, on, Modifier.width(14.dp).fillMaxHeight())
        BasicText(label, style = Figures.copy(color = if (on) Night else Ink.copy(alpha = .78f), fontSize = font), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 11.sp, maxFontSize = font, stepSize = 1.sp))
        if (best) Medal(Modifier.size(15.dp).semantics { contentDescription = uiText("Personal best", "Personbästa") })
        if (last) BasicText(uiText("LAST", "SIST"), style = TextStyle(fontFamily = Sans, color = if (on) Night else Sky,
            fontSize = 9.sp, fontWeight = FontWeight.SemiBold, letterSpacing = .06.em), maxLines = 1, softWrap = false,
            autoSize = TextAutoSize.StepBased(minFontSize = 6.sp, maxFontSize = 9.sp, stepSize = .25.sp))
    }) { children, constraints ->
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val tick = children[0].measure(loose)
        val medal = if (best) children[2].measure(loose) else null
        val start = if (last && best) 8.dp.roundToPx() else (tickEnd(level) + 2.dp).roundToPx()
        val gap = 1.dp.roundToPx()
        // At large scales both texts can need autosizing. Reserve the figure's minimum first.
        val marker = if (last) children.last().measure(Constraints(
            maxWidth = (width - start - gap - minimumFigure).coerceAtLeast(24.dp.roundToPx()),
            maxHeight = 17.dp.roundToPx())) else null
        val marksWidth = maxOf(medal?.width ?: 0, marker?.width ?: 0)
        val reserve = if (marksWidth == 0) tick.width else start + marksWidth + gap
        val figure = children[1].measure(loose.copy(maxWidth = (width - reserve).coerceAtLeast(0)))
        val figureX = width - figure.width
        val inline = maxOf(16.dp.roundToPx(), start)
        val between = 3.dp.roundToPx()
        layout(width, height) {
            tick.placeRelative(0, 0)
            figure.placeRelative(figureX, (height - figure.height) / 2)
            if (marker != null && medal != null && inline + medal.width + between + marker.width > figureX) {
                val centre = (start + figureX - gap) / 2
                medal.placeRelative(centre - medal.width / 2, height / 2 - gap - medal.height)
                marker.placeRelative(centre - marker.width / 2, height / 2 + gap)
            } else {
                val x = minOf(inline, figureX - gap - marksWidth)
                medal?.placeRelative(x, (height - medal.height) / 2)
                marker?.placeRelative(if (medal == null) x else inline + medal.width + between, (height - marker.height) / 2)
            }
        }
    }
}

/** A tick at the tape's edge: long for every 5, medium for whole numbers, short for halves. */
private fun tickEnd(level: Int) = when (level) { 2 -> 15.dp; 1 -> 11.dp; else -> 8.dp }

@Composable private fun Tick(level: Int, on: Boolean, modifier: Modifier) {
    Canvas(modifier) {
        val y = size.height / 2f
        drawLine(if (on) Night else if (level == 2) Quiet else Quiet.copy(alpha = .55f), Offset(4.dp.toPx(), y), Offset(tickEnd(level).toPx(), y), 1.5.dp.toPx(), StrokeCap.Round)
    }
}

/** The end of the tape: hazard hatching, like the stop at the end of a gauge. */
@Composable private fun EndCap(modifier: Modifier) {
    Canvas(modifier.clipToBounds()) {
        val gap = 9.dp.toPx(); val top = size.height * .35f
        var x = -size.height
        while (x < size.width) { drawLine(Hairline, Offset(x, size.height), Offset(x + size.height - top, top), 2.dp.toPx()); x += gap }
        drawLine(Quiet.copy(alpha = .5f), Offset(0f, size.height - 1.dp.toPx()), Offset(size.width, size.height - 1.dp.toPx()), 1.dp.toPx())
    }
}
