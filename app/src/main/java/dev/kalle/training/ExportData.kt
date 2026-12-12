package dev.kalle.training

import java.io.Writer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

enum class ExportFormat(val extension: String, val mime: String) {
    Pdf("pdf", "application/pdf"), Csv("csv", "text/csv")
}

/** An immutable snapshot: edits made while choosing a destination cannot change this export. */
data class TrainingExport(
    val title: String,
    val filename: String,
    val book: Book,
    val format: ExportFormat,
    val captured: Long = System.currentTimeMillis()
)

fun historyExport(book: Book, monday: LocalDate?, format: ExportFormat): TrainingExport {
    val period = monday?.let { (if (AppLanguage.swedish) "$it till ${it.plusDays(6)}" else "$it to ${it.plusDays(6)}") }
    return TrainingExport(
        uiText("Training history", "Träningshistorik") + (period?.let { " - $it" } ?: uiText(" - All sessions", " – Alla pass")),
        "training-history-${monday ?: "all"}.${format.extension}",
        book.copy(exercises = emptyList(), workouts = emptyList(), sessions = book.sessionsInWeek(monday)), format
    )
}

fun workoutExport(workout: Workout): TrainingExport = TrainingExport(
    workout.name.ifBlank { uiText("Workout", "Träningspass") }, "${exportFilename(workout.name)}.pdf",
    Book(exercises = emptyList(), workouts = listOf(workout)), ExportFormat.Pdf
)

fun sessionExport(book: Book, session: Session): TrainingExport = TrainingExport(
    session.name.ifBlank { uiText("Workout", "Träningspass") }, "${exportFilename(session.name)}-${Instant.ofEpochMilli(session.started).atZone(ZoneId.systemDefault()).toLocalDate()}.pdf",
    book.copy(exercises = emptyList(), workouts = emptyList(), sessions = listOf(session)), ExportFormat.Pdf
)

private fun exportFilename(name: String) = name.replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|]"), "-").trim().trim('.').take(80).ifBlank { "workout" }

internal fun exportTimestamp(time: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    Instant.ofEpochMilli(time).atZone(zone).format(DateTimeFormatter.ISO_OFFSET_DATE_TIME)

internal fun Book.exportStatus(s: Session) = when {
    s.id == activeId -> "In progress"
    s.complete -> "Completed"
    else -> "Partial"
}

private fun SetRow.exportWeight(): String = load()?.let { java.math.BigDecimal.valueOf(it).stripTrailingZeros().toPlainString() } ?: weight

/** RFC 4180 rows, UTF-8 BOM for spreadsheet apps, and literal cells for user-authored text. */
fun TrainingExport.writeCsv(out: Writer, zone: ZoneId = ZoneId.systemDefault()) {
    fun cell(value: String): String {
        val literal = if (value.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || value.firstOrNull() in listOf('\t', '\r')) "'$value" else value
        return "\"${literal.replace("\"", "\"\"")}\""
    }
    fun row(values: List<String>) { out.write(values.joinToString(",", transform = ::cell)); out.write("\r\n") }
    out.write("\uFEFF")
    row(listOf("Session ID", "Workout", "Started", "Ended", "Status", "Exercise order", "Exercise ID", "Exercise", "Equipment", "Superset", "Set", "Weight (kg)", "Reps", "Completed"))
    book.sessions.forEach { s ->
        val session = listOf(s.id, s.name, exportTimestamp(s.started, zone), s.ended?.let { exportTimestamp(it, zone) }.orEmpty(), book.exportStatus(s))
        val groups = Supersets(s.exercises)
        if (s.exercises.isEmpty()) row(session + List(9) { "" })
        s.exercises.forEachIndexed { index, o ->
            val exercise = session + listOf((index + 1).toString(), o.exerciseId, o.name, o.equipment, groups.tag(o).orEmpty())
            if (o.sets.isEmpty()) row(exercise + List(4) { "" })
            o.sets.forEachIndexed { set, r ->
                row(exercise + listOf((set + 1).toString(), r.exportWeight(), r.count()?.toString() ?: r.reps, r.done.toString()))
            }
        }
    }
}

/** Semantic print content shared by pagination and focused data checks. */
internal data class PrintExercise(val title: String, val equipment: String, val sets: List<List<String>>)
internal data class PrintWorkout(val title: String, val detail: String, val summary: String, val exercises: List<PrintExercise>)

internal fun TrainingExport.printWorkouts(zone: ZoneId = ZoneId.systemDefault()): List<PrintWorkout> {
    fun exercises(rows: List<Occurrence>, plan: Boolean): List<PrintExercise> {
        val groups = Supersets(rows)
        return rows.map { o -> PrintExercise(
            listOfNotNull(groups.tag(o), o.displayName.ifBlank { uiText("Unnamed exercise", "Namnlös övning") }).joinToString("  "), categoryLabel(o.equipment),
            o.sets.mapIndexed { i, r -> listOf(
                (i + 1).toString(), r.exportWeight().decimalLabel().ifBlank { "-" }, r.count()?.toString() ?: r.reps.ifBlank { "-" },
                if (plan) "" else if (r.done && r.valid()) uiText("Done", "Klar") else if (r.done) uiText("Invalid", "Ogiltigt") else "-"
            ) }
        ) }
    }
    return book.workouts.map { PrintWorkout(it.name.ifBlank { uiText("Workout", "Träningspass") }, uiText("Workout plan", "Träningsprogram"), "", exercises(it.exercises, true)) } +
        book.sessions.map { s ->
            val started = Instant.ofEpochMilli(s.started).atZone(zone).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm XXX", AppLanguage.locale))
            val duration = book.duration(s, captured)?.let { "${it / 60_000} min" }
            val volume = (if (AppLanguage.swedish) "${number(s.lifted()).decimalLabel()} kg lyft" else "${number(s.lifted())} kg lifted")
            PrintWorkout(s.name.ifBlank { uiText("Workout", "Träningspass") }, "$started  |  ${categoryLabel(book.exportStatus(s))}",
                listOfNotNull(duration, volume).joinToString("  |  "), exercises(s.exercises, false))
        }
}
