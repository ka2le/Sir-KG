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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "sv-rSE-w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LanguageUiChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun emptyHistoryOffersAppLanguageAndKeepsTheCurrentTab() {
        val context = ui.activity
        val store = Store(context)
        store.change { Book() }
        AppLanguage.load(context)
        try {
            ui.setContent { LanguageContent { TrainingTheme { TrainingApp(store) } } }
            ui.onNodeWithText("History").performClick()
            ui.onNodeWithContentDescription("History options").performClick()
            ui.onNodeWithText("Export as PDF").assertDoesNotExist()
            ui.onNodeWithText("Share workout history with Calendar").assertIsOn().performClick().assertIsOff()
            ui.onNodeWithText("App language").performClick()
            ui.onNodeWithText("Svenska").performClick()
            ui.onNodeWithText("Appspråk").assertIsDisplayed()
            ui.onNodeWithText("Dela träningshistorik med Kalender").assertIsOff()
            ui.runOnIdle { assertFalse(WorkoutCalendar.enabled(context.applicationContext)) }
            ui.onNodeWithText("Här visas dina träningspass.").assertIsDisplayed()
            ui.runOnIdle {
                AppLanguage.restore(null)
                AppLanguage.load(context)
                assertTrue(AppLanguage.swedish)
            }
            ui.onNodeWithText("English").performClick()
            ui.onNodeWithText("Share workout history with Calendar").assertIsOff().performClick().assertIsOn()
            ui.onNodeWithText("Your training sessions will appear here.").assertIsDisplayed()
            ui.runOnIdle {
                AppLanguage.load(context)
                assertFalse(AppLanguage.swedish)
            }
        } finally {
            AppLanguage.choose(context, false)
        }
    }
}
