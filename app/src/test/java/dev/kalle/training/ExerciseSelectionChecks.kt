package dev.kalle.training

import org.junit.Assert.*
import org.junit.Test

class ExerciseSelectionChecks {
    private val lifts = classics()
    private fun lift(index: Int) = with(lifts[index]) {
        Occurrence(exerciseId = id, name = name, equipment = equipment,
            sets = listOf(SetRow(weight = "52.5", reps = "8", done = true), SetRow(weight = "45", reps = "7")))
    }

    private val bench = lift(0).copy(group = "pair", comment = "Paused")
    private val squat = lift(1).copy(group = "pair")
    private val empty = lift(2).copy(sets = blankSets("Barbell"))
    private val note = lift(3).copy(sets = emptyList(), comment = "Skipped")
    private val other = lift(4)
    private val original = listOf(bench, squat, empty, note)
    private val visit = ExerciseSelection(original)

    @Test fun restoreOnlyTheMissingLogsAndLeaveTheCurrentSessionEditsAlone() {
        val past = Session(name = "Upper A", exercises = listOf(squat, other), ended = 100L)
        val undo = visit.removedFrom(past)!!
        assertEquals(listOf(bench, note), undo.removed)
        val changed = squat.copy(comment = "Later", sets = squat.sets.map { it.copy(reps = "10") })
        val active = Session(name = past.name, exercises = original)
        val current = past.copy(exercises = listOf(changed, other, lift(5)))
        val book = Book(sessions = listOf(current, active), activeId = active.id)
        val restored = undo.restore(book)
        val expected = current.copy(exercises = listOf(bench, changed, note, other, current.exercises.last()))
        assertEquals(book.session(expected), restored)
        assertEquals(current.lifted() + 420, restored.sessions.first().lifted(), .001)
        assertEquals(book.activeId, restored.activeId)
        assertFalse(undo.available(restored))
    }

    @Test fun reselectingMultipleExercisesInEitherOrderRecoversTheOriginalRowsAndLinks() {
        val duplicate = bench.copy(id = id(), sets = listOf(SetRow(done = true)))
        val all = original + duplicate
        val selection = Codec.decodeSelection(Codec.encodeSelection(ExerciseSelection(all)))
        fun toggle(rows: List<Occurrence>, index: Int) = selection.toggle(rows, lifts[index]) { error("Expected existing rows") }
        val remaining = toggle(toggle(all, 0), 1)
        assertEquals(listOf(empty, note), remaining)
        assertEquals(all, toggle(toggle(remaining, 0), 1))
        assertEquals(all, toggle(toggle(remaining, 1), 0))
        assertNull(selection.removedFrom(Session(name = "Back", exercises = all - empty)))
    }

    @Test fun conflictOrMissingDestinationRetiresTheWholeAction() {
        val session = Session(name = "Upper A", exercises = listOf(squat, other))
        val undo = visit.removedFrom(session)!!
        val book = Book(sessions = listOf(session), activeId = session.id)
        listOf(book.copy(sessions = emptyList()), book.session(session.copy(exercises = listOf(other, squat))),
            book.session(session.copy(exercises = session.exercises + bench.copy(id = id(), sets = emptyList())))).forEach {
            assertFalse(undo.available(it))
            assertSame(it, undo.restore(it))
        }
    }

    @Test fun togglingANewPickRetainsItsPlaceWithoutCreatingUndoForIt() {
        val otherNew = lift(5)
        val first = visit.toggle(original, lifts[4]) { other }
        val both = visit.toggle(first, lifts[5]) { otherNew }
        val justSecond = visit.toggle(both, lifts[4]) { error("Expected removal") }
        assertNull(visit.removedFrom(Session(name = "Live", exercises = justSecond)))
        assertEquals(both, visit.toggle(justSecond, lifts[4]) { error("Expected same occurrence") })
    }

    @Test fun comparisonMatchesKeypadAndLeavesHistoryAndStorageAlone() {
        val row = SetRow(weight = "17.5", reps = "9")
        try {
            for (tag in listOf<String?>(null, "sv")) {
                AppLanguage.restore(tag)
                assertEquals("17,5kg×9", figure(row, inEditor = true).text)
                assertEquals(if (tag == null) "17.5kg×9" else "17,5kg×9", figure(row).text)
                assertEquals("17.5", row.weight)
                assertEquals("17,25", "17.25".editorLabel())
            }
        } finally { AppLanguage.restore(null) }
    }
}
