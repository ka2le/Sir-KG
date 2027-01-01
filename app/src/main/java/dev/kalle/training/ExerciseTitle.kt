package dev.kalle.training

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.sp

@Composable internal fun ExerciseTitle(title: String, partners: List<String>, color: Color, modifier: Modifier) {
    val style = LocalTextStyle.current.copy(fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
    if (partners.isEmpty()) {
        Text(title, modifier, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
        return
    }
    // Measure the actual space left by the tag, completion check and unit.
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val label = remember(title, partners, constraints, style, measurer) {
            pairedTitle(title, partners) { name ->
                val layout = measurer.measure(name, style, overflow = TextOverflow.Ellipsis, maxLines = 2, constraints = constraints)
                val last = layout.lineCount - 1
                if (layout.isLineEllipsized(last)) layout.getLineEnd(last, visibleEnd = true) else name.length
            }
        }
        val accessible = if (label == title) Modifier else Modifier.clearAndSetSemantics { text = AnnotatedString(title) }
        Text(label, accessible, style = style, color = color, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

/** Only shorten identical ellipsized labels. Keep whole words from the start and the differing end. */
internal fun pairedTitle(title: String, partners: List<String>, visibleEnd: (String) -> Int): String {
    val end = visibleEnd(title)
    if (end == title.length) return title
    val visible = title.take(end)
    val shared = partners.asSequence()
        .filter { it != title && it.length > end && it.startsWith(visible) && visibleEnd(it) == end }
        .map { it.commonPrefixWith(title) }.maxByOrNull { it.length } ?: return title

    val start = shared.lastIndexOf(' ') + 1
    val variant = title.substring(start).trim()
    val first = variant.substringBefore(' ')
    fun fit(head: String): String? {
        val candidate = "$head … $variant"
        val kept = visibleEnd(candidate)
        if (kept == candidate.length) return candidate
        // A long shared ending can still leave room for the whole distinguishing word.
        return if (kept >= candidate.length - variant.length + first.length) "$head … $first" else null
    }
    // When a shared equipment/grip qualifier follows the exercise, keep "row" before "seated".
    val qualifier = Regex(" (with|med) ", RegexOption.IGNORE_CASE).find(shared)
    val exercise = qualifier?.let { shared.take(it.range.first).trim() }
    var head = title.take(minOf(end + 1, start)).substringBeforeLast(' ', "").trimEnd()
    while (head.isNotEmpty() && (exercise == null || head.length >= exercise.length)) {
        fit(head)?.let { return it }
        head = head.substringBeforeLast(' ', "").trimEnd()
    }
    var tail = exercise.orEmpty().substringAfter(' ', "")
    while (tail.isNotEmpty()) {
        fit(tail.replaceFirstChar { it.titlecase() })?.let { return it }
        tail = tail.substringAfter(' ', "")
    }
    while (head.isNotEmpty()) {
        fit(head)?.let { return it }
        head = head.substringBeforeLast(' ', "").trimEnd()
    }
    // A single unbroken word can itself be wider than both lines.
    return "… " + if (start < end && shared.length < title.length) title.drop(shared.length) else variant
}
