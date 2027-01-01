package dev.kalle.training

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private val logged = SetRow(weight = "77.5", reps = "4", done = true, manualWeight = false)
private val prior = SetRow(weight = "65", reps = "10", done = true)
private fun bench(vararg sets: SetRow) = Occurrence(exerciseId = "classic-0", name = "Bench press",
    equipment = "Barbell", sets = sets.toList())

class PreviousSetCopyChecks {
    private fun copy(o: Occurrence) = o.edited(0, Field.Weight, prior.weight).edited(0, Field.Reps, prior.reps)

    @Test fun ignoreBlankUncheckedAndIdenticalNumbersAndRejectAStaleUndo() {
        for (row in listOf(logged.copy(weight = ""), logged.copy(done = false),
            logged.copy(weight = "65.0", reps = "10"))) {
            val before = bench(row)
            assertNull(PreviousSetCopy.capture(before, copy(before), 0))
        }
        val before = bench(logged)
        val copied = copy(before)
        val undo = PreviousSetCopy.capture(before, copied, 0)!!
        for (changed in listOf(copied.edited(0, Field.Reps, "9"), copied.copy(sets = emptyList()),
            copied.copy(sets = listOf(copied.sets.first().copy(done = false))), copied.copy(id = id()))) {
            assertFalse(undo.available(changed))
            assertSame(changed, undo.restore(changed))
        }
    }

    @Test fun restoreAutomaticFollowersWithoutWritingOverNewWork() {
        fun automatic() = SetRow(weight = "60", reps = "5", manualWeight = false, manualReps = false)
        val before = bench(logged, automatic(), automatic(), automatic(), SetRow(weight = "55"))
        val copied = copy(before)
        val undo = PreviousSetCopy.capture(before, copied, 0)!!
        assertEquals(before, undo.restore(copied))
        val added = automatic()
        val completed = copied.sets[2].copy(done = true)
        val changed = copied.copy(comment = "Later", sets = listOf(added, copied.sets[0],
            copied.sets[1].with(Field.Reps, "12"), completed, copied.sets[3].with(Field.Weight, "65")))
        val restored = undo.restore(changed)
        assertEquals(changed.copy(sets = listOf(added, logged, before.sets[1].with(Field.Reps, "12"),
            completed, before.sets[3].with(Field.Weight, "65"))), restored)
        assertFalse(undo.available(restored))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h700dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class PreviousSetCopyUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val earlier = Session(name = "Earlier", started = 100L, ended = 200L, exercises = listOf(bench(prior)))
    private val other = SetRow(weight = "45", reps = "6", done = true)
    private val later = Session(name = "Later", started = 300L, ended = 400L, exercises = listOf(bench(logged, other)))
    private val comparison get() = ui.onNodeWithContentDescription("Last time 65 kg, 10 reps")

    private fun show(session: Session = later, active: Boolean = false): Store {
        val store = Store(ui.activity)
        store.change { Book(sessions = listOf(earlier, if (active) session.copy(ended = null) else session),
            activeId = if (active) session.id else null) }
        ui.setContent { TrainingTheme { TrainingApp(store) } }
        if (active) ui.onNodeWithContentDescription("Continue Later", substring = true).performClick()
        else {
            ui.onNodeWithText("History").performClick()
            ui.onNodeWithText("Later").performClick()
        }
        return store
    }

    @Test fun previousCopyAndExerciseRemovalRemainIndependentlyReversible() {
        val squat = Occurrence(exerciseId = "classic-1", name = "Squat", equipment = "Barbell", sets = listOf(SetRow()))
        val session = later.copy(exercises = later.exercises + squat)
        val store = show(session)
        ui.onNodeWithContentDescription("Squat settings").performClick()
        ui.onNodeWithText("Remove from workout").performClick()
        comparison.performClick()
        ui.onAllNodesWithText("Undo").assertCountEquals(2)
        ui.onNodeWithContentDescription("Undo copy", substring = true).performClick()
        ui.runOnIdle { assertEquals(later, store.book.sessions.last()) }
        ui.onNodeWithText("Undo").performClick()
        ui.runOnIdle { assertEquals(session, store.book.sessions.last()) }
    }

    @Test fun repeatTapKeepsTheOriginalUndoAndAnotherEditSurvivesReopening() {
        val store = show()
        comparison.performClick()
        comparison.performClick()
        ui.runOnIdle {
            assertEquals(later.lifted() + 340, store.book.sessions.last().lifted(), .001)
            assertEquals(65.0, store.book.bests("classic-0").heaviest!!.set.load()!!, .001)
        }
        ui.onNodeWithContentDescription("Complete set 45 kg, 6 reps").performClick()
        ui.onNodeWithText("Train again").assertIsDisplayed()
        ui.onNodeWithText("Undo").assertIsDisplayed().performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithText("Later").performClick()
        ui.onNodeWithContentDescription("Complete set 77.5 kg, 4 reps").assertIsOn()
        ui.runOnIdle {
            val saved = Store(ui.activity).book
            assertEquals(earlier, saved.sessions.first())
            assertEquals(listOf(logged, other.copy(done = false)), saved.sessions.last().exercises.single().sets)
            assertEquals(310.0, saved.sessions.last().lifted(), .001)
            assertEquals(logged, saved.bests("classic-0").heaviest!!.set)
        }
    }

    @Test fun aLaterChangeToTheCopiedRowRetiresUndoAndUncheckedCopiesStayQuiet() {
        show()
        comparison.performClick()
        ui.onNodeWithText("Undo").assertIsDisplayed()
        ui.onNodeWithContentDescription("Complete set 65 kg, 10 reps").performClick()
        ui.onNodeWithText("Undo").assertDoesNotExist()
        comparison.performClick()
        ui.onNodeWithText("Undo").assertDoesNotExist()
    }

    @Test fun checkingALiveSetDoesNotChangeTheCopyShortcut() {
        val store = show(active = true)
        comparison.performClick()
        ui.onNodeWithText("Undo").assertDoesNotExist()
        ui.runOnIdle { assertEquals(later.lifted() + 340, store.book.sessions.last().lifted(), .001) }
    }
}
