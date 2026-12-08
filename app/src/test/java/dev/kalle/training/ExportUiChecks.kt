package dev.kalle.training

import android.graphics.Bitmap
import android.graphics.Canvas
import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowActivity
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun exportsOnlyAppearInTheRelevantTopRightMenus() {
        val context = RuntimeEnvironment.getApplication()
        context.getSharedPreferences("view", 0).edit().clear().commit()
        val store = Store(context)
        val o = Occurrence(exerciseId = "bench", name = "Bench press", equipment = "Barbell")
        val w = Workout(name = "Upper body", exercises = listOf(o))
        store.change { Book(workouts = listOf(w), sessions = listOf(Session(name = "Previous upper", exercises = listOf(o)))) }
        ui.setContent { TrainingTheme { TrainingApp(store) } }
        ui.onNodeWithText("History").performClick()
        ui.onNodeWithText("Export as PDF").assertDoesNotExist()
        ui.onNodeWithText("Export as CSV").assertDoesNotExist()
        ui.onNodeWithContentDescription("History options").performClick()
        ui.onNodeWithText("Export as PDF").assertIsDisplayed()
        ui.onNodeWithText("Export as CSV").assertIsDisplayed()
        capture("history-menu")
        ui.onNodeWithText("Export as CSV").performClick()
        val csvDialog = awaitSaveDialog()
        assertEquals(Intent.ACTION_CREATE_DOCUMENT, csvDialog.intent.action)
        assertEquals("text/csv", csvDialog.intent.type)
        assertEquals("training-history-all.csv", csvDialog.intent.getStringExtra(Intent.EXTRA_TITLE))
        // Cancel returns to the same history and leaves every stored row untouched.
        ui.runOnIdle { shadowOf(ui.activity).receiveResult(csvDialog.intent, Activity.RESULT_CANCELED, null) }
        ui.onNodeWithText("Previous upper").assertIsDisplayed()
        assertEquals(1, store.book.sessions.size)
        ui.onNodeWithContentDescription("History options").performClick()
        ui.onNodeWithText("Export as CSV").performClick()
        val saveDialog = awaitSaveDialog()
        val saved = File(context.cacheDir, "saved-history.csv").apply { delete() }
        ui.runOnIdle { shadowOf(ui.activity).receiveResult(saveDialog.intent, Activity.RESULT_OK, Intent().setData(Uri.fromFile(saved))) }
        ui.waitUntil(15_000) { saved.isFile && saved.length() > 5 }
        assertTrue(saved.readText().contains("Previous upper"))
        // The tab action exits this context; the workout reuses its existing settings menu.
        ui.onNodeWithText("Workouts").performClick()
        ui.onNodeWithContentDescription("Edit Upper body").performClick()
        ui.onNodeWithText("Print-friendly PDF").assertDoesNotExist()
        ui.onNodeWithContentDescription("Workout settings").performClick()
        ui.onNodeWithText("Print-friendly PDF").assertIsDisplayed()
        ui.onNodeWithText("Delete workout").assertIsDisplayed()
        capture("workout-menu")
    }

    private fun awaitSaveDialog(): ShadowActivity.IntentForResult {
        var result: ShadowActivity.IntentForResult? = null
        ui.waitUntil(15_000) { result = shadowOf(ui.activity).nextStartedActivityForResult; result != null }
        return result!!
    }

    private fun capture(name: String) {
        val directory = File("build/verification/exports").apply { mkdirs() }
        ui.runOnIdle {
            val decor = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            android.view.inspector.WindowInspector.getGlobalWindowViews().forEach { view ->
                val location = IntArray(2); view.getLocationOnScreen(location)
                canvas.save(); canvas.translate(location[0].toFloat(), location[1].toFloat()); view.draw(canvas); canvas.restore()
            }
            File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }
}
