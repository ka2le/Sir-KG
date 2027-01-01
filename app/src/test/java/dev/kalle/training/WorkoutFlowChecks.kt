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
import java.time.LocalDate
import java.time.ZoneId

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutFlowChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    private fun show(book: Book): Store {
        val store = Store(ui.activity)
        store.change { book }
        ui.setContent { TrainingTheme { TrainingApp(store) } }
        return store
    }

    private fun lift(index: Int) = with(classics()[index]) {
        Occurrence(exerciseId = id, name = name, equipment = equipment,
            sets = listOf(SetRow(weight = "57.5", reps = "8", done = true)))
    }

    private fun at(minute: Int) = LocalDate.now().minusDays(1).atTime(8, minute)
        .atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test fun distinguishCollisionsAndReturnThroughExerciseToTheActiveWorkout() {
        val earlier = Session(name = "Upper A", started = at(35), exercises = listOf(lift(0), lift(4)))
        val later = Session(name = "Upper A", started = at(38), exercises = listOf(lift(4)))
        val active = Session(name = "Upper B", exercises = listOf(lift(4)))
        show(Book(sessions = listOf(earlier, later, active), activeId = active.id))
        ui.onNodeWithContentDescription("Continue Upper B", substring = true).performClick()
        ui.onNodeWithText("Row").performClick()
        ui.onNodeWithText("08:38").assertExists()
        ui.onNodeWithText("08:35").performScrollTo().performClick()
        ui.onNodeWithText("Bench press").performClick()
        ui.onNodeWithText("08:35").assertDoesNotExist()
        ui.onNodeWithText("Upper A").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Exercise name").assertTextContains("Bench press")
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Workout name").assertTextContains("Upper A")
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("08:35").assertIsDisplayed()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithContentDescription("Workout name").assertTextContains("Upper B")
    }

    @Test fun switchesIdentifyBothNamesAndOnlyCommitOnConfirmation() {
        val a = Workout(name = "Upper A", exercises = listOf(lift(0)))
        val b = Workout(name = "Upper B", exercises = listOf(lift(4)))
        val current = Session(name = b.name, exercises = b.exercises)
        val store = show(Book(workouts = listOf(a, b), sessions = listOf(current), activeId = current.id))
        ui.onNodeWithContentDescription("Start Upper B").performClick()
        ui.onNodeWithText("a new Upper B", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Continue current").performClick()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Start Upper A").performClick()
        ui.onNode(hasText("Upper B", substring = true) and hasText("Upper A", substring = true)).assertIsDisplayed()
        ui.runOnIdle { assertEquals(current, store.book.sessions.single()) }
        ui.onNodeWithText("Keep partial & start").performClick()
        ui.runOnIdle {
            assertNotNull(store.book.sessions.first().ended)
            assertEquals(current.exercises, store.book.sessions.first().exercises)
            assertEquals("Upper A", store.book.sessions.last().name)
            assertEquals(store.book.activeId, store.book.sessions.last().id)
        }
    }

    @Test fun doneAndBackRecoverLoggedWorkButReAddingRetiresTheUndo() {
        val bench = lift(0).copy(comment = "Paused")
        val past = Session(name = "Upper A", exercises = listOf(bench), started = at(35), ended = at(45))
        val store = show(Book(sessions = listOf(past)))
        ui.onNodeWithText("History").performClick()
        ui.onNodeWithText("1 start").assertIsDisplayed()
        ui.onNodeWithText("Upper A").performClick()
        fun remove() {
            ui.onNodeWithText("Add exercise").performClick()
            ui.onNodeWithText("Bench press").performClick()
        }
        remove()
        ui.onNodeWithText("Done").performClick()
        ui.runOnIdle { assertTrue(store.book.sessions.single().exercises.isEmpty()) }
        ui.onNodeWithText("Undo").performClick()
        ui.runOnIdle { assertEquals(past, Store(ui.activity).book.sessions.single()) }
        remove()
        ui.runOnIdle { ui.activity.onBackPressedDispatcher.onBackPressed() }
        ui.onNodeWithText("Undo").assertIsDisplayed()
        ui.onNodeWithText("Add exercise").performClick()
        ui.onNodeWithText("Bench press").performClick()
        ui.onNodeWithText("Done").performClick()
        ui.onNodeWithText("Undo").assertDoesNotExist()
        ui.runOnIdle { assertNotEquals(bench.id, store.book.sessions.single().exercises.single().id) }
    }
}
