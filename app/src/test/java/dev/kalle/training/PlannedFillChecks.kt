package dev.kalle.training

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun planned(kg: String, reps: String) =
    SetRow(weight = kg, reps = reps, manualWeight = false, manualReps = false)

private fun rowBlock(vararg sets: SetRow) = Occurrence(exerciseId = "classic-4", name = "Row",
    equipment = "Dumbbell", sets = sets.toList())

class PlannedFillChecks {
    @Test fun liveFillCrossesBlanksAndEquivalentNumbersButNeverResumesAfterAChange() {
        val rows = rowBlock(planned("22.5", "10"), planned("", ""), planned("22,50", "8"),
            planned("25", "10"), planned("22.5", "10"))
        val updated = rows.edited(0, Field.Weight, "23", activeSession = true)
            .edited(0, Field.Reps, "11", activeSession = true)
        assertEquals(listOf("23", "23", "23", "25", "22.5"), updated.sets.map { it.weight })
        assertEquals(listOf("11", "11", "8", "10", "10"), updated.sets.map { it.reps })
        assertTrue(updated.sets.drop(1).none { it.touched })
        // Preparation and history retain their previous fill across untouched targets.
        assertTrue(rows.edited(0, Field.Weight, "23").sets.all { it.weight == "23" })
    }

    @Test fun anEmptyStartFillsOnlyBlanksEvenWhenTheDefaultMatchesTheNextTarget() {
        val rows = rowBlock(planned("", ""), planned("", ""), planned("10", "8"), planned("", ""))
        for (field in Field.entries) {
            val followers = rows.followers(0, field, activeSession = true)
            assertEquals(setOf(rows.sets[1].id), followers)
        }
    }

    @Test fun aManualValueInEitherColumnOrACheckStopsBothRuns() {
        val target = planned("25", "10")
        for (barrier in listOf(target.copy(manualWeight = true), target.copy(manualReps = true), target.copy(done = true))) {
            val rows = rowBlock(planned("25", "10"), barrier, planned("25", "10"))
            val changed = rows.edited(0, Field.Weight, "23", activeSession = true)
                .edited(0, Field.Reps, "9", activeSession = true)
            assertEquals(rows.sets.drop(1), changed.sets.drop(1))
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PlannedFillUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val earlier = Session(name = "Earlier", started = 100L, ended = 200L,
        exercises = listOf(rowBlock(SetRow(weight = "20", reps = "12", done = true))))

    private fun show(block: Occurrence, floating: Boolean): Store {
        val store = Store(ui.activity)
        val live = Session(name = "Pull", started = 300L, exercises = listOf(block), lastCompleted = 400L)
        store.change { Book(sessions = listOf(earlier, live), activeId = live.id) }
        val target = mutableStateOf<EditTarget?>(null)
        ui.setContent {
            TrainingTheme {
                if (floating) FloatingWorkout(store, target, { _, _ -> }, {}, {}, {})
                else TrainingApp(store)
            }
        }
        if (!floating) ui.onNodeWithContentDescription("Continue Pull", substring = true).performClick()
        return store
    }

    @Test fun fullWorkoutKeepsTheOriginalRunsThroughTypingAndPreviousCopy() {
        val store = show(rowBlock(planned("22.5", "10"), planned("25", "10"),
            planned("25", "1"), planned("22.5", "10")), floating = false)
        fun type(description: String, digits: String) {
            ui.onNodeWithContentDescription(description).performClick()
            for (key in digits) ui.onNodeWithContentDescription("Digit $key").performClick()
            ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        }
        type("Weight, set 1: 22.5 kg", "23")
        // The intermediate 1 matches set three. It must not extend the run to that set.
        type("Reps, set 1: 10", "11")
        ui.runOnIdle {
            val sets = store.book.sessions.last().exercises.single().sets
            assertEquals(listOf("23", "25", "25", "22.5"), sets.map { it.weight })
            assertEquals(listOf("11", "11", "1", "10"), sets.map { it.reps })
        }
        ui.onNodeWithContentDescription("Last time 20 kg, 12 reps").performClick()
        ui.runOnIdle {
            val saved = Store(ui.activity).book
            val sets = saved.sessions.last().exercises.single().sets
            assertEquals(listOf("20", "25", "25", "22.5"), sets.map { it.weight })
            assertEquals(listOf("12", "12", "1", "10"), sets.map { it.reps })
            assertEquals(earlier, saved.sessions.first())
            assertEquals(400L, saved.sessions.last().lastCompleted)
        }
    }

    @Test fun floatingEditsCheckUndoAndCopyLeaveTheHiddenProgressionIntact() {
        val next = planned("27.5", "8")
        val store = show(rowBlock(planned("25", "10"), next), floating = true)
        ui.onNodeWithContentDescription("Reps, set 1: 10").performClick()
        ui.onNodeWithContentDescription("Digit 9").performClick()
        ui.onNodeWithContentDescription("Complete set 25 kg, 9 reps").performClick()
        ui.onNodeWithContentDescription("Reps, set 2: 8").assertIsDisplayed()
        ui.onNodeWithText("Undo").performClick()
        ui.onNodeWithContentDescription("Weight, set 1: 25 kg").performClick()
        ui.onNodeWithContentDescription("Digit 2").performClick()
        ui.onNodeWithContentDescription("Digit 6").performClick()
        ui.onNodeWithContentDescription("Weight, set 1: 26 kg").performClick()
        ui.runOnIdle {
            val live = store.book.sessions.last()
            assertEquals(400L, live.lastCompleted)
            assertEquals(next, live.exercises.single().sets.last())
        }
        ui.onNodeWithContentDescription("Last time 20 kg, 12 reps").performClick()
        ui.runOnIdle {
            val sets = Store(ui.activity).book.sessions.last().exercises.single().sets
            assertEquals("20kg×12", sets.first().summary())
            assertFalse(sets.first().done)
            assertEquals(next, sets.last())
        }
    }
}
