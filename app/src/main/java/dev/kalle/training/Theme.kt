package dev.kalle.training

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlin.math.min

/*
 * Sir Kg: the medal on the dark suit, read like a sports-car dashboard. The page is the icon's ink,
 * panels step up towards its charcoal lapels, primary text is the medal's white and the one
 * highlight is the sky-blue ribbon: the value window, completed sets, rev lights and primary
 * actions. Panels have two cut corners like a dashboard bezel; value plates are the gentle
 * rounded rectangles of a weight plate seen side-on. The medal marks personal bests, a tri-grip
 * plate is every settings control, the medal's dumbbell adds exercises and the bow tie marks the
 * chosen tab.
 */
val Night = Color(0xFF0E131B)
val Panel = Color(0xFF161E2A)
val Raised = Color(0xFF232D3C)
val Lapel = Color(0xFF26303F)
val Hairline = Color(0xFF34425A)
val Sky = Color(0xFF8CC4FF)
val Ribbon = Color(0xFF5F9CEB)
val Deep = Color(0xFF3D6FB8)
val Ink = Color(0xFFEAF3FF)
val Quiet = Color(0xFF97A6BB)
val Danger = Color(0xFFFFB4A8)
/** Brake-light red behind a set that is being swiped away. */
val Brake = Color(0xFFC8403A)

/** Superset colours: amber first, then spaced around the wheel so neighbours never look alike. */
fun linkColor(index: Int): Color = Color.hsl((38f + index * 137.508f) % 360f, .72f, .68f)

val Mono = FontFamily(Font(R.font.plex_mono_regular), Font(R.font.plex_mono_medium, FontWeight.Medium))
val Sans = FontFamily(Font(R.font.instrument_sans_regular), Font(R.font.instrument_sans_medium, FontWeight.Medium), Font(R.font.instrument_sans_semibold, FontWeight.SemiBold))
/** Every training figure: monospaced so values don't shift sideways as they change. */
val Figures = TextStyle(fontFamily = Mono, fontWeight = FontWeight.Medium)

// ---- Shapes ----------------------------------------------------------------------------------

class Corner(val size: Dp, val cut: Boolean)
fun cut(size: Dp) = Corner(size, true)
fun round(size: Dp) = Corner(size, false)

/** Per-corner cut or rounded: the dashboard bezel. Start/end follow the layout direction. */
class HudShape(private val topStart: Corner, private val topEnd: Corner, private val bottomEnd: Corner, private val bottomStart: Corner) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val rtl = layoutDirection == LayoutDirection.Rtl
        val tl = if (rtl) topEnd else topStart; val tr = if (rtl) topStart else topEnd
        val br = if (rtl) bottomStart else bottomEnd; val bl = if (rtl) bottomEnd else bottomStart
        val limit = min(size.width, size.height) / 2f
        fun px(c: Corner) = with(density) { c.size.toPx() }.coerceIn(0f, limit)
        val w = size.width; val h = size.height
        val a = px(tl); val b = px(tr); val c = px(br); val d = px(bl)
        val p = Path()
        p.moveTo(0f, a)
        if (tl.cut) p.lineTo(a, 0f) else p.arcTo(Rect(0f, 0f, 2 * a, 2 * a), 180f, 90f, false)
        p.lineTo(w - b, 0f)
        if (tr.cut) p.lineTo(w, b) else p.arcTo(Rect(w - 2 * b, 0f, w, 2 * b), 270f, 90f, false)
        p.lineTo(w, h - c)
        if (br.cut) p.lineTo(w - c, h) else p.arcTo(Rect(w - 2 * c, h - 2 * c, w, h), 0f, 90f, false)
        p.lineTo(d, h)
        if (bl.cut) p.lineTo(0f, h - d) else p.arcTo(Rect(0f, h - 2 * d, 2 * d, h), 90f, 90f, false)
        p.close()
        return Outline.Generic(p)
    }
}
/** Two opposite corners cut, the other two barely rounded. */
fun hud(cut: Dp, round: Dp = 3.dp) = HudShape(cut(cut), round(round), cut(cut), round(round))

val CardShape = hud(14.dp, 4.dp)
val Soft = hud(8.dp, 3.dp)
val Tag = hud(5.dp, 2.dp)
/** A weight plate seen side-on: the set values and the plate-stack bars. */
val PlateShape = RoundedCornerShape(6.dp)

