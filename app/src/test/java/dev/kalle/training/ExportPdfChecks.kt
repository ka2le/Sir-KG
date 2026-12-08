package dev.kalle.training

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ExportPdfChecks {
    @Test fun printLayoutPaginatesLargeWorkoutsAndRendersEveryPage() {
        val context: Context = RuntimeEnvironment.getApplication()
        val normal = Occurrence(exerciseId = "bench", name = "Bench press", equipment = "Barbell", group = "pair", sets = listOf(
            SetRow(weight = "60", reps = "8", done = true), SetRow(weight = "62.5", reps = "6"), SetRow(weight = "", reps = "")
        ))
        val partner = normal.copy(id = id(), name = "Élévation latérale", equipment = "Dumbbell", sets = normal.sets.take(2))
        val large = normal.copy(id = id(), name = "Cable row - " + "a long exercise name ".repeat(6), group = null,
            sets = List(85) { SetRow(weight = (it + 1).toString(), reps = "10", done = it % 2 == 0) })
        val s = Session(name = "Upper body", started = 1796371200000, ended = 1796374800000, exercises = listOf(normal, partner, large))
        val directory = File("build/verification/exports").apply { mkdirs() }
        val requests = listOf(
            "history" to historyExport(Book(sessions = listOf(s, s.copy(id = id(), name = "Empty partial", exercises = emptyList()))), null, ExportFormat.Pdf),
            "workout" to workoutExport(Workout(name = "Upper body", exercises = listOf(normal, partner))),
            "session" to sessionExport(Book(), s),
            "empty" to historyExport(Book(), null, ExportFormat.Pdf)
        )
        requests.forEach { (name, request) ->
            var count = 0
            var bitmap: Bitmap? = null
            request.drawPrintPages(context, object : PrintPages {
                override fun start(number: Int): Canvas {
                    count++
                    bitmap = Bitmap.createBitmap(595, 842, Bitmap.Config.ARGB_8888)
                    return Canvas(bitmap!!)
                }
                override fun finish() {
                    val b = bitmap!!
                    assertEquals(595, b.width); assertEquals(842, b.height)
                    assertEquals(android.graphics.Color.WHITE, b.getPixel(0, 0))
                    File(directory, "$name-$count.png").outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) }
                    b.recycle()
                }
            })
            assertTrue(count >= if (name == "history" || name == "session") 3 else 1)
        }
    }
}
