package dev.kalle.training

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

data class ExportActions(val busy: Boolean, val save: (TrainingExport) -> Unit)

/** Prepare privately, then copy to the user's chosen document; cancellation never changes training. */
@Composable
fun rememberExportActions(snack: SnackbarHostState): ExportActions {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Only the small cache-file reference enters saved state, never an entire training history.
    var pendingPath by rememberSaveable { mutableStateOf<String?>(null) }
    var filename by rememberSaveable { mutableStateOf("") }
    var mime by rememberSaveable { mutableStateOf("") }
    var awaitingDestination by rememberSaveable { mutableStateOf(false) }
    var failure by rememberSaveable { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    fun clear() { pendingPath?.let { File(it).delete() }; pendingPath = null; failure = null; awaitingDestination = false }
    LaunchedEffect(Unit) {
        if (pendingPath != null && !awaitingDestination && failure == null) {
            failure = "Saving $filename was interrupted. Choose a location to try again."
        }
    }
    val destination = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        awaitingDestination = false
        if (result.resultCode != Activity.RESULT_OK) clear()
        else {
            val uri = result.data?.data
            val source = pendingPath?.let(::File)
            if (source == null || !source.isFile) {
                failure = "The prepared file is no longer available. Close this message and export again from the menu."
            } else if (uri == null) {
                failure = "The save dialog did not return a destination. Choose a location to try again."
            } else scope.launch {
                busy = true
                try {
                    withContext(Dispatchers.IO) {
                        val output = context.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("The destination could not be opened.")
                        output.use { out -> source.inputStream().use { it.copyTo(out) } }
                    }
                    clear()
                    busy = false
                    scope.launch { snack.showSnackbar("Saved $filename") }
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { failure = "Could not save $filename. Choose a location to try again.\n\n${e.message ?: e.javaClass.simpleName}" }
                finally { busy = false }
            }
        }
    }
    fun chooseDestination() {
        try {
            awaitingDestination = true
            destination.launch(Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = mime
                putExtra(Intent.EXTRA_TITLE, filename)
            })
        } catch (e: Exception) { awaitingDestination = false; failure = "Could not open the save dialog.\n\n${e.message ?: e.javaClass.simpleName}" }
    }
    failure?.let { message ->
        AlertDialog(onDismissRequest = ::clear, containerColor = Panel, titleContentColor = Ink, textContentColor = Quiet, shape = CardShape,
            title = { androidx.compose.material3.Text("Export unsuccessful") },
            text = { androidx.compose.material3.Text(message) },
            confirmButton = {
                if (pendingPath?.let { File(it).isFile } == true) QuietAction("Choose location") { failure = null; chooseDestination() }
                else QuietAction("Close", action = ::clear)
            },
            dismissButton = { if (pendingPath?.let { File(it).isFile } == true) QuietAction("Close", color = Ink, action = ::clear) })
    }
    return ExportActions(busy) { request ->
        if (!busy && pendingPath == null) scope.launch {
            busy = true
            var prepared: File? = null
            try {
                filename = request.filename; mime = request.format.mime
                withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "exports").apply { mkdirs() }
                    // Retain recent interrupted exports for recreation/recovery; prune old private cache files.
                    directory.listFiles()?.filter { it.lastModified() < System.currentTimeMillis() - 7 * 86_400_000L }?.forEach { it.delete() }
                    prepared = File.createTempFile("training-", ".${request.format.extension}", directory)
                    prepared!!.outputStream().use { out ->
                        when (request.format) {
                            ExportFormat.Pdf -> request.writePdf(context, out)
                            ExportFormat.Csv -> out.writer(Charsets.UTF_8).use { request.writeCsv(it) }
                        }
                    }
                }
                pendingPath = prepared!!.absolutePath
                chooseDestination()
            } catch (e: CancellationException) { prepared?.delete(); throw e }
            catch (e: Exception) {
                prepared?.delete()
                failure = "Could not prepare $filename. Close this message and try exporting again.\n\n${e.message ?: e.javaClass.simpleName}"
            } finally { busy = false }
        }
    }
}
