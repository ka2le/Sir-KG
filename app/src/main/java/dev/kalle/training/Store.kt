package dev.kalle.training

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.AtomicFile
import androidx.compose.runtime.*
import java.io.File

class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "training.json"))
    private val handler = Handler(Looper.getMainLooper())
    private val writeLater = Runnable { flush() }
    private var dirty = false
    private var failure by mutableStateOf<Pair<String, String>?>(null)
    val error: String? get() = failure?.let { uiText(it.first, it.second) }
    private var unreadable = false
    private var failedWrite by mutableStateOf(false)
    val recoveryLabel: String? get() = when { unreadable -> uiText("Retry opening training", "Försök öppna träningsdata igen"); failedWrite -> uiText("Retry saving", "Försök spara igen"); else -> null }
    var book by mutableStateOf(load()); private set

    private fun load(): Book = try {
        if (file.baseFile.exists() || File(file.baseFile.path + ".bak").exists()) Codec.decode(file.openRead().bufferedReader().use { it.readText() }) else Book()
    } catch (e: Exception) { unreadable = true; failure = "Training data could not be opened. The original is kept. ${e.message}" to "Det gick inte att öppna träningsdata. Originalet finns kvar. ${e.message}"; Book() }

    fun retry() { if (unreadable) { unreadable = false; failure = null; book = load() } else if (failedWrite) flush() }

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
            val out = file.startWrite()
            try { out.write(Codec.encode(book).toByteArray()); file.finishWrite(out) } catch (t: Throwable) { file.failWrite(out); throw t }
            dirty = false; failedWrite = false; failure = null
        } catch (e: Exception) { failedWrite = true; failure = "Could not save training: ${e.message}" to "Det gick inte att spara träningsdata. ${e.message}" }
    }
}
