package dev.kalle.training

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream

/** A4, black text on white, with repeated exercise/table headers when a set list crosses a page. */
fun TrainingExport.writePdf(context: Context, output: OutputStream) {
    val document = PdfDocument()
    try {
        drawPrintPages(context, object : PrintPages {
            private var page: PdfDocument.Page? = null
            override fun start(number: Int): Canvas {
                page = document.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
                return page!!.canvas
            }
            override fun finish() { page?.let { document.finishPage(it) }; page = null }
        })
        document.writeTo(output)
    } finally { document.close() }
}

/** The same print layout can be rendered locally to bitmaps without a device's PDF native service. */
internal interface PrintPages {
    fun start(number: Int): Canvas
    fun finish()
}

internal fun TrainingExport.drawPrintPages(context: Context, pages: PrintPages) {
    val printer = WorkoutPrinter(pages, context.resources.getFont(R.font.instrument_sans_regular),
        context.resources.getFont(R.font.instrument_sans_semibold), context.resources.getFont(R.font.plex_mono_regular))
    try {
        printer.start(title)
        val workouts = printWorkouts()
        if (workouts.isEmpty()) printer.paragraph(uiText("No sessions in this period.", "Inga pass under perioden."))
        workouts.forEachIndexed { i, workout ->
            if (i > 0) printer.newPage()
            printer.workout(workout)
        }
    } finally { printer.finish() }
}

private class WorkoutPrinter(
    val pages: PrintPages, val regular: Typeface, val bold: Typeface, val mono: Typeface
) {
    private val width = 595
    private val height = 842
    private val margin = 40f
    private val bottom = 792f
    private val contentWidth = width - 2 * margin
    private var pageNumber = 0
    private var pageOpen = false
    private lateinit var canvas: Canvas
    private var y = 0f
    private var title = ""
    private val ink = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }

    fun start(title: String) { this.title = title; newPage() }

    fun newPage() {
        finish()
        canvas = pages.start(++pageNumber)
        pageOpen = true
        canvas.drawColor(Color.WHITE)
        y = margin
        // The small running title is bounded so even an extremely long name leaves room for content.
        ink.typeface = regular; ink.textSize = 9f
        val header = title.replace('\n', ' ').replace('\r', ' ')
        val count = ink.breakText(header, true, contentWidth - 35, null)
        canvas.drawText(header.take(count) + if (count < header.length) "…" else "", margin, y, ink)
        y += 14
        rule()
        y += 16
    }

    fun finish() {
        if (pageOpen) {
            ink.typeface = regular; ink.textSize = 9f
            canvas.drawText("$pageNumber", width / 2f, height - 24f, ink)
            pages.finish()
            pageOpen = false
        }
    }

    private fun rule() {
        ink.color = Color.LTGRAY; ink.strokeWidth = .5f
        canvas.drawLine(margin, y, width - margin, y, ink)
        ink.color = Color.BLACK
    }

    private fun layout(text: String, size: Float, face: Typeface, available: Float = contentWidth): StaticLayout {
        ink.typeface = face; ink.textSize = size
        return StaticLayout.Builder.obtain(text, 0, text.length, ink, available.toInt())
            .setAlignment(Layout.Alignment.ALIGN_NORMAL).setIncludePad(false).setLineSpacing(3f, 1f).build()
    }

    fun paragraph(text: String, size: Float = 11f, face: Typeface = regular) {
        val block = layout(text, size, face)
        // Draw line by line so arbitrary-length user names can span pages without being clipped.
        for (line in 0 until block.lineCount) {
            val lineHeight = (block.getLineBottom(line) - block.getLineTop(line)).toFloat()
            if (y + lineHeight > bottom) newPage()
            ink.typeface = face; ink.textSize = size
            val baseline = y + block.getLineBaseline(line) - block.getLineTop(line)
            canvas.drawText(text, block.getLineStart(line), block.getLineVisibleEnd(line), margin, baseline, ink)
            y += lineHeight
        }
        y += 6
    }

    fun workout(workout: PrintWorkout) {
        paragraph(workout.title, 22f, bold)
        paragraph(workout.detail)
        if (workout.summary.isNotEmpty()) paragraph(workout.summary)
        y += 8
        if (workout.exercises.isEmpty()) paragraph(uiText("No exercises.", "Inga övningar."))
        workout.exercises.forEach { exercise ->
            // Keep normal exercise headings with the table header and at least one set.
            val headingHeight = layout(exercise.title, 14f, bold).height + layout(exercise.equipment, 10f, regular).height + 58
            if (headingHeight < bottom - 72 && y + headingHeight > bottom) newPage()
            fun heading(continued: Boolean) {
                paragraph(exercise.title + if (continued) uiText(" (continued)", " (forts.)") else "", 14f, bold)
                paragraph(exercise.equipment, 10f)
                tableRow(listOf("Set", "kg", uiText("Reps", "Repetitioner"), uiText("Done / notes", "Klart / anteckningar")), header = true)
            }
            heading(false)
            if (exercise.sets.isEmpty()) paragraph(uiText("No sets.", "Inga set."))
            exercise.sets.forEach { values ->
                if (y + 24 > bottom) { newPage(); heading(true) }
                tableRow(values)
            }
            y += 18
        }
    }

    private fun tableRow(values: List<String>, header: Boolean = false) {
        val positions = listOf(margin, margin + 62, margin + 166, margin + 268)
        val widths = listOf(54f, 96f, 94f, contentWidth - 268)
        val blocks = values.mapIndexed { i, text -> layout(text, if (header) 10f else 11f, if (header) bold else mono, widths[i]) }
        val rowHeight = maxOf(24f, blocks.maxOf { it.height }.toFloat() + 8)
        // Numeric cells are short for valid sets; preserve long, incomplete drafts as wrapped text too.
        val lines = blocks.maxOf { it.lineCount }
        if (rowHeight > bottom - y && rowHeight < bottom - 72) newPage()
        for (line in 0 until lines) {
            val lineHeight = blocks.filter { line < it.lineCount }.maxOf { it.getLineBottom(line) - it.getLineTop(line) }.toFloat()
            if (y + lineHeight + 8 > bottom) newPage()
            blocks.forEachIndexed { i, block ->
                if (line < block.lineCount) {
                    ink.typeface = if (header) bold else mono; ink.textSize = if (header) 10f else 11f
                    canvas.drawText(values[i], block.getLineStart(line), block.getLineVisibleEnd(line), positions[i],
                        y + block.getLineBaseline(line) - block.getLineTop(line), ink)
                }
            }
            y += lineHeight
        }
        y += 8
        rule()
    }
}