@Composable fun TrainingTheme(content: @Composable () -> Unit) {
    val t = Typography()
    fun TextStyle.s() = copy(fontFamily = Sans)
    val type = Typography(headlineLarge = t.headlineLarge.s(), headlineMedium = t.headlineMedium.s(), titleLarge = t.titleLarge.s(), titleMedium = t.titleMedium.s(),
        bodyLarge = t.bodyLarge.s(), bodyMedium = t.bodyMedium.s(), bodySmall = t.bodySmall.s(), labelLarge = t.labelLarge.s(), labelMedium = t.labelMedium.s())
    MaterialTheme(colorScheme = darkColorScheme(primary = Sky, onPrimary = Night, background = Night, onBackground = Ink, surface = Night, onSurface = Ink,
        onSurfaceVariant = Quiet, surfaceContainer = Raised, surfaceContainerHigh = Raised, surfaceContainerHighest = Raised, secondaryContainer = Raised,
        outline = Hairline, outlineVariant = Hairline, error = Danger), typography = type) {
        CompositionLocalProvider(LocalContentColor provides Ink, LocalTextStyle provides TextStyle(fontFamily = Sans), content = content)
    }
}

// ---- Glyphs ----------------------------------------------------------------------------------

enum class Mark { Back, Plate, Dumbbell, Barbell, Kettlebell, Body, Bow, Check, Pen, Trash, Plus, Link, Go, Clock, Grip }

@Composable fun Glyph(mark: Mark, color: Color = Ink, modifier: Modifier = Modifier) {
    Canvas(modifier.size(24.dp)) { drawGlyph(mark, color) }
}
/** The equipment an exercise uses, drawn small beside its name. */
fun equipmentMark(kit: String) = when (kit) { "Barbell" -> Mark.Barbell; "Dumbbell" -> Mark.Dumbbell; "Body weight" -> Mark.Body; else -> Mark.Kettlebell }

