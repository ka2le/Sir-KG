package dev.kalle.training

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.*
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING

// Calendar can read the last committed version without starting a writer or recovering files.
internal fun readTraining(context: Context, recover: (File) -> Unit = {}): Book {
    val file = File(context.filesDir, "training.json")
    val backup = File(file.path + ".bak")
    return when {
        !Files.notExists(backup.toPath()) -> Codec.decode(backup.readText()).also { recover(backup) }
        Files.notExists(file.toPath()) -> Book()
        else -> Codec.decode(file.readText())
    }
}

class Store(context: Context) {
    private val app = context.applicationContext
    private val file = File(app.filesDir, "training.json")
    private val pending = File(file.path + ".new")
    private val handler = Handler(Looper.getMainLooper())
    private val writeLater = Runnable { flush() }
    private var dirty = false
    private var failure by mutableStateOf<Pair<String, String>?>(null)
    val error: String? get() = failure?.let { uiText(it.first, it.second) }
    private var unreadable = false
    private var failedWrite by mutableStateOf(false)
    val recoveryLabel: String? get() = when { unreadable -> uiText("Retry opening training", "Försök öppna träningsdata igen"); failedWrite -> uiText("Retry saving", "Försök spara igen"); else -> null }
    var book by mutableStateOf(load()); private set
    private var published = book.calendarItems()

    // AtomicFile.finishWrite can log a failed rename and still return success. Require a checked
    // atomic replacement in the same private directory, including recovery of legacy .bak files.
    private fun replaceWith(source: File) {
        Files.move(source.toPath(), file.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
    }

    private fun load(): Book = try {
        readTraining(app, ::replaceWith)
    } catch (e: Exception) { unreadable = true; failure = "Training data could not be opened. The original is kept. ${e.message}" to "Det gick inte att öppna träningsdata. Originalet finns kvar. ${e.message}"; Book() }

    fun retry() {
        if (unreadable) {
            unreadable = false; failure = null; book = load()
            if (!unreadable) notifyCalendarChanges()
        } else if (failedWrite) flush()
    }

    private fun notifyCalendarChanges() {
        val current = book.calendarItems()
        if (current != published) {
            published = current
            if (WorkoutCalendar.enabled(app)) WorkoutCalendar.notifyChange(app)
        }
    }

    /** Applies a change and saves it at once. */
    fun change(f: (Book) -> Book) { if (apply(f)) { handler.removeCallbacks(writeLater); flush() } }

    /** Applies a change at once and saves shortly after it settles: for sliding a value through many steps. */
    fun adjust(f: (Book) -> Book) { if (apply(f)) { handler.removeCallbacks(writeLater); handler.postDelayed(writeLater, 400) } }

    private fun apply(f: (Book) -> Book): Boolean {
        if (unreadable) { failure = "Training data is unreadable. Retry opening before making changes." to "Träningsdata går inte att läsa. Försök öppna igen innan du gör ändringar."; return false }
        return try { book = f(book); dirty = true; true } catch (e: Exception) { failedWrite = false; failure = "Could not change training: ${e.message}" to "Det gick inte att ändra träningsdata. ${e.message}"; false }
    }

    /** Writes any pending change; also called when the app goes to the background. */
    fun flush() {
        handler.removeCallbacks(writeLater)
        if (!dirty || unreadable) return
        try {
            val data = Codec.encode(book).toByteArray()
            pending.outputStream().use { out ->
                out.write(data)
                out.fd.sync()
            }
            replaceWith(pending)
            dirty = false; failedWrite = false; failure = null
        } catch (e: Exception) {
            failedWrite = true; failure = "Could not save training: ${e.message}" to "Det gick inte att spara träningsdata. ${e.message}"
            return
        }
        notifyCalendarChanges()
    }
}
