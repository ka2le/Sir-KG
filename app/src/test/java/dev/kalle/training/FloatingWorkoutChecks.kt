package dev.kalle.training

import org.junit.Assert.*
import org.junit.Test

class FloatingWorkoutChecks {
    private fun exercise(id: String, vararg done: Boolean, group: String? = null) =
        Occurrence(id, "same-exercise", "Row", "Dumbbell", done.map { SetRow(done = it) }, group)

    @Test fun swipingWrapsAndPreservesDraftsAcrossDuplicateOccurrences() {
        val first = exercise("first", true, false, true)
        val second = exercise("second", false)
        val rows = listOf(first, exercise("empty"), exercise("finished", true), second)
        assertEquals(1, first.nextSet)
        assertEquals(first, rows.nextPending())
        assertEquals(second, rows.adjacentPending(first.id, 1))
        assertEquals(second, rows.adjacentPending(first.id, -1))
        assertEquals(first, rows.adjacentPending(second.id, 1))
        assertEquals(listOf(true, false, true), first.sets.map { it.done })
        assertEquals(first, rows.nextPending(first.id))
    }

    @Test fun supersetsResumeMidRoundAndSkipFinishedOrShorterPartners() {
        val a = exercise("a", true, false, false, group = "superset")
        val b = exercise("b", false, false, group = "superset")
        val c = exercise("c", true, group = "superset")
        val free = exercise("free", false)
        val rows = listOf(a, free, b, c)
        assertEquals(b, rows.nextPending())
        assertEquals(b, rows.nextPending(a.id))
        val roundTwo = listOf(a, free, b.copy(sets = b.sets.mapIndexed { i, it -> it.copy(done = i == 0) }), c)
        assertEquals(a, roundTwo.nextPending(b.id))
        val last = listOf(a, free, c)
        assertEquals(a, last.nextPending(a.id))
        assertEquals(free, listOf(c, free).nextPending(c.id))
        assertNull(listOf(c).nextPending(c.id))
        assertNull(emptyList<Occurrence>().nextPending())
    }
}
