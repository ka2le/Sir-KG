package dev.kalle.training

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w320dp-h700dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CompanionFieldChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val first = SetRow(weight = "10", reps = "12", done = true)
    private val curl = SetRow(weight = "12.5", reps = "9")
    private val next = SetRow(weight = "15", reps = "6", manualWeight = false, manualReps = false)

    private fun show(floating: Boolean = false): Store {
        val store = Store(ui.activity)
        val exercise = Occurrence(exerciseId = "classic-5", name = "Bicep curl", equipment = "Dumbbell",
            sets = listOf(first, curl, next))
        val live = Session(name = "Lunch", exercises = listOf(exercise))
        store.change { Book(sessions = listOf(live), activeId = live.id) }
        val target = mutableStateOf<EditTarget?>(null)
        ui.setContent { TrainingTheme {
            if (floating) FloatingWorkout(store, target, { _, _ -> }, {}, {}, {}) else TrainingApp(store)
        } }
        if (!floating) ui.onNodeWithContentDescription("Continue Lunch", substring = true).performClick()
        return store
    }

    private fun assertResult(store: Store, done: Boolean) = ui.runOnIdle {
        val session = store.book.sessions.single()
        assertEquals(listOf(first, curl.copy(weight = "13", reps = "8", done = done), next), session.exercises.single().sets)
        assertEquals(done, session.lastCompleted != null)
    }

    @Test fun bothValuesInSixTapsIncludingTheCheck() {
        val store = show()
        ui.onNodeWithContentDescription("Weight, set 2: 12.5 kg").performClick()
        ui.onNodeWithText("13").performClick()
        ui.onNodeWithText("9 reps").assertHeightIsAtLeast(48.dp).performClick()
        val eight = ui.onNode(hasText("8") and hasAnyAncestor(hasContentDescription("Repetitions")))
        eight.performClick()
        ui.onNodeWithText("13 kg").assertIsDisplayed()
        eight.performClick()
        ui.onNodeWithContentDescription("Digit 1").assertDoesNotExist()
        assertResult(store, false)
        ui.onNodeWithContentDescription("Complete set 13 kg, 8 reps").performClick()
        assertResult(store, true)
    }

    @Test fun repsToWeightKeepsTheRowAndStartsAFreshKeypadEntry() {
        val store = show()
        ui.onNodeWithContentDescription("Reps, set 2: 9").performClick()
        ui.onNodeWithContentDescription("Digit 8").performClick()
        ui.onNodeWithText("12,5 kg").assertHeightIsAtLeast(48.dp).performClick()
        ui.onNodeWithContentDescription("Digit 1").performClick()
        ui.onNodeWithContentDescription("Digit 3").performClick()
        ui.onNodeWithText("8 reps").performClick()
        ui.onNodeWithText("13 kg").assertIsDisplayed()
        assertResult(store, false)
    }

    @Test fun floatingUsesBothVisiblePlatesAndTheExistingCheck() {
        val store = show(floating = true)
        ui.onNodeWithContentDescription("Weight, set 2: 12.5 kg").performClick()
        ui.onNodeWithText("13").performClick()
        ui.onNodeWithContentDescription("Reps, set 2: 9").performClick()
        ui.onNodeWithContentDescription("Digit 8").performClick()
        ui.onNodeWithContentDescription("Weight, set 2: 13 kg").performClick()
        ui.onNodeWithContentDescription("Weight in kg").assertIsDisplayed()
        assertResult(store, false)
        ui.onNodeWithContentDescription("Complete set 13 kg, 8 reps").performClick()
        assertResult(store, true)
        ui.onNodeWithText("Undo").performClick()
        assertResult(store, false)
    }
}
