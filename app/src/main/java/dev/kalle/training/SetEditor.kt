package dev.kalle.training

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

/** Both workout views use the same defaults, edit propagation, validation, records and rest clock. */
internal class SetEditor(
    private val store: Store,
    private val selected: String,
    private val rows: List<Occurrence>,
    private val history: History,
    target: MutableState<EditTarget?>,
    private val focus: FocusManager,
    private val haptic: HapticFeedback,
    private val change: (String, Boolean, (Occurrence) -> Occurrence) -> Unit
) {
    private var editing by target
    private val activeSession get() = selected == store.book.activeId
    private fun changeOccurrence(id: String, adjust: Boolean = false, f: (Occurrence) -> Occurrence) = change(id, adjust, f)

    // An empty value starts from last time at this set position, then the set above, then a plain default.
    fun startValue(o: Occurrence, index: Int, field: Field): String {
        val ordinal = rows.ordinal(o)
        (history.done(o.exerciseId, ordinal, index) ?: history.planned(o.exerciseId, ordinal, index))?.text(field)?.takeIf { it.isNotBlank() }?.let { return it }
        o.sets.take(index).lastOrNull { it.text(field).isNotBlank() }?.let { return it.text(field) }
        return if (field == Field.Reps) "8" else when (o.equipment) { "Barbell" -> "20"; "Body weight" -> "0"; else -> "10" }
    }
    fun openEditor(o: Occurrence, row: SetRow, field: Field, toggleOff: Boolean = true) {
        val current = editing
        if (toggleOff && current != null && current.setId == row.id && current.field == field) { editing = null; return }
        val index = o.sets.indexOfFirst { it.id == row.id }
        if (index < 0) return
        // Keep the run from before any default, keypad digit or tape movement changed the value.
        val followers = o.followers(index, field, activeSession)
        editing = EditTarget(row.id, field, followers)
        if (row.text(field).isBlank()) { val v = startValue(o, index, field); changeOccurrence(o.id) { it.withValue(row.id, field, v, followers, manual = false) } }
    }
    fun setValue(o: Occurrence, row: SetRow, field: Field, value: String) {
        val followers = editing?.takeIf { it.setId == row.id && it.field == field }?.followers ?: emptySet()
        changeOccurrence(o.id, adjust = true) { it.withValue(row.id, field, value, followers) }
    }
    // Copy each column with the same fill rules as a picker edit.
    fun useLast(o: Occurrence, row: SetRow, last: SetRow, historical: Boolean = false): PreviousSetCopy? {
        focus.clearFocus()
        if (editing?.setId == row.id) editing = null
        var undo: PreviousSetCopy? = null
        changeOccurrence(o.id) { x ->
            val at = x.sets.indexOfFirst { it.id == row.id }
            if (at < 0) return@changeOccurrence x
            val updated = x.edited(at, Field.Weight, number(last.load()!!), activeSession)
                .edited(at, Field.Reps, last.count()!!.toString(), activeSession)
            if (historical) undo = PreviousSetCopy.capture(x, updated, at)
            updated
        }
        return undo
    }
    fun toggle(o: Occurrence, r: SetRow) {
        focus.clearFocus()
        // A set that can't be completed yet opens the value it is missing.
        if (!r.valid() && !r.done) { openEditor(o, r, if (r.load() == null) Field.Weight else Field.Reps, toggleOff = false); return }
        if (editing?.setId == r.id) editing = null
        val before = store.book.bests(o.exerciseId)
        store.change { b ->
            val current = b.sessions.first { it.id == selected }
            b.session(current.copy(exercises = current.exercises.map { if (it.id == o.id) it.copy(sets = it.sets.map { row -> if (row.id == r.id) row.copy(done = !r.done) else row }) else it },
                lastCompleted = if (!r.done && b.activeId == selected) System.currentTimeMillis() else current.lastCompleted))
        }
        if (!r.done) {
            // A new record shows as the medal on this set; the haptic marks the moment.
            val after = store.book.bests(o.exerciseId)
            val record = listOf(after.heaviest to before.heaviest, after.volume to before.volume, after.estimate to before.estimate).any { (now, was) -> now?.set?.id == r.id && was?.set?.id != r.id }
            if (record) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}
