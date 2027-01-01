package dev.kalle.training

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class FloatingWorkoutUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun expandingSkipsCompletedSetsAndEditsOnlyTheSelectedRow() {
        val store = Store(ui.activity)
        val bench = Occurrence(exerciseId = "bench", name = "Bench press", equipment = "Barbell",
            sets = (1..5).map { SetRow(weight = "50", reps = "$it", done = it == 1 || it == 3) })
        val other = bench.copy(id = "other", name = "Squat", sets = listOf(SetRow()))
        val session = Session(name = "Lift", exercises = listOf(bench, other))
        store.change { Book(sessions = listOf(session), activeId = session.id) }
        val target = mutableStateOf<EditTarget?>(null)
        ui.setContent { TrainingTheme { FloatingWorkout(store, target, { _, _ -> }, {}, {}, {}) } }
        ui.onNodeWithText("Set 2/5").assertIsDisplayed()
        ui.onNodeWithText("Set 4/5").assertDoesNotExist()
        ui.onNodeWithContentDescription("Resize floating workout").performTouchInput {
            swipe(center, center + Offset(0f, 430f))
        }
        ui.onNodeWithText("Set 3/5").assertDoesNotExist()
        ui.onNodeWithText("Set 4/5").assertIsDisplayed()
        ui.onNodeWithText("Set 5/5").assertIsDisplayed()
        ui.onAllNodesWithText("kg").assertCountEquals(1)
        ui.onAllNodesWithText("reps").assertCountEquals(1)
        ui.onNodeWithText("Squat").assertDoesNotExist()
        ui.onNodeWithContentDescription("Reps, set 4: 4").performClick()
        ui.onNodeWithContentDescription("Digit 6").performClick()
        ui.onNodeWithContentDescription("Complete set 4, 50 kg, 6 reps").performClick()
        ui.onNodeWithText("Set 4/5").assertDoesNotExist()
        ui.onNodeWithText("Set 4 · Bench press").assertIsDisplayed()
        ui.onNodeWithText("Undo").performClick()
        ui.runOnIdle {
            val saved = store.book.sessions.single().exercises
            assertEquals(other, saved.last())
            assertEquals(listOf("1", "2", "3", "6", "5"), saved.first().sets.map { it.reps })
            assertEquals(bench.sets.map { it.done }, saved.first().sets.map { it.done })
        }
    }

    @Test fun completingLastSetKeepsWorkoutActiveAndUndoRestoresThePreviousClock() {
        val store = Store(ui.activity)
        val set = SetRow(weight = "50", reps = "8")
        val bench = Occurrence(exerciseId = "bench", name = "Bench press", equipment = "Barbell",
            sets = listOf(set.copy(id = "done", done = true), set))
        val session = Session(name = "Lift", exercises = listOf(bench), lastCompleted = System.currentTimeMillis() - 30000)
        val original = Book(sessions = listOf(session), activeId = session.id, rest = false)
        val target = mutableStateOf<EditTarget?>(null)
        store.change { original }
        ui.setContent { TrainingTheme { FloatingWorkout(store, target, { _, _ -> }, {}, {}, {}) } }
        ui.onNodeWithText("Set 2/2").assertIsDisplayed()
        ui.onNodeWithText("Set 1/2").assertDoesNotExist()
        ui.onNodeWithContentDescription("Complete set 50 kg, 8 reps").performClick()
        ui.onNodeWithText("All sets done").assertIsDisplayed()
        ui.onNodeWithContentDescription("Rest ", substring = true).assertDoesNotExist()
        ui.runOnIdle {
            assertEquals(session.id, store.book.activeId)
            assertTrue(store.book.sessions.single().complete)
        }
        ui.onNodeWithText("Undo").performClick()
        ui.onNodeWithText("Set 2/2").assertIsDisplayed()
        ui.runOnIdle { assertEquals(original, Store(ui.activity).book) }
    }
}