private fun DrawScope.drawGlyph(mark: Mark, color: Color) {
    val u = size.minDimension / 24f
    val w = 1.8f * u
    fun p(x: Float, y: Float) = Offset(x * u, y * u)
    fun line(x: Float, y: Float, xx: Float, yy: Float, width: Float = w) = drawLine(color, p(x, y), p(xx, yy), width, StrokeCap.Round)
    fun plate(x: Float, y: Float, width: Float, height: Float, r: Float) = drawRoundRect(color, p(x, y), Size(width * u, height * u), CornerRadius(r * u))
    fun shape(vararg points: Float) {
        val path = Path().apply { moveTo(points[0] * u, points[1] * u); var i = 2; while (i < points.size) { lineTo(points[i] * u, points[i + 1] * u); i += 2 }; close() }
        drawPath(path, color)
    }
    when (mark) {
        Mark.Back -> { line(14.5f, 5.5f, 8f, 12f, 2f * u); line(8f, 12f, 14.5f, 18.5f, 2f * u) }
        Mark.Plate -> {
            // A tri-grip weight plate: rim, hub and three hand-holds.
            drawCircle(color, 9.4f * u, p(12f, 12f), style = Stroke(w))
            drawCircle(color, 2.4f * u, p(12f, 12f), style = Stroke(w))
            listOf(-90f, 30f, 150f).forEach { a ->
                drawArc(color, a - 25f, 50f, false, p(5.9f, 5.9f), Size(12.2f * u, 12.2f * u), style = Stroke(2.4f * u, cap = StrokeCap.Round))
            }
        }
        Mark.Dumbbell -> {
            // The medal's dumbbell: tall inner plates, short outer plates.
            line(6f, 12f, 18f, 12f, 2f * u)
            plate(5f, 6.5f, 3.2f, 11f, 1.2f); plate(15.8f, 6.5f, 3.2f, 11f, 1.2f)
            plate(2.2f, 8.8f, 2.4f, 6.4f, 1f); plate(19.4f, 8.8f, 2.4f, 6.4f, 1f)
        }
        Mark.Barbell -> {
            // A long bar with big plates near the collars.
            line(0.8f, 12f, 23.2f, 12f, 1.5f * u)
            plate(4.2f, 5f, 2.6f, 14f, 1f); plate(17.2f, 5f, 2.6f, 14f, 1f)
            plate(7.2f, 7.8f, 1.8f, 8.4f, .8f); plate(15f, 7.8f, 1.8f, 8.4f, .8f)
        }
        Mark.Kettlebell -> {
            drawArc(color, 180f, 180f, false, p(7.2f, 3.4f), Size(9.6f * u, 9.6f * u), style = Stroke(2f * u, cap = StrokeCap.Round))
            line(7.2f, 8.2f, 7.6f, 10.5f, 2f * u); line(16.8f, 8.2f, 16.4f, 10.5f, 2f * u)
            drawCircle(color, 6.6f * u, p(12f, 15.4f))
        }
        Mark.Body -> {
            // Body weight: a figure with arms out.
            drawCircle(color, 2.5f * u, p(12f, 4.8f))
            line(12f, 8.6f, 12f, 14.6f, 2.2f * u)
            line(5f, 10.2f, 19f, 10.2f, 2f * u)
            line(12f, 14.6f, 8.2f, 21f, 2.2f * u); line(12f, 14.6f, 15.8f, 21f, 2.2f * u)
        }
        Mark.Bow -> {
            shape(2.5f, 7f, 10.5f, 10.3f, 10.5f, 13.7f, 2.5f, 17f)
            shape(21.5f, 7f, 13.5f, 10.3f, 13.5f, 13.7f, 21.5f, 17f)
            plate(9.6f, 9.3f, 4.8f, 5.4f, 1.4f)
        }
        Mark.Check -> drawPath(checkPath(u), color)
        Mark.Pen -> {
            drawPath(Path().apply { moveTo(15.5f * u, 4.5f * u); lineTo(19.5f * u, 8.5f * u); lineTo(9f * u, 19f * u); lineTo(4.5f * u, 19.5f * u); lineTo(5f * u, 15f * u); close() },
                color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            line(13.2f, 6.8f, 17.2f, 10.8f, 1.4f * u)
        }
        Mark.Trash -> {
            line(4.5f, 6.5f, 19.5f, 6.5f); line(9.5f, 6.5f, 10f, 4f); line(10f, 4f, 14f, 4f); line(14f, 4f, 14.5f, 6.5f)
            drawPath(Path().apply { moveTo(6.5f * u, 6.5f * u); lineTo(7.6f * u, 20f * u); lineTo(16.4f * u, 20f * u); lineTo(17.5f * u, 6.5f * u) },
                color, style = Stroke(w, cap = StrokeCap.Round, join = StrokeJoin.Round))
            line(10.3f, 10f, 10.5f, 16.5f, 1.4f * u); line(13.7f, 10f, 13.5f, 16.5f, 1.4f * u)
        }
        Mark.Plus -> { line(12f, 3.5f, 12f, 20.5f, 3f * u); line(3.5f, 12f, 20.5f, 12f, 3f * u) }
        Mark.Link -> {
            // Two chain links: what a superset is.
            drawRoundRect(color, p(1.8f, 8f), Size(12f * u, 8f * u), CornerRadius(4f * u), style = Stroke(2f * u))
            drawRoundRect(color, p(10.2f, 8f), Size(12f * u, 8f * u), CornerRadius(4f * u), style = Stroke(2f * u))
        }
        Mark.Go -> { line(5f, 6f, 11f, 12f, 2.2f * u); line(11f, 12f, 5f, 18f, 2.2f * u); line(12f, 6f, 18f, 12f, 2.2f * u); line(18f, 12f, 12f, 18f, 2.2f * u) }
        Mark.Clock -> {
            drawCircle(color, 8f * u, p(12f, 13.5f), style = Stroke(w))
            line(10f, 2.8f, 14f, 2.8f, 2f * u); line(12f, 2.8f, 12f, 5.5f, 1.6f * u)
            line(12f, 13.5f, 12f, 9f, 2f * u); line(12f, 13.5f, 15f, 15f, 1.6f * u)
        }
        Mark.Grip -> {
            // Barbell knurling: the place to hold and drag.
            val r = Rect(5f * u, 6f * u, 19f * u, 18f * u)
            clipRect(r.left, r.top, r.right, r.bottom) {
                var x = -12f
                while (x < 24f) { line(x, 18f, x + 12f, 6f, 1.1f * u); line(x, 6f, x + 12f, 18f, 1.1f * u); x += 3.4f }
            }
        }
    }
}

/** A bold check mark as one closed shape, so it can be outlined while open and filled once done. */
fun checkPath(u: Float) = Path().apply {
    moveTo(2.6f * u, 12.6f * u); lineTo(5.6f * u, 9.6f * u); lineTo(9.6f * u, 13.6f * u); lineTo(18.4f * u, 4.8f * u)
    lineTo(21.4f * u, 7.8f * u); lineTo(9.6f * u, 19.6f * u); close()
}

/** The icon's medal: two ribbon bands and the white disc with its dumbbell. Marks personal bests. */
@Composable fun Medal(modifier: Modifier = Modifier) {
    Canvas(modifier.size(18.dp)) {
        val u = size.minDimension / 24f
        fun band(color: Color, vararg pts: Float) {
            drawPath(Path().apply { moveTo(pts[0] * u, pts[1] * u); var i = 2; while (i < pts.size) { lineTo(pts[i] * u, pts[i + 1] * u); i += 2 }; close() }, color)
        }
        band(Ribbon, 3.5f, 0.5f, 9.5f, 0.5f, 14.2f, 11.5f, 9.8f, 13.2f)
        band(Sky, 20.5f, 0.5f, 14.5f, 0.5f, 9.8f, 11.5f, 14.2f, 13.2f)
        val c = Offset(12f * u, 16.2f * u)
        drawCircle(Ink, 6.8f * u, c)
        drawCircle(Deep, 6.8f * u, c, style = Stroke(1.3f * u))
        drawLine(Night, Offset(9.4f * u, c.y), Offset(14.6f * u, c.y), 1.2f * u, StrokeCap.Round)
        drawLine(Night, Offset(9.4f * u, c.y - 1.9f * u), Offset(9.4f * u, c.y + 1.9f * u), 1.7f * u, StrokeCap.Round)
        drawLine(Night, Offset(14.6f * u, c.y - 1.9f * u), Offset(14.6f * u, c.y + 1.9f * u), 1.7f * u, StrokeCap.Round)
    }
}

/** Icon button with on-demand help: a long press names the action without performing it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable fun Tool(mark: Mark, label: String, modifier: Modifier = Modifier, tint: Color = Ink, glyph: Dp = 22.dp, action: () -> Unit) {
    var help by remember { mutableStateOf(false) }
    LaunchedEffect(help) { if (help) { delay(1800); help = false } }
    Box(modifier.size(48.dp).clip(Soft)
        .combinedClickable(onClickLabel = label, onLongClickLabel = uiText("Show name", "Visa namn"), onLongClick = { help = true }, onClick = action)
        .semantics { contentDescription = label; role = Role.Button }, contentAlignment = Alignment.Center) {
        Glyph(mark, tint, Modifier.size(glyph))
        if (help) Popup(alignment = Alignment.TopCenter, offset = IntOffset(0, -140), onDismissRequest = { help = false }) {
            Text(label, Modifier.background(Raised, Soft).padding(horizontal = 14.dp, vertical = 9.dp), color = Ink, fontSize = 15.sp)
        }
    }
}

/** The big plus that creates a workout or an exercise: a bold sky cross on a cut plate. */
@Composable fun PlusButton(label: String, modifier: Modifier = Modifier, action: () -> Unit) {
    Box(modifier.size(56.dp), contentAlignment = Alignment.Center) {
        Box(Modifier.size(46.dp).clip(Soft).background(Raised))
        Tool(Mark.Plus, label, Modifier.size(56.dp), tint = Sky, glyph = 30.dp, action = action)
    }
}

// ---- Figures ---------------------------------------------------------------------------------

/** 18kg×4: the number in full, the unit and the times sign quieter, the reps in full. */
fun figure(kg: String, reps: String, color: Color = Ink, quiet: Color = color.copy(alpha = .62f)): AnnotatedString = buildAnnotatedString {
    withStyle(SpanStyle(color = color)) { append(kg.decimalLabel()) }
    withStyle(SpanStyle(color = quiet, fontSize = .74.em)) { append("kg") }
    withStyle(SpanStyle(color = quiet)) { append("×") }
    withStyle(SpanStyle(color = color)) { append(reps) }
}
fun figure(set: SetRow, color: Color = Ink, quiet: Color = color.copy(alpha = .62f), inEditor: Boolean = false): AnnotatedString {
    val weight = set.load()?.let(::number) ?: set.weight.ifBlank { "–" }
    return figure(if (inEditor) weight.editorLabel() else weight, set.count()?.toString() ?: set.reps.ifBlank { "–" }, color, quiet)
}

/** One set written the app's way; shrinks to fit rather than wrapping. */
@Composable fun SetFigure(set: SetRow, modifier: Modifier = Modifier, color: Color = Ink, size: TextUnit = 16.sp, min: TextUnit = 10.sp, align: TextAlign = TextAlign.Start, inEditor: Boolean = false) {
    BasicText(figure(set, color, inEditor = inEditor), modifier, style = Figures.copy(fontSize = size, textAlign = align), maxLines = 1, softWrap = false,
        autoSize = TextAutoSize.StepBased(minFontSize = min, maxFontSize = size, stepSize = 1.sp))
}

// ---- Controls --------------------------------------------------------------------------------

private val PrimaryShape = hud(16.dp, 4.dp)

/** The primary action: a sky-blue bar with two racing stripes at its trailing end. */
@Composable fun PrimaryBar(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, action: () -> Unit) {
    Box(modifier.fillMaxWidth().heightIn(min = 56.dp).clip(PrimaryShape).background(if (enabled) Sky else Raised)
        .drawBehind {
            if (!enabled) return@drawBehind
            val s = 7.dp.toPx(); val gap = 5.dp.toPx(); val lean = size.height * .42f; val x0 = size.width - 30.dp.toPx() - 2 * s - gap - lean
            for (i in 0..1) {
                val x = x0 + i * (s + gap)
                drawPath(Path().apply { moveTo(x + lean, 0f); lineTo(x + lean + s, 0f); lineTo(x + s, size.height); lineTo(x, size.height); close() }, Ribbon.copy(alpha = .55f))
            }
        }
        .clickable(enabled = enabled, role = Role.Button, onClick = action), contentAlignment = Alignment.Center) {
        Text(label, Modifier.padding(horizontal = 64.dp, vertical = 14.dp), color = if (enabled) Night else Quiet, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}
@Composable fun QuietAction(label: String, modifier: Modifier = Modifier, color: Color = Sky, action: () -> Unit) {
    TextButton(onClick = action, modifier = modifier.heightIn(min = 48.dp), shape = Soft, contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        colors = ButtonDefaults.textButtonColors(contentColor = color)) {
        Text(label, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
    }
}
/** A centred add action under a list: a glyph and a word, in sky. */
@Composable fun AddAction(label: String, mark: Mark, modifier: Modifier = Modifier, description: String = label, action: () -> Unit) {
    Row(modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.clip(Soft).clickable(onClickLabel = description, role = Role.Button, onClick = action).semantics { contentDescription = description }
            .heightIn(min = 48.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Glyph(mark, Sky, Modifier.padding(end = 8.dp).size(if (mark == Mark.Plus) 14.dp else 20.dp))
            Text(label, color = Sky, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}
@Composable fun MenuItem(text: String, danger: Boolean = false, trailing: (@Composable () -> Unit)? = null, enabled: Boolean = true, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, fontSize = 17.sp, color = if (!enabled) Quiet else if (danger) Danger else Ink) }, onClick = onClick, enabled = enabled, trailingIcon = trailing, modifier = Modifier.heightIn(min = 52.dp))
}
/** A name edited where it is shown: no box, the text itself is the field. */
@Composable fun TitleField(value: String, change: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier, size: TextUnit = 22.sp) {
    InlineField(value, change, placeholder, modifier, singleLine = true,
        style = TextStyle(color = Ink, fontFamily = Sans, fontSize = size, fontWeight = FontWeight.SemiBold))
}

@Composable internal fun InlineField(value: String, change: (String) -> Unit, placeholder: String, modifier: Modifier,
                                    singleLine: Boolean, style: TextStyle, description: String = placeholder) {
    val focus = LocalFocusManager.current
    BasicTextField(value, change, modifier.heightIn(min = 48.dp).semantics { contentDescription = description }, singleLine = singleLine,
        textStyle = style,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }), cursorBrush = SolidColor(Sky),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().padding(vertical = 10.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = Quiet, style = style, maxLines = if (singleLine) 1 else Int.MAX_VALUE)
                inner()
            }
        })
}
@Composable fun SearchField(value: String, change: (String) -> Unit, placeholder: String, modifier: Modifier = Modifier) {
    val focus = LocalFocusManager.current
    BasicTextField(value, change, modifier.fillMaxWidth().heightIn(min = 48.dp).semantics { contentDescription = placeholder }, singleLine = true,
        textStyle = TextStyle(color = Ink, fontFamily = Sans, fontSize = 17.sp),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }), cursorBrush = SolidColor(Sky),
        decorationBox = { inner ->
            Box(Modifier.fillMaxWidth().clip(Soft).background(Panel).padding(horizontal = 18.dp, vertical = 13.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text(placeholder, color = Quiet, fontSize = 17.sp, maxLines = 1)
                inner()
            }
        })
}
/** Single choice among a few visible options: a strip of cut plates, the chosen one lit. */
@Composable fun Pills(options: List<String>, selected: String, modifier: Modifier = Modifier, label: (String) -> String = { it }, scrollKey: String? = null, choose: (String) -> Unit) {
    val prefs = LocalContext.current.getSharedPreferences("scroll", 0)
    val scroll = if (scrollKey == null) rememberScrollState() else remember(scrollKey) { ScrollState(prefs.getInt(scrollKey, 0)) }
    var selectedEnd by remember(scroll) { mutableIntStateOf(0) }
    if (scrollKey != null) LaunchedEffect(scroll) {
        // Only scroll this strip. Bringing an item into view through all its ancestors
        // would also pull a returning reader up from the session list.
        if (!prefs.contains(scrollKey) && selected in options) {
            snapshotFlow { selectedEnd > 0 && scroll.viewportSize > 0 }.first { it }
            scroll.scrollTo((selectedEnd - scroll.viewportSize).coerceAtLeast(0))
        }
        snapshotFlow { scroll.value }.drop(1).collect { prefs.edit().putInt(scrollKey, it).apply() }
    }
    Row(modifier.fillMaxWidth().horizontalScroll(scroll).selectableGroup(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { option ->
            val on = option == selected
            val anchor = if (on && scrollKey != null) Modifier.onGloballyPositioned {
                selectedEnd = it.positionInParent().x.toInt() + it.size.width
            } else Modifier
            Box(anchor.clip(Tag).background(if (on) Sky else Panel).selectable(on, role = Role.RadioButton) { choose(option) }
                .heightIn(min = 44.dp).padding(horizontal = 14.dp), contentAlignment = Alignment.Center) {
                Text(label(option), color = if (on) Night else Ink, fontSize = 15.sp, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
            }
        }
    }
}
/** Overview tabs under the thumb. The chosen one wears the bow tie and a lit indicator. */
@Composable fun TabBar(tabs: List<String>, selected: String, modifier: Modifier = Modifier, choose: (String) -> Unit) {
    BoxWithConstraints(modifier.fillMaxWidth().padding(top = 6.dp, bottom = 8.dp)) {
        val measure = rememberTextMeasurer()
        val density = LocalDensity.current
        val style = LocalTextStyle.current.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
        // Reserve room for every possible selection so the targets never jump on a tap.
        val widths = tabs.map { with(density) { measure.measure(tabLabel(it), style).size.width.toDp() } }
        val cell = (maxWidth - 32.dp) / tabs.size
        val stacked = widths.any { it + 22.dp > cell }
        val tight = widths.any { it + 6.dp > cell }
        val margin = if (tight) 4.dp else 12.dp
        Row(Modifier.fillMaxWidth().padding(horizontal = margin).clip(CardShape).background(Panel).padding(4.dp)
            .height(IntrinsicSize.Min).selectableGroup()) {
            tabs.forEachIndexed { index, tab ->
                val on = tab == selected
                val weight = if (tight) (widths[index] + 8.dp).value else 1f
                val target = Modifier.weight(weight).fillMaxHeight().heightIn(min = 50.dp).clip(Soft)
                    .then(if (on) Modifier.background(Raised).drawBehind {
                        val w = 26.dp.toPx(); drawRect(Sky, Offset((size.width - w) / 2f, size.height - 3.dp.toPx()), Size(w, 3.dp.toPx()))
                    } else Modifier).selectable(on, role = Role.Tab) { choose(tab) }
                val label: @Composable () -> Unit = {
                    Text(tabLabel(tab), color = if (on) Ink else Quiet, fontSize = 15.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium, textAlign = TextAlign.Center)
                }
                if (stacked) {
                    Column(target.padding(start = 2.dp, end = 2.dp, top = 3.dp, bottom = 6.dp),
                        verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                        if (on) Glyph(Mark.Bow, Sky, Modifier.size(16.dp)) else Spacer(Modifier.height(16.dp))
                        label()
                    }
                } else {
                    Row(target, horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                        if (on) Glyph(Mark.Bow, Sky, Modifier.padding(end = 6.dp).size(16.dp))
                        label()
                    }
                }
            }
        }
    }
}
/** m:ss, or h:mm:ss past an hour. */
fun clock(millis: Long): String {
    val s = (millis / 1000).coerceAtLeast(0)
    return if (s >= 3600) "${s / 3600}:${(s % 3600 / 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}" else "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}
/** Read the wall clock on each start so time away still counts. Only readers recompose. */
@Composable internal fun rememberWorkoutTime(since: Long, readTime: () -> Long = System::currentTimeMillis): LongState {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val now = remember(since) { mutableLongStateOf(readTime()) }
    LaunchedEffect(lifecycle, since, readTime) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                val time = readTime()
                now.longValue = time
                delay(1_000L - Math.floorMod(time - since, 1_000L))
            }
        }
    }
    return now
}
/** Time since the last completed set; informational only. */
@Composable fun RestChip(since: Long, modifier: Modifier = Modifier) {
    val time = clock(rememberWorkoutTime(since).longValue - since)
    Row(modifier.clip(Tag).background(Raised).semantics(mergeDescendants = true) { contentDescription = (if (AppLanguage.swedish) "Vila $time" else "Rest $time") }.padding(start = 9.dp, end = 11.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Glyph(Mark.Clock, Sky, Modifier.padding(end = 6.dp).size(15.dp))
        Text(time, color = Sky, fontSize = 15.sp, style = Figures, maxLines = 1)
    }
}

/** A screen title's underline: a hairline, lit at its start like a gauge needle, ticked at its end. */
@Composable fun HudRule(modifier: Modifier = Modifier, accent: Color = Sky) {
    Canvas(modifier.fillMaxWidth().height(6.dp)) {
        val y = size.height / 2f
        drawLine(Hairline, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        drawRect(accent, Offset(0f, y - 1.5.dp.toPx()), Size(28.dp.toPx(), 3.dp.toPx()))
        for (i in 0..2) { val x = size.width - i * 6.dp.toPx() - 1.dp.toPx(); drawLine(Hairline, Offset(x, 0f), Offset(x, size.height), 1.5.dp.toPx()) }
    }
}

/**
 * Shift lights: one slanted segment per set, lit once the set is done. A wider gap separates
 * exercises, so the bar reads as the workout's shape as well as its progress.
 */
@Composable fun RevLights(exercises: List<List<Boolean>>, modifier: Modifier = Modifier) {
    val groups = exercises.filter { it.isNotEmpty() }
    val total = groups.sumOf { it.size }
    if (total == 0) return
    Canvas(modifier.fillMaxWidth().height(10.dp).clipToBounds()) {
        val gap = 3.dp.toPx(); val groupGap = 9.dp.toPx(); val lean = 3.dp.toPx()
        val free = size.width - gap * (total - groups.size) - groupGap * (groups.size - 1) - lean
        val segment = (free / total).coerceAtMost(18.dp.toPx())
        var x = 0f
        groups.forEachIndexed { g, sets ->
            if (g > 0) x += groupGap - gap
            sets.forEach { done ->
                drawPath(Path().apply { moveTo(x + lean, 0f); lineTo(x + lean + segment, 0f); lineTo(x + segment, size.height); lineTo(x, size.height); close() },
                    if (done) Sky else Raised)
                x += segment + gap
            }
        }
    }
}
