package dev.kalle.training

import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter
import java.time.LocalDate
import java.time.ZoneId

class ExportChecks {
    private val zone = ZoneId.systemDefault()
    private val monday = LocalDate.of(2026, 11, 30)
    private fun start(day: LocalDate) = day.atStartOfDay(zone).toInstant().toEpochMilli()
    private val done = SetRow(weight = "12,25", reps = "8", done = true)
    private val exercise = Occurrence(exerciseId = "curl", name = "Curl", equipment = "Dumbbell", sets = listOf(done, done.copy(id = id(), done = false)))

    @Test fun historyScopeMatchesVisibleWeekAndRetainsActivePartialAndEmptySessions() {
        val sessions = listOf(-1L, 0L, 6L, 7L).map { day -> Session(name = "Day $day", started = start(monday.plusDays(day)), exercises = listOf(exercise)) }
        val book = Book(sessions = sessions, activeId = sessions[1].id)
        val selected = historyExport(book, monday, ExportFormat.Csv)
        assertEquals(listOf(sessions[2], sessions[1]), selected.book.sessions)
        assertEquals("In progress", selected.book.exportStatus(sessions[1]))
        assertEquals("Partial", selected.book.exportStatus(sessions[2]))
        assertEquals(4, historyExport(book, null, ExportFormat.Pdf).book.sessions.size)
        assertTrue(selected.filename.endsWith("2026-11-30.csv"))
        // Producing content must never check sets or change the stored book.
        assertFalse(book.sessions.first().exercises.first().sets.last().done)
    }

    @Test fun csvRoundTripsQuotesNewlinesUnicodeDuplicatesAndIncompleteValues() {
        val o = exercise.copy(name = "Épaules, \"curl\"\nsecond line", group = "pair")
        val duplicate = o.copy(id = id(), sets = listOf(SetRow(weight = "", reps = "")))
        val emptyExercise = exercise.copy(id = id(), sets = emptyList())
        val session = Session(name = "=SUM(A1:A2)", started = start(monday), exercises = listOf(o, duplicate, emptyExercise))
        val empty = Session(name = "Empty", started = session.started - 1, exercises = emptyList())
        val request = historyExport(Book(sessions = listOf(empty, session)), null, ExportFormat.Csv)
        val text = StringWriter().also { request.writeCsv(it, ZoneId.of("Europe/Budapest")) }.toString()
        assertTrue(text.startsWith("\uFEFF"))
        val rows = parseCsv(text.removePrefix("\uFEFF"))
        assertEquals(6, rows.size) // header, 3 sets, exercise without sets, session without exercises
        assertTrue(rows.all { it.size == 14 })
        assertEquals("'=SUM(A1:A2)", rows[1][1])
        assertEquals(o.name, rows[1][7])
        assertEquals("A1", rows[1][9]); assertEquals("A2", rows[3][9])
        assertEquals("12.25", rows[1][11]); assertEquals("true", rows[1][13]); assertEquals("false", rows[2][13])
        assertEquals("2", rows[3][5]); assertEquals("", rows[3][11])
        assertTrue(rows[1][2].endsWith("+01:00"))
        assertEquals("Empty", rows.last()[1])
    }

    @Test fun printablePlansAndSessionsKeepOrderGroupsDraftsAndCompletionDistinct() {
        val rows = listOf(exercise.copy(group = "pair"), exercise.copy(id = id(), name = "Press", group = "pair"))
        val plan = workoutExport(Workout(name = "Upper:/body", exercises = rows))
        assertFalse(plan.filename.contains(':')); assertFalse(plan.filename.contains('/'))
        assertEquals(listOf("A1  Curl", "A2  Press"), plan.printWorkouts().single().exercises.map { it.title })
        assertTrue(plan.printWorkouts().single().exercises.all { it.sets.all { row -> row.last().isEmpty() } })
        val session = Session(name = "Upper", exercises = rows)
        val report = sessionExport(Book(sessions = listOf(session), activeId = session.id), session).printWorkouts().single()
        assertTrue(report.detail.endsWith("In progress"))
        assertEquals(listOf("Done", "-"), report.exercises.first().sets.map { it.last() })
        assertEquals(listOf("12.25", "12.25"), report.exercises.first().sets.map { it[1] })
    }

    private fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>(); var row = mutableListOf<String>(); val cell = StringBuilder()
        var quoted = false; var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == '"' && quoted && text.getOrNull(i + 1) == '"' -> { cell.append('"'); i++ }
                c == '"' -> quoted = !quoted
                c == ',' && !quoted -> { row.add(cell.toString()); cell.clear() }
                c == '\r' && !quoted -> { row.add(cell.toString()); rows.add(row); row = mutableListOf(); cell.clear(); i++ }
                else -> cell.append(c)
            }
            i++
        }
        return rows
    }
}
