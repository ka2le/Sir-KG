package dev.kalle.training

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.inspector.WindowInspector
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h760dp-hdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TapeValueUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun decimalKeepsBothMarksWhenSelectingANeighbour() {
        checkTape(listOf("11.5", "12", "12.5", "13", "13.5"), 95, "curl")
    }

    @Test fun decimalWithoutARecordKeepsTheWholeMarker() {
        checkTape(listOf("21.5", "22", "22.5", "23", "23.5"), 95, "row", record = false)
    }

    @Test fun compactDecimalKeepsTheMarkerWithLargeText() {
        checkTape(listOf("11.5", "12", "12.5", "13", "13.5"), 73, "compact", record = false, scale = 1.45f)
    }

    @Test fun longDecimalAndRecordStillFitAtLargeScale() {
        checkTape(listOf("156", "157", "157.5", "158", "159"), 95, "leg", scale = 1.45f)
    }

    @Test fun twoDigitRepsWithALongerTickKeepTheMarkerWithoutARecord() {
        checkTape(listOf("8", "9", "10", "11", "12"), 76, "count", record = false, reps = true)
    }

    @Test fun ordinaryWeightStillShowsBothMarksSideBySide() {
        checkTape(listOf("24", "24.5", "25", "25.5", "26"), 95, "short", inlineMarks = true)
    }

    @Test fun twoDigitRepsKeepBothMarks() {
        checkTape(listOf("8", "9", "10", "11", "12"), 76, "reps", reps = true)
    }

    @Test fun compactFloatingTapeKeepsSwedishMarksWithLargeText() {
        val language = if (AppLanguage.swedish) "sv" else null
        try {
            AppLanguage.restore("sv")
            checkTape(listOf("11.5", "12", "12.5", "13", "13.5"), 76, "floating-sv", floating = true, scale = 1.45f)
        } finally {
            AppLanguage.restore(language)
        }
    }

    private fun checkTape(values: List<String>, plate: Int, name: String, record: Boolean = true, inlineMarks: Boolean = false,
                          reps: Boolean = false, floating: Boolean = false, scale: Float = 1f) {
        var selected by mutableIntStateOf(2)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale)) {
                TrainingTheme {
                    // Minimum floating window after the exercise row's side padding.
                    Box(if (floating) Modifier.width(263.dp) else Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        ValueTape(values, selected, values[selected], TapeMarks(2, if (record) 2 else null),
                            { if (reps || values[it] == "25") 2 else 0 }, "Tape", plate.dp,
                            remove = if (floating) null else ({}), dismiss = {}, type = {}, decimal = !reps) { selected = it }
                    }
                }
            }
        }
        val marked = values[2].editorLabel()
        val next = values[3].editorLabel()
        val original = verifyMarks(marked, record, inlineMarks)
        capture(name)
        val keypad = ui.onNodeWithContentDescription(uiText("Digit 1", "Siffra 1"))
        val before = keypad.fetchSemanticsNode().boundsInRoot
        ui.onNodeWithText(next).performClick()
        ui.runOnIdle { assertEquals(3, selected) }
        val previous = verifyMarks(marked, record, inlineMarks)
        val current = textBounds(next)
        assertTrue(previous.bottom < current.top)
        assertEquals(original.right, previous.right, 1f)
        assertEquals(original.right, current.right, 1f)
        assertEquals(original.center.y, current.center.y, 1f)
        assertEquals(before, keypad.fetchSemanticsNode().boundsInRoot)
    }

    private fun verifyMarks(label: String, record: Boolean, inline: Boolean): Rect {
        val figure = textBounds(label)
        val marker = textBounds(uiText("LAST", "SIST"))
        assertTrue(marker.right <= figure.left)
        if (record) {
            val medal = ui.onNodeWithContentDescription(uiText("Personal best", "Personbästa"), useUnmergedTree = true)
                .assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            assertTrue(medal.right <= figure.left)
            if (inline) assertTrue(medal.right <= marker.left) else assertTrue(medal.bottom <= marker.top)
        }
        return figure
    }

    private fun textBounds(label: String): Rect {
        val node = ui.onNodeWithText(label, useUnmergedTree = true).assertIsDisplayed()
        val results = mutableListOf<TextLayoutResult>()
        node.performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
        assertFalse("Clipped $label", results.single().hasVisualOverflow)
        return node.fetchSemanticsNode().boundsInRoot
    }

    private fun capture(name: String) = ui.runOnIdle {
        val dir = File("build/verification/picker-annotations").apply { mkdirs() }
        val decor = ui.activity.window.decorView
        val bitmap = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        WindowInspector.getGlobalWindowViews().forEach { view ->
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
