package dev.kalle.training

import android.content.ContentValues
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.Signature
import android.content.pm.SigningInfo
import android.net.Uri
import android.os.Bundle
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowBinder
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class WorkoutCalendarChecks {
    private val app = RuntimeEnvironment.getApplication()
    private val base = Uri.parse("content://dev.kalle.training.calendar/v1/items")
    private val window = Uri.parse("$base?from=100&to=200")
    private val exercise = Occurrence(exerciseId = "curl", name = "Curl", equipment = "Barbell",
        sets = listOf(SetRow(done = true)), comment = "Private")
    private val workout = Session(id = "stable", name = "Upper", started = 80, ended = 210, exercises = listOf(exercise))
    private fun query(uri: Uri = window, columns: Array<String>? = null) = WorkoutCalendar.query(app, uri, columns)
    private fun notifications() = shadowOf(app.contentResolver).notifiedUris.count { it.uri == base }

    @Test fun halfOpenWindowIncludesSpanningAndLegacyWorkoutsButNoPartialOrActiveOnes() {
        Store(app).change { Book(activeId = "active", sessions = listOf(
            workout, workout.copy(id = "early", ended = 100), workout.copy(id = "late", started = 200),
            workout.copy(id = "partial", exercises = listOf(exercise.copy(sets = listOf(SetRow())))),
            workout.copy(id = "active", ended = null, lastCompleted = 110),
            workout.copy(id = "zero", started = 150, ended = 150),
            workout.copy(id = "old", started = 100, ended = null, lastCompleted = 200)
        )) }
        query().use {
            assertArrayEquals(arrayOf("id", "title", "startMs", "endMs"), it.columnNames)
            assertTrue(it.extras.getBoolean("enabled"))
            assertEquals(base, it.notificationUri)
            assertEquals(2, it.count)
            assertTrue(it.moveToFirst())
            assertEquals("stable", it.getString(0))
            assertEquals("Upper", it.getString(1))
            assertEquals(80L, it.getLong(2))
            assertEquals(210L, it.getLong(3))
            assertTrue(it.moveToNext())
            assertEquals("old", it.getString(0))
            assertEquals(200L, it.getLong(3))
        }
        query(Uri.parse("$base?from=110&to=110")).use { assertEquals(0, it.count) }
        assertThrows(IllegalArgumentException::class.java) { query(columns = arrayOf("comment")) }
        assertThrows(IllegalArgumentException::class.java) { query(Uri.parse("$base/other?from=1&to=2")) }
        assertThrows(IllegalArgumentException::class.java) { query(Uri.parse("$base?from=x&to=2")) }
    }

    @Test fun failedWritesKeepOldSnapshotAndRetryEditsDeletionAndOptOutNotify() {
        val store = Store(app)
        store.change { Book(sessions = listOf(workout)) }
        val count = notifications()
        val pending = File(app.filesDir, "training.json.new")
        check(pending.mkdir())
        store.change { it.copy(sessions = listOf(workout.copy(name = "Renamed"))) }
        assertEquals(count, notifications())
        query().use { assertTrue(it.moveToFirst()); assertEquals("Upper", it.getString(1)) }
        check(pending.delete())
        store.retry()
        assertEquals(count + 1, notifications())
        query(columns = arrayOf("title", "id")).use {
            assertTrue(it.moveToFirst())
            assertEquals("Renamed", it.getString(0))
            assertEquals("stable", it.getString(1))
        }
        WorkoutCalendar.setEnabled(app, false)
        assertEquals(count + 2, notifications())
        query().use {
            assertEquals(0, it.count)
            assertFalse(it.extras.getBoolean("enabled", true))
        }
        WorkoutCalendar.setEnabled(app, true)
        query().use { assertEquals(1, it.count) }
        store.change { Book() }
        assertEquals(count + 4, notifications())
        query().use { assertEquals(0, it.count) }
    }

    @Test fun untrustedCallersIncludingImpersonatorCannotReadOrMutate() {
        val provider = Robolectric.setupContentProvider(WorkoutCalendarProvider::class.java)
        fun denied(block: () -> Unit) { assertThrows(SecurityException::class.java) { block() } }
        denied { provider.query(window, null, null, null, null) }
        denied { provider.query(window, null, Bundle.EMPTY, null) }
        denied { provider.getType(window) }
        denied { provider.call("read", null, null) }
        denied { provider.openFile(window, "r") }
        denied { provider.insert(window, ContentValues()) }
        denied { provider.update(window, ContentValues(), null, null) }
        denied { provider.delete(window, null, null) }

        val fake = PackageInfo().apply {
            packageName = "dev.kalle.calendars"
            applicationInfo = ApplicationInfo().apply { uid = 15678 }
            signingInfo = SigningInfo().also { shadowOf(it).setSignatures(arrayOf(Signature("1234"))) }
        }
        shadowOf(app.packageManager).installPackage(fake)
        shadowOf(provider).setCallingPackage(fake.packageName)
        denied { provider.query(window, null, null, null, null) }
        ShadowBinder.setCallingUid(15678)
        assertArrayEquals(arrayOf(fake.packageName), app.packageManager.getPackagesForUid(15678))
        denied { provider.query(window, null, null, null, null) }
    }
}
