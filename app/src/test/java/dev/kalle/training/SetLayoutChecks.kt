package dev.kalle.training

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.*
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

class PlatePositionChecks {
    @Test fun companionFitsOnTheRoomierSideWithoutMovingKeysOrRowCue() {
        var above = false
        var shift = 0
        val original = OverPlate(188, 246, 156) { shift = it }
        val expanded = OverPlate(188, 246, 156, 78, { above = it }) { shift = it }
        for (y in listOf(120, 310, 580, 820, 995)) {
            val row = IntRect(346, y - 36, 446, y + 36)
            fun place(plate: OverPlate, height: Int) = plate.calculatePosition(
                row, IntSize(540, 1140), LayoutDirection.Ltr, IntSize(450, height))
            val expected = place(original, 376)
            val previousShift = shift
            val popup = place(expanded, 454)
            assertEquals(y >= 570, above)
            assertEquals(expected, popup + IntOffset(0, if (above) 78 else 0))
            assertEquals(previousShift, shift)
        }
    }

    @Test fun markOnlyVerticalDisplacementAndClearItOnRealignment() {
        val shifts = mutableListOf<Int>()
        val plate = OverPlate(259, 246, 156) { shifts.add(it) }
        fun place(x: Int, y: Int) = plate.calculatePosition(
            IntRect(x - 50, y - 36, x + 50, y + 36), IntSize(540, 1140), LayoutDirection.Ltr, IntSize(450, 518)
        )
        assertEquals(IntOffset(72, 622), place(396, 995))
        assertEquals(IntOffset(72, 622), place(396, 881))
        assertEquals(IntOffset(72, 0), place(396, 150))
        assertEquals(IntOffset(0, 204), place(260, 463))
        assertEquals(listOf(114, 0, -109, 0), shifts)
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SetLayoutChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun reflowOnlyCrowdedComparisonsAndKeepCopyAndCheckTargets() {
        val previous = SetRow(weight = "152.5", reps = "12", done = true)
        val short = SetRow(weight = "45", reps = "6")
        val active = SetRow(weight = "157.5", reps = "12")
        fun leg(vararg sets: SetRow) = Occurrence(exerciseId = "classic-12", name = "Leg press",
            equipment = "Other", sets = sets.toList())
        val old = Session(name = "First", started = 100L, ended = 200L,
            exercises = listOf(leg(previous, short.copy(id = id(), done = true))))
        val live = Session(name = "Second", started = 300L, exercises = listOf(leg(active, short)))
        val store = Store(ui.activity)
        store.change { Book(sessions = listOf(old, live), activeId = live.id) }
        val width = mutableStateOf(360.dp)
        val scale = mutableStateOf(1f)
        ui.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, scale.value)) {
                Box(Modifier.width(width.value)) { TrainingTheme { TrainingApp(store) } }
            }
        }
        ui.onNodeWithContentDescription("Continue Second", substring = true).performClick()
        fun bounds(name: String) = ui.onNodeWithContentDescription(name).assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        fun readable(text: String) {
            val results = mutableListOf<TextLayoutResult>()
            ui.onNodeWithText(text, useUnmergedTree = true).performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(results) }
            assertFalse("Clipped $text at ${width.value} × ${scale.value}", results.single().hasVisualOverflow)
        }
        for (size in listOf(360.dp, 320.dp)) for (factor in listOf(1f, 1.45f)) {
            ui.runOnIdle { width.value = size; scale.value = factor }
            val last = bounds("Last time ${previous.spoken()}")
            val weight = bounds("Weight, set 1: 157.5 kg")
            val check = bounds("Complete set ${active.spoken()}")
            assertTrue(last.width >= check.width && last.height >= check.height)
            assertEquals(check.center.y, weight.center.y, 1f)
            assertEquals(check.right, bounds("Complete set ${short.spoken()}").right, 1f)
            if (factor == 1f) assertEquals(weight.center.y, last.center.y, 1f)
            else assertTrue(last.bottom <= weight.top)
            assertEquals(bounds("Weight, set 2: 45 kg").center.y, bounds("Last time ${short.spoken()}").center.y, 1f)
            readable(figure(previous, inEditor = true).text)
            readable(figure(short, inEditor = true).text)
            readable(active.weight.editorLabel())
        }
        ui.onNodeWithContentDescription("Last time ${previous.spoken()}").performClick()
        ui.onNodeWithContentDescription("Complete set ${previous.spoken()}").performClick().assertIsOn()
        ui.runOnIdle {
            assertEquals(listOf(previous.copy(id = active.id), short), store.book.sessions.last().exercises.single().sets)
        }
    }
}
