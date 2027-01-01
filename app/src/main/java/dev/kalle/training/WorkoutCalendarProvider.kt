package dev.kalle.training

import android.content.ContentProvider
import android.content.ContentProviderOperation
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Binder
import android.os.Bundle
import android.util.Log
import java.security.MessageDigest

internal data class CalendarWorkout(val id: String, val title: String, val startMs: Long, val endMs: Long)

internal fun Book.calendarItems() = sessions.mapNotNull { session ->
    // Older history can have a final set timestamp but no explicit finish time.
    val end = session.ended ?: session.lastCompleted ?: return@mapNotNull null
    if (session.id == activeId || end <= session.started || !session.complete) return@mapNotNull null
    CalendarWorkout(session.id, session.name.ifBlank { "Workout" }, session.started, end)
}

internal object WorkoutCalendar {
    private const val KEY = "calendarWorkoutHistory"
    private val columns = arrayOf("id", "title", "startMs", "endMs")
    fun uri(context: Context): Uri = Uri.parse("content://${context.packageName}.calendar/v1/items")
    private fun prefs(context: Context) = context.getSharedPreferences("interface", Context.MODE_PRIVATE)

    // Store the choice independently of installation order. Only the pinned app can read.
    fun enabled(context: Context) = prefs(context).getBoolean(KEY, true)
    fun setEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY, enabled).apply()
        notifyChange(context)
    }

    fun notifyChange(context: Context) {
        try {
            context.contentResolver.notifyChange(uri(context), null, 0)
        } catch (e: RuntimeException) {
            Log.w("WorkoutCalendar", "Could not notify Calendar", e)
        }
    }

    fun query(context: Context, uri: Uri, projection: Array<out String>?): Cursor {
        val items = uri(context)
        require(uri.buildUpon().clearQuery().build() == items) { "Unknown URI" }
        fun bound(key: String): Long = requireNotNull(uri.getQueryParameters(key).singleOrNull()?.toLongOrNull()) {
            "Expected one epoch millisecond value for $key"
        }
        val from = bound("from")
        val to = bound("to")
        val requested = projection ?: columns
        require(requested.isNotEmpty() && requested.all { it in columns }) { "Invalid projection" }
        val enabled = enabled(context)
        val result = MatrixCursor(requested)
        if (enabled && from < to) {
            for (row in readTraining(context).calendarItems()) {
                if (row.startMs >= to || row.endMs <= from) continue
                result.addRow(requested.map {
                    when (it) {
                        "id" -> row.id
                        "title" -> row.title
                        "startMs" -> row.startMs
                        "endMs" -> row.endMs
                        else -> error("Invalid column")
                    }
                })
            }
        }
        result.extras = Bundle().apply { putBoolean("enabled", enabled) }
        result.setNotificationUri(context.contentResolver, items)
        return result
    }
}

class WorkoutCalendarProvider : ContentProvider() {
    private companion object {
        const val CALENDAR = "dev.kalle.calendars"
        const val SHA256 = "307EBD0409641E56B13FAF114B47CD14B446071A0460FD54CA9E97B3BCBA7BEA"
    }

    override fun onCreate() = true

    @Suppress("DEPRECATION")
    private fun verifyCaller(pm: PackageManager) {
        val uid = Binder.getCallingUid()
        if (callingPackage != CALENDAR || pm.getPackagesForUid(uid)?.singleOrNull() != CALENDAR) denied()
        val info = try {
            pm.getPackageInfo(CALENDAR, PackageManager.GET_SIGNING_CERTIFICATES)
        } catch (_: PackageManager.NameNotFoundException) {
            denied()
        }
        if (info.applicationInfo?.uid != uid) denied()
        val signer = info.signingInfo?.apkContentsSigners?.singleOrNull() ?: denied()
        val digest = MessageDigest.getInstance("SHA-256").digest(signer.toByteArray())
        if (!digest.contentEquals(SHA256.hexToByteArray())) denied()
    }

    // Both the Bundle and cancellation-aware framework query overloads delegate here.
    override fun query(uri: Uri, projection: Array<out String>?, selection: String?,
                       selectionArgs: Array<out String>?, sortOrder: String?): Cursor {
        val app = requireNotNull(context)
        verifyCaller(app.packageManager)
        require(selection == null && selectionArgs == null && sortOrder == null)
        val token = Binder.clearCallingIdentity()
        return try {
            WorkoutCalendar.query(app, uri, projection)
        } finally {
            Binder.restoreCallingIdentity(token)
        }
    }

    private fun denied(): Nothing = throw SecurityException("Calendar access denied")
    override fun getType(uri: Uri) = denied()
    override fun insert(uri: Uri, values: ContentValues?) = denied()
    override fun bulkInsert(uri: Uri, values: Array<out ContentValues>) = denied()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?) = denied()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?) = denied()
    override fun applyBatch(operations: ArrayList<ContentProviderOperation>) = denied()
    override fun call(method: String, arg: String?, extras: Bundle?) = denied()
    override fun openFile(uri: Uri, mode: String) = denied()
}
