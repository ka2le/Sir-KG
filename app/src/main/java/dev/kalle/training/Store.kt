package dev.kalle.training

import android.content.Context
import android.util.AtomicFile
import androidx.compose.runtime.*
import java.io.File

class Store(context: Context) {
    private val file = AtomicFile(File(context.filesDir,"training.json"))
    var error by mutableStateOf<String?>(null); private set
    private var unreadable = false
    var book by mutableStateOf(load()); private set
    private fun load(): Book = try { if(file.baseFile.exists() || File(file.baseFile.path+".bak").exists()) Codec.decode(file.openRead().bufferedReader().use { it.readText() }) else Book() } catch(e: Exception) { unreadable = true; error = "Training data could not be opened. The original is kept. ${e.message}"; Book() }
    fun retry() { if(unreadable) { unreadable = false; error = null; book = load() } else change { it } }
    fun change(f: (Book) -> Book) {
        if(unreadable) { error = "Training data is unreadable. Retry opening before making changes."; return }
        try { val next = f(book); book = next; val out = file.startWrite(); try { out.write(Codec.encode(next).toByteArray()); file.finishWrite(out) } catch(t: Throwable) { file.failWrite(out); throw t }; book = next; error = null } catch(e: Exception) { error = "Could not save training: ${e.message}" }
    }
}
