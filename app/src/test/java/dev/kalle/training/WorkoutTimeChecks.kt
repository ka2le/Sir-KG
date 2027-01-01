package dev.kalle.training

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LongState
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w360dp-h800dp-xxhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class WorkoutTimeChecks {
    @get:Rule val ui = createAndroidComposeRule<ComponentActivity>()

    @Test fun failedSaveKeepsTheOriginalAndRetryCommitsThePendingBook() {
        val store = Store(ui.activity)
        val first = Book(workouts = listOf(Workout(name = "Original")))
        val edited = first.copy(rest = false)
        store.change { first }
        val pending = File(ui.activity.filesDir, "training.json.new")
        check(pending.mkdir())
        store.change { edited }
        assertEquals("Retry saving", store.recoveryLabel)
        assertEquals(edited, store.book)
        assertEquals(first, Store(ui.activity).book)
        check(pending.delete())
        store.retry()
        assertEquals(null, store.error)
        assertEquals(edited, Store(ui.activity).book)
    }

    @Test fun failedFinalRenameIsRetryableAndTheUncommittedFileDoesNotReplaceHistoryOnLoad() {
        val store = Store(ui.activity)
        val base = File(ui.activity.filesDir, "training.json")
        val edited = Book(rest = false)
        check(base.mkdir())
        store.change { edited }
        assertEquals("Retry saving", store.recoveryLabel)
        check(base.delete())
        base.writeText(Codec.encode(Book()))
        assertEquals(Book(), Store(ui.activity).book)
        store.retry()
        assertEquals(edited, Store(ui.activity).book)
    }

    @Test fun legacyBackupIsValidatedBeforeRecoveryAndUnreadableDataRemainsIntact() {
        val base = File(ui.activity.filesDir, "training.json")
        val backup = File(base.path + ".bak")
        val previous = Book(workouts = listOf(Workout(name = "Recovered")))
        base.writeText(Codec.encode(Book()))
        backup.writeText("interrupted")
        val store = Store(ui.activity)
        store.change { previous }
        assertEquals("Retry opening training", store.recoveryLabel)
        assertEquals("interrupted", backup.readText())
        assertEquals(Book(), Codec.decode(base.readText()))
        backup.writeText(Codec.encode(previous))
        store.retry()
        assertEquals(previous, store.book)
        assertEquals(false, backup.exists())
        assertEquals(previous, Store(ui.activity).book)
    }

    @Test fun undoPastDeletionAfterStartingAnotherWorkout() = undoAfterStart(cancel = false)

    @Test fun undoCancellationAfterStartingAnotherWorkout() = undoAfterStart(cancel = true)

    private fun undoAfterStart(cancel: Boolean) {
        val store = Store(ui.activity)
        val now = System.currentTimeMillis()
        val a = Session(name = "First", exercises = emptyList(), started = now - 60_000, ended = if (cancel) null else now - 10_000)
        val b = Workout(name = "Next", exercises = listOf(Occurrence(exerciseId = "bench", name = "Bench press",
            equipment = "Barbell", sets = listOf(SetRow(weight = "50", reps = "8")))))
        store.change { Book(workouts = listOf(b), sessions = listOf(a), activeId = if (cancel) a.id else null) }
        ui.setContent { TrainingTheme { TrainingApp(store) } }
        if (cancel) {
            ui.onNodeWithContentDescription("Continue First", substring = true).performClick()
            ui.onNodeWithText("Cancel session").performClick()
        } else {
            ui.onNodeWithText("History").performClick()
            ui.onNodeWithText("First").performClick()
            ui.onNodeWithContentDescription("Workout settings").performClick()
            ui.onNodeWithText("Delete session").performClick()
            ui.onNodeWithText("Workouts").performClick()
        }
        ui.onNodeWithContentDescription("Start Next").performClick()
        ui.onNodeWithContentDescription("Complete set 50 kg, 8 reps").performClick()
        val next = ui.runOnIdle { store.book.sessions.single() }
        ui.onNodeWithText("Undo").performClick()
        ui.onNodeWithContentDescription("Rest 0:", substring = true).assertIsDisplayed()
        ui.onNodeWithContentDescription("Back").performClick()
        ui.onNodeWithContentDescription("Continue Next", substring = true).performClick()
        val saved = ui.runOnIdle { Store(ui.activity).book }
        assertEquals(next.id, saved.activeId)
        assertEquals(next, saved.sessions.first { it.id == next.id })
        val restored = saved.sessions.first { it.id == a.id }
        if (cancel) assertNotNull(restored.ended) else assertEquals(a, restored)
        ui.onNodeWithText("Finish workout").performClick()
        ui.runOnIdle {
            val finished = Store(ui.activity).book
            assertEquals(null, finished.activeId)
            assertNotNull(finished.sessions.first { it.id == next.id }.ended)
            assertEquals(restored, finished.sessions.first { it.id == a.id })
        }
    }

    @Test fun historyKeepsItsFilterAcrossMondayAndZoneChanges() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        var now = ZonedDateTime.parse("2026-11-29T23:45Z")
        val readNow = { now }
        val store = Store(ui.activity)
        val late = Session(name = "Late workout", started = now.minusMinutes(15).toInstant().toEpochMilli(), exercises = emptyList())
        store.change { Book(sessions = listOf(late)) }
        ui.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                TrainingTheme { TrainingApp(store, readNow) }
            }
        }
        ui.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        ui.onNodeWithText("History").performClick()
        ui.onNodeWithContentDescription("Week of 23 Nov: 1 session start").performClick()
        ui.onNodeWithText("30 Nov").assertDoesNotExist()
        ui.runOnIdle {
            now = now.plusMinutes(30)
            ui.activity.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
        }
        ui.onNodeWithContentDescription("Week of 30 Nov: 0 session starts").assertIsDisplayed()
        ui.onNodeWithContentDescription("Week of 23 Nov: 1 session start").assertIsSelected()
        ui.onNodeWithText("Late workout").assertIsDisplayed()
        ui.runOnIdle {
            owner.lifecycle.currentState = Lifecycle.State.CREATED
            now = now.plusWeeks(1).withZoneSameInstant(ZoneId.of("Europe/Budapest"))
            owner.lifecycle.currentState = Lifecycle.State.STARTED
        }
        ui.onNodeWithContentDescription("Week of 7 Dec: 0 session starts").assertIsDisplayed()
        ui.onNodeWithContentDescription("Week of 23 Nov: 0 session starts").assertIsSelected()
        ui.onNodeWithText("No sessions started this week.").assertIsDisplayed()
        ui.onNodeWithContentDescription("Week of 30 Nov: 1 session start").performClick()
        ui.onNodeWithText("Late workout").assertIsDisplayed()
        ui.onNodeWithText("Mon 30 Nov 2026, 00:30").assertIsDisplayed()
        ui.runOnIdle {
            val view = ui.activity.window.decorView
            val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(bitmap))
            val dir = File("build/verification").apply { mkdirs() }
            File(dir, "history-week.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
        ui.runOnIdle {
            now = now.withZoneSameInstant(ZoneId.of("UTC"))
            ui.activity.sendBroadcast(Intent(Intent.ACTION_TIMEZONE_CHANGED))
        }
        ui.onNodeWithContentDescription("Week of 30 Nov: 0 session starts").assertIsSelected()
        ui.onNodeWithText("No sessions started this week.").assertIsDisplayed()
    }

    @Test fun clockSleepsWhenStoppedAndRealignsOnStartAndNewSet() {
        val owner = object : LifecycleOwner {
            override val lifecycle = LifecycleRegistry.createUnsafe(this)
        }
        val since = mutableLongStateOf(0L)
        var wall = 10_750L
        var reads = 0
        val readTime = { reads++; wall }
        lateinit var now: LongState
        ui.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                now = rememberWorkoutTime(since.longValue, readTime)
            }
        }
        ui.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        ui.waitForIdle()
        val initialReads = reads
        wall = 11_000L
        ui.mainClock.advanceTimeBy(250, ignoreFrameDuration = true)
        assertEquals(11_000L, now.longValue)
        assertEquals(initialReads + 1, reads)
        repeat(60) {
            wall += 1_000L
            ui.mainClock.advanceTimeBy(1_000, ignoreFrameDuration = true)
        }
        assertEquals(initialReads + 61, reads)
        ui.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.CREATED }
        val beforeStop = reads
        wall = 191_500L
        ui.mainClock.advanceTimeBy(120_000)
        assertEquals(beforeStop, reads)
        ui.runOnIdle { owner.lifecycle.currentState = Lifecycle.State.STARTED }
        ui.waitForIdle()
        assertEquals(wall, now.longValue)
        ui.runOnIdle { since.longValue = 191_300L }
        ui.waitForIdle()
        val resetReads = reads
        wall = 192_300L
        ui.mainClock.advanceTimeBy(800)
        assertEquals(resetReads + 1, reads)
        assertEquals("0:01", clock(now.longValue - since.longValue))
    }

    @Test fun historyShowsMinutesAndContinueOpensTheRestTimer() {
        val store = Store(ui.activity)
        val now = System.currentTimeMillis()
        val lift = Occurrence(exerciseId = "bench", name = "Bench press", equipment = "Barbell",
            sets = listOf(SetRow(weight = "50", reps = "8", done = true)))
        val active = Session(name = "Upper body", exercises = listOf(lift), started = now - 3_925_000, lastCompleted = now - 25_000)
        val past = Session(name = "Previous", exercises = emptyList(), started = now - 5_000_000, ended = now - 4_500_000)
        store.change { Book(sessions = listOf(active, past), activeId = active.id) }
        ui.setContent { TrainingTheme { TrainingApp(store) } }
        ui.onNodeWithText("History").performClick()
        ui.onNodeWithText("1 h 05 min").assertIsDisplayed()
        ui.onNodeWithText("8 min").assertIsDisplayed()
        ui.onNodeWithContentDescription("Continue Upper body, 1:05:", substring = true).performClick()
        ui.onNodeWithContentDescription("Rest 0:", substring = true).assertIsDisplayed()
        ui.onNodeWithText("Finish workout").performClick()
        ui.onNodeWithText("Completed").assertIsDisplayed()
        ui.onNodeWithContentDescription("Continue Upper body", substring = true).assertDoesNotExist()
        ui.onNodeWithText("1 h 05 min").assertIsDisplayed()
    }
}
