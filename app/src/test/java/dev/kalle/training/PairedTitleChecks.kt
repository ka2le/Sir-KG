package dev.kalle.training

import org.junit.Assert.assertEquals
import org.junit.Test

class PairedTitleChecks {
    private val base = "Seated cable row with neutral grip, "
    private val left = base + "left arm"
    private val right = base + "right arm"
    private val wide = "Seated cable row with wide grip"

    // Stand in for Compose's measured visible end, with an explicit cutoff for each layout.
    private fun label(name: String, others: List<String>, end: Int) =
        pairedTitle(name, others) { minOf(it.length, end) }

    @Test fun bothOrdersKeepTheExerciseAndSideWhenTheOrdinaryLabelsCollide() {
        for (pair in listOf(listOf(left, right), listOf(right, left))) {
            for (name in pair) {
                val others = pair - name + wide
                val side = name.removePrefix(base)
                assertEquals("Seated cable row with … $side", label(name, others, 34))
                assertEquals("Seated cable row … ${side.substringBefore(' ')}", label(name, others, 24))
                assertEquals(name, label(name, others, 60))
            }
        }
    }

    @Test fun preserveUnpairedShortIdenticalAndAlreadyDistinctLabels() {
        assertEquals(left, label(left, emptyList(), 24))
        assertEquals("Pull-up", label("Pull-up", listOf(right), 24))
        assertEquals(left, label(left, listOf(left), 24))
        assertEquals(wide, label(wide, listOf(left, right), 24))
        assertEquals(right, label(right, listOf(left), base.length + 1))
    }

    @Test fun shortSpaceStillIdentifiesTheLiftAndSide() {
        assertEquals("Cable row … left", label(left, listOf(right), 16))
        assertEquals("Row … right", label(right, listOf(left), 11))
    }

    @Test fun keepTheEntireDifferingWordEvenWhenItsStartIsShared() {
        val name = "Sittande rodd med kabel vänster"
        val other = "Sittande rodd med kabel växelvis"
        assertEquals("Sittande rodd … vänster", label(name, listOf(other), 24))
    }
}
