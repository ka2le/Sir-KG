package dev.kalle.training

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h720dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class CommentUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()
    private val compact = mutableStateOf(false)

    private fun showApp(store: Store) {
        ui.setContent {
            Box(Modifier.heightIn(max = if (compact.value) 320.dp else 720.dp)) {
                TrainingTheme { TrainingApp(store) }
            }
        }
    }

    @Test fun showsOnlyTheMostRecentEarlierCommentWhileEditing() {
        val store = Store(ui.activity)
        val bench = Occurrence(exerciseId = "classic-0", name = "Bench press", equipment = "Barbell",
            sets = listOf(SetRow(weight = "50", reps = "8", done = true), SetRow(weight = "50", reps = "8")))
        val workout = Workout(name = "Upper body", exercises = listOf(bench))
        val now = System.currentTimeMillis()
        fun previous(days: Int, comment: String) = Session(name = "Push", started = now - days * 86_400_000L,
            exercises = listOf(bench.copy(comment = comment, sets = bench.sets.map { it.copy(id = id()) })))
        val last = "Stopped because my shoulder hurt."
        val older = "Used a narrower grip."
        val earlier = listOf(previous(3, ""), previous(7, last), previous(14, older))
        store.change { Book(workouts = listOf(workout), sessions = earlier) }
        showApp(store)
        ui.onNodeWithContentDescription("Start Upper body").performClick()
        ui.onNodeWithContentDescription("Bench press settings").performClick()
        ui.onNodeWithText("Add comment").performClick()
        val field = ui.onNodeWithContentDescription("Bench press comment")
        field.assertIsFocused().assertTextContains("")
        ui.onNodeWithText("Last comment").assertIsDisplayed()
        ui.onNodeWithText(last).assertIsDisplayed()
        ui.onNodeWithText(older).assertDoesNotExist()
        capture("last-comment")
        val today = "Felt good today."
        ui.runOnIdle { compact.value = true }
        field.performTextInput(today)
        field.assertIsFocused().assertIsDisplayed()
        ui.onNodeWithText(last).assertIsDisplayed()
        field.performImeAction()
        ui.runOnIdle { compact.value = false }
        ui.onNodeWithText("Last comment").assertDoesNotExist()
        field.performClick()
        ui.onNodeWithText(last).assertIsDisplayed()
        ui.onAllNodesWithContentDescription("Complete set 50 kg, 8 reps")[0].performClick()
        ui.onNodeWithText("Last comment").assertDoesNotExist()
        ui.onNodeWithText("Bench press").performClick()
        ui.onNodeWithText(today).assertIsDisplayed()
        ui.onNodeWithText(last).assertIsDisplayed()
        capture("exercise-with-sets")
        ui.onNodeWithText(last).performClick()
        field.performClick()
        ui.onNodeWithText(older).assertIsDisplayed()
        ui.onNodeWithText(today).assertDoesNotExist()
        ui.runOnIdle { assertEquals(earlier, store.book.sessions.dropLast(1)) }
    }

    @Test fun commentSurvivesKeepingAPartialSessionAndCanBeEditedOrClearedFromHistory() {
        val store = Store(ui.activity)
        val bench = Occurrence(exerciseId = "classic-0", name = "Bench press", equipment = "Barbell",
            sets = List(2) { SetRow(weight = "50", reps = "8") })
        val workout = Workout(name = "Upper body", exercises = listOf(bench))
        store.change { Book(workouts = listOf(workout)) }
        showApp(store)
        val plate = ui.onNodeWithContentDescription("Bench press settings")
        val field = ui.onNodeWithContentDescription("Bench press comment")
        val note = "Stopped because it hurt. I still had a few reps left."
        ui.onNodeWithContentDescription("Start Upper body").performClick()
        field.assertDoesNotExist()
        plate.performClick()
        capture("plate")
        ui.onNodeWithText("Add comment").performClick()
        ui.onNodeWithText("Last comment").assertDoesNotExist()
        field.assertIsFocused().performTextInput(note)
        ui.runOnIdle { compact.value = true }
        field.assertIsDisplayed().assertIsFocused().assertTextContains(note)
        capture("compact")
        field.performImeAction()
        ui.runOnIdle { compact.value = false }
        ui.onNodeWithText("End & keep partial").performScrollTo().performClick()
        ui.runOnIdle {
            val saved = Store(ui.activity).book
            assertEquals(note, saved.sessions.single().exercises.single().comment)
            assertEquals(workout, saved.workouts.single())
        }
        ui.onNodeWithText("Upper body").performClick()
        field.assertTextContains(note).assertIsDisplayed()
        capture("workout")
        plate.performClick()
        ui.onNodeWithText("Edit comment").performClick()
        val updated = "Stopped because my shoulder hurt."
        field.assertIsFocused().performTextReplacement(updated)
        field.performImeAction()
        ui.onNodeWithText("Bench press").performClick()
        ui.onNodeWithText(updated).assertIsDisplayed()
        ui.onNodeWithText("Set 1").assertDoesNotExist()
        capture("exercise")
        ui.onNodeWithText(updated).performClick()
        field.assertTextContains(updated).performClick().performTextClearance()
        field.performImeAction()
        field.assertDoesNotExist()
        ui.onNodeWithText("Bench press").performClick()
        ui.onNodeWithText(updated).assertDoesNotExist()
        ui.onNodeWithText("Completed sets and comments appear here.").assertIsDisplayed()
    }

    private fun capture(name: String) {
        val dir = File("build/verification/comments").apply { mkdirs() }
        ui.runOnIdle {
            val decor = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            android.view.inspector.WindowInspector.getGlobalWindowViews().forEach { view ->
                val location = IntArray(2)
                view.getLocationOnScreen(location)
                canvas.save()
                canvas.translate(location[0].toFloat(), location[1].toFloat())
                view.draw(canvas)
                canvas.restore()
            }
            File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
