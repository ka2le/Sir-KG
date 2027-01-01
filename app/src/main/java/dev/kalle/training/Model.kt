package dev.kalle.training

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

fun id(): String = UUID.randomUUID().toString()
/** 12.5 → "12.5", 12.0 → "12". */
fun number(d: Double): String = String.format(Locale.UK, "%.1f", d).removeSuffix(".0")
fun parseKg(text: String): Double? = text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it <= 10000 }
fun parseReps(text: String): Int? = text.toIntOrNull()?.takeIf { it in 1..10000 }

data class Exercise(val id: String = id(), val name: String = "", val equipment: String = "Dumbbell", val part: String = "Other")
val equipment = listOf("Body weight", "Dumbbell", "Barbell", "Other")
/** Body parts in the order the Exercises list groups them. */
val parts = listOf("Chest", "Back", "Shoulders", "Arms", "Legs", "Core", "Other")

/** Prefilled values are real saved values, but an untouched row can still follow an edit above it. */
data class SetRow(val id: String = id(), val weight: String = "0", val reps: String = "8", val done: Boolean = false, val previous: String = "",
                  val manualWeight: Boolean = weight.isNotBlank(), val manualReps: Boolean = reps.isNotBlank()) {
    val touched get() = manualWeight || manualReps || done
    fun load(): Double? = parseKg(weight)
    fun count(): Int? = parseReps(reps)
    fun valid() = load() != null && count() != null
    val completed get() = done && valid()
    /** Every set is written the same way across the app: 18kg×4. */
    fun summary() = setLabel(load()?.let(::number) ?: weight.ifBlank { "–" }, count()?.toString() ?: reps.ifBlank { "–" })
    /** The same set for screen readers: "18 kg, 4 reps". */
    fun spoken() = (if (AppLanguage.swedish) "${weight.decimalLabel().ifBlank { "tomt" }} kg, ${reps.ifBlank { "tomt" }} repetitioner" else "${weight.ifBlank { "empty" }} kg, ${reps.ifBlank { "empty" }} reps")
    fun estimate() = load()!! * if (count() == 1) 1.0 else (1.0 + count()!! / 30.0)
}
fun setLabel(kg: String, reps: String) = "${kg}kg×$reps"

/** [group] links superset partners. A [comment] belongs only to this block in one session. */
data class Occurrence(val id: String = id(), val exerciseId: String, val name: String, val equipment: String,
                      val sets: List<SetRow> = listOf(SetRow(), SetRow(), SetRow()), val group: String? = null, val comment: String = "")
data class Workout(val id: String = id(), val name: String = "", val exercises: List<Occurrence> = emptyList())
data class Session(val id: String = id(), val templateId: String? = null, val name: String, val started: Long = System.currentTimeMillis(), val ended: Long? = null, val exercises: List<Occurrence>, val lastCompleted: Long? = null) {
    val complete get() = exercises.isNotEmpty() && exercises.all { it.sets.isNotEmpty() && it.sets.all { s -> s.done && s.valid() } }
}
data class Book(val exercises: List<Exercise> = classics(), val workouts: List<Workout> = emptyList(), val sessions: List<Session> = emptyList(), val activeId: String? = null, val rest: Boolean = true)

fun classics(): List<Exercise> = listOf("Bench press|Barbell|Chest", "Squat|Barbell|Legs", "Deadlift|Barbell|Back", "Overhead press|Barbell|Shoulders", "Row|Dumbbell|Back",
    "Bicep curl|Dumbbell|Arms", "Skull crusher|Dumbbell|Arms", "Lateral raise|Dumbbell|Shoulders", "Pull-up|Body weight|Back", "Push-up|Body weight|Chest", "Lunge|Dumbbell|Legs",
    "Plank|Body weight|Core", "Leg press|Other|Legs", "Lat pulldown|Other|Back")
    .mapIndexed { i, s -> s.split('|').let { (name, kit, part) -> Exercise("classic-$i", name, kit, part) } }

// ---- Exercise order --------------------------------------------------------------------------

/** How the Exercises list and the catalogue are ordered. Manual is the stored order, changed by dragging. */
enum class Sort(val label: String) { Name("A–Z"), Part("Body part"), Manual("Manual") }
fun List<Exercise>.ordered(sort: Sort): List<Exercise> {
    val byName = if (AppLanguage.swedish) {
        val swedish = java.text.Collator.getInstance(AppLanguage.locale)
        Comparator<Exercise> { a, b -> swedish.compare(a.displayName, b.displayName) }
    } else compareBy { it: Exercise -> it.name.lowercase(Locale.UK) }
    return when (sort) {
        Sort.Name -> sortedWith(byName)
        Sort.Part -> sortedWith(compareBy<Exercise> { parts.indexOf(it.part).let { i -> if (i < 0) parts.size else i } }.then(byName))
        Sort.Manual -> this
    }
}
/** Moves the item with key [from] to where the item with key [to] is: the order a held card is dragged into. */
fun <T> List<T>.moved(from: Any, to: Any, key: (T) -> Any): List<T> {
    val a = indexOfFirst { key(it) == from }; val b = indexOfFirst { key(it) == to }
    if (a < 0 || b < 0 || a == b) return this
    return toMutableList().apply { add(b, removeAt(a)) }
}

// ---- Supersets -------------------------------------------------------------------------------

/** Supersets as written in a gym program: the first linked group is A, its members A1, A2 in list order. */
class Supersets(rows: List<Occurrence>) {
    private val live = rows.mapNotNull { it.group }.groupingBy { it }.eachCount().filterValues { it >= 2 }.keys
    private val order = rows.mapNotNull { it.group }.filter { it in live }.distinct()
    private val members = rows.filter { it.group in live }.groupBy { it.group!! }
    /** How many supersets there are; the next one started gets this index. */
    val count get() = order.size
    /** 0 for A, 1 for B; null when [o] isn't in a superset. */
    fun index(o: Occurrence): Int? = o.group?.let { order.indexOf(it) }?.takeIf { it >= 0 }
    fun tag(o: Occurrence): String? = index(o)?.let { i -> "${'A' + i}${members[o.group]!!.indexOfFirst { it.id == o.id } + 1}" }
    fun linked(a: Occurrence?, b: Occurrence?) = a != null && b != null && a.group != null && a.group == b.group && a.group in live
}
/** Joins [target] to [source]'s superset (starting one if needed) and moves it directly under the group. */
fun List<Occurrence>.linked(source: String, target: String): List<Occurrence> {
    val s = firstOrNull { it.id == source } ?: return this
    if (source == target || none { it.id == target }) return this
    val group = s.group ?: id()
    val grouped = map { if (it.id == source || it.id == target) it.copy(group = group) else it }
    val moving = grouped.first { it.id == target }
    val rest = grouped.filterNot { it.id == target }
    return rest.toMutableList().apply { add(rest.indexOfLast { it.group == group } + 1, moving) }.tidyGroups()
}
fun List<Occurrence>.unlinked(target: String): List<Occurrence> = map { if (it.id == target) it.copy(group = null) else it }.tidyGroups()
/** A superset of one is no superset. */
fun List<Occurrence>.tidyGroups(): List<Occurrence> {
    val counts = mapNotNull { it.group }.groupingBy { it }.eachCount()
    return map { if (it.group != null && (counts[it.group] ?: 0) < 2) it.copy(group = null) else it }
}

// ---- Score cards -----------------------------------------------------------------------------

private val heaviestFirst = compareBy<SetRow>({ it.load() }, { it.count() })
/** The completed sets that count: checked, with a valid load and reps. */
fun Occurrence.completed() = sets.filter { it.completed }
/** The set a score card shows: a record-holding set if there is one, otherwise the heaviest (more reps break ties). */
fun Occurrence.bestSet(records: Set<String> = emptySet()): SetRow? = completed().let { done -> done.filter { it.id in records }.maxWithOrNull(heaviestFirst) ?: done.maxWithOrNull(heaviestFirst) }
/** Total kilograms moved: load × reps over every completed set. */
fun Session.lifted(): Double = exercises.sumOf { o -> o.completed().sumOf { it.load()!! * it.count()!! } }
/** How long a session took; a running one is still counting. */
fun Book.duration(s: Session, now: Long = System.currentTimeMillis()): Long? = (s.ended ?: if (s.id == activeId) now else s.lastCompleted)?.minus(s.started)?.coerceAtLeast(0)
/** Every set that holds one of its exercise's three records. */
fun Book.recordSets(): Set<String> = sessions.asSequence().flatMap { it.exercises }.map { it.exerciseId }.distinct()
    .flatMap { e -> bests(e).let { b -> listOfNotNull(b.heaviest, b.volume, b.estimate).map { it.set.id } } }.toSet()
/** Workouts started in each of the last [weeks] weeks (Monday first), oldest first, with each week's Monday. */
fun Book.weekly(now: Long = System.currentTimeMillis(), zone: ZoneId = ZoneId.systemDefault(), weeks: Int = 6): List<Pair<LocalDate, Int>> {
    val monday = Instant.ofEpochMilli(now).atZone(zone).toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val days = sessions.map { Instant.ofEpochMilli(it.started).atZone(zone).toLocalDate() }
    return (weeks - 1 downTo 0).map { back -> monday.minusWeeks(back.toLong()).let { start -> start to days.count { !it.isBefore(start) && it.isBefore(start.plusWeeks(1)) } } }
}

/** Session starts in this local Monday–Sunday period, including active and partial sessions. */
fun Book.sessionsInWeek(monday: LocalDate?, zone: ZoneId = ZoneId.systemDefault()): List<Session> = sessions.filter { s ->
    monday == null || Instant.ofEpochMilli(s.started).atZone(zone).toLocalDate().let { !it.isBefore(monday) && it.isBefore(monday.plusWeeks(1)) }
}.sortedByDescending { it.started }

// ---- Values ----------------------------------------------------------------------------------

enum class Field { Weight, Reps }
fun SetRow.text(field: Field) = if (field == Field.Weight) weight else reps
fun SetRow.with(field: Field, value: String, manual: Boolean = true) = if (field == Field.Weight) copy(weight = value, manualWeight = manual) else copy(reps = value, manualReps = manual)

/** First digit replaces a scrolled value; comma and Backspace continue editing that value. */
class ValueEntry {
    private var replacing = true
    fun scrolled() { replacing = true }
    fun key(value: String, key: String): String {
        val next = when (key) {
            "⌫" -> value.dropLast(1)
            "," -> if (value.contains(',') || value.contains('.')) value else value.ifBlank { "0" } + ","
            else -> if (replacing) key else value + key
        }
        replacing = false
        return next
    }
}

/** The values a set can slide through: 0–30 kg in 0.5 kg steps, then whole kilograms; reps are whole numbers. */
object Scale {
    val weights: List<Double> = (0..60).map { it * 0.5 } + (31..500).map { it.toDouble() }
    val reps: List<Int> = (1..200).toList()
    /** Existing values that fall between steps (an old 32.5 kg, say) stay reachable instead of being rounded away. */
    fun weights(including: List<Double>): List<Double> = (weights + including.filter { it !in weights }).distinct().sorted()
    fun reps(including: List<Int>): List<Int> = (reps + including.filter { it !in reps }).distinct().sorted()
}
fun List<Double>.nearest(value: Double): Int = indices.minByOrNull { abs(this[it] - value) } ?: 0
fun List<Int>.nearestCount(value: Int): Int = indices.minByOrNull { abs(this[it] - value) } ?: 0

private fun SetRow.matchesTarget(original: SetRow, field: Field): Boolean {
    if (text(field).isBlank() || text(field) == original.text(field)) return true
    // A comma, decimal point or trailing zero does not make a different load.
    return when (field) {
        Field.Weight -> load()?.equals(original.load()) == true
        Field.Reps -> count()?.equals(original.count()) == true
    }
}

/** Manual and completed rows stop both columns. In a live workout, a different target stops just its column. */
fun Occurrence.followers(index: Int, field: Field, activeSession: Boolean = false): Set<String> =
    sets.drop(index + 1).takeWhile { !it.touched && (!activeSession || it.matchesTarget(sets[index], field)) }
        .mapTo(mutableSetOf()) { it.id }
fun Occurrence.withValue(setId: String, field: Field, value: String, followers: Set<String>, manual: Boolean = true) = copy(sets = sets.map {
    when { it.id == setId -> it.with(field, value, manual); it.id in followers && !it.touched -> it.with(field, value, false); else -> it }
})
/** A single edit: eligible rows underneath take the value and remain automatic. */
fun Occurrence.edited(index: Int, field: Field, value: String, activeSession: Boolean = false) =
    withValue(sets[index].id, field, value, followers(index, field, activeSession))

/** Undo one comparison tap, including only the automatic values that followed it. */
internal class PreviousSetCopy private constructor(
    val occurrenceId: String,
    private val copied: SetRow,
    private val originals: Map<String, SetRow>
) {
    val setId get() = copied.id
    val original get() = originals.getValue(setId)

    companion object {
        fun capture(before: Occurrence, after: Occurrence, index: Int): PreviousSetCopy? {
            val old = before.sets[index]
            val copied = after.sets[index]
            if (!old.completed || (old.load() == copied.load() && old.count() == copied.count())) return null
            val changed = before.sets.filterIndexed { i, row -> row != after.sets[i] }
            return PreviousSetCopy(before.id, copied, changed.associateBy { it.id })
        }
    }

    fun available(current: Occurrence) = current.id == occurrenceId && copied in current.sets

    fun restore(current: Occurrence): Occurrence {
        if (!available(current)) return current
        return current.copy(sets = current.sets.map { row ->
            val old = originals[row.id] ?: return@map row
            when {
                row.id == setId -> old
                row.done -> row
                // A later edit to one column owns that column, even if it matches the copied number.
                else -> row.copy(
                    weight = if (!row.manualWeight && row.weight == copied.weight) old.weight else row.weight,
                    reps = if (!row.manualReps && row.reps == copied.reps) old.reps else row.reps
                )
            }
        })
    }
}

// ---- History by set position -----------------------------------------------------------------

/** Which of this exercise's occurrences [o] is in its list: the first Bench press block is 0, a second one 1. */
fun List<Occurrence>.ordinal(o: Occurrence): Int = filter { it.exerciseId == o.exerciseId }.indexOfFirst { it.id == o.id }.coerceAtLeast(0)

/**
 * Earlier training, looked up by set position. The same exercise's nth set is the same set in every
 * workout: set 2 of Bench press in Push follows set 2 of Bench press in Upper. Only sessions that
 * started before [before] count, and [skip] (the session being shown) never describes itself.
 */
class History(book: Book, before: Long = Long.MAX_VALUE, skip: String? = null) {
    private val earlier = book.sessions.filter { it.id != skip && it.started < before }.sortedByDescending { it.started }
    private fun occurrences(exerciseId: String, ordinal: Int) = earlier.asSequence().mapNotNull { s ->
        s.exercises.filter { it.exerciseId == exerciseId }.let { it.getOrNull(ordinal) ?: it.lastOrNull() }
    }
    /** The newest occurrence of this exercise: its set count shapes a new occurrence. */
    fun latest(exerciseId: String, ordinal: Int): Occurrence? = occurrences(exerciseId, ordinal).firstOrNull { it.sets.isNotEmpty() }
    /** Look past sessions without a comment, including ones with no completed sets. */
    fun lastComment(exerciseId: String, ordinal: Int): String? =
        occurrences(exerciseId, ordinal).firstOrNull { it.comment.isNotBlank() }?.comment
    /** The last time this set was actually completed. */
    fun done(exerciseId: String, ordinal: Int, index: Int): SetRow? = occurrences(exerciseId, ordinal).firstNotNullOfOrNull { o -> o.sets.getOrNull(index)?.takeIf { it.done && it.valid() } }
    /** The newest valid values for this set, completed or not. */
    fun planned(exerciseId: String, ordinal: Int, index: Int): SetRow? = occurrences(exerciseId, ordinal).firstNotNullOfOrNull { o -> o.sets.getOrNull(index)?.takeIf { it.valid() } }
    /** Fresh unchecked sets in [shape]'s count, each taking what was last done at its position. */
    fun fill(exerciseId: String, ordinal: Int, shape: List<SetRow>): List<SetRow> = shape.mapIndexed { n, row ->
        val known = done(exerciseId, ordinal, n) ?: planned(exerciseId, ordinal, n)
        val source = known ?: row
        SetRow(weight = source.weight, reps = source.reps, previous = known?.summary() ?: "", manualWeight = false, manualReps = false)
    }
}

/** Without history a new exercise starts empty, so the first values entered flow down. Body weight starts at 0 kg added. */
fun blankSets(equipment: String) = List(3) { SetRow(weight = if (equipment == "Body weight") "0" else "", reps = "", manualWeight = false, manualReps = false) }

fun Book.newOccurrence(e: Exercise, into: List<Occurrence> = emptyList(), skip: String? = null): Occurrence {
    val ordinal = into.count { it.exerciseId == e.id }
    // Both adding and replacing use the same cutoff as the session's Last time column.
    val before = if (skip == null) Long.MAX_VALUE else sessions.first { it.id == skip }.started
    val history = History(this, before, skip)
    val shape = history.latest(e.id, ordinal)?.sets
    return Occurrence(exerciseId = e.id, name = e.name, equipment = e.equipment, sets = if (shape == null) blankSets(e.equipment) else history.fill(e.id, ordinal, shape))
}
/** Swaps one occurrence for another exercise in the same place, with that exercise's own history. */
fun Book.replaced(rows: List<Occurrence>, target: String, e: Exercise, skip: String? = null): List<Occurrence> {
    val at = rows.indexOfFirst { it.id == target }
    if (at < 0) return rows
    if (rows[at].exerciseId == e.id || rows.any { it.id != target && it.exerciseId == e.id }) return rows
    return rows.toMutableList().also { it[at] = newOccurrence(e, rows.take(at), skip).copy(group = rows[at].group) }
}

/** Complete contextual creation from the latest catalogue draft. Safe to repeat after restoration. */
fun Book.attachCustom(exerciseId: String, destination: String, preparing: Boolean, target: String): Book {
    val e = exercises.firstOrNull { it.id == exerciseId } ?: return this
    fun attach(rows: List<Occurrence>): List<Occurrence> = when {
        rows.any { it.exerciseId == e.id } -> rows
        target.isNotEmpty() -> replaced(rows, target, e, if (preparing) null else destination)
        else -> rows + newOccurrence(e, rows, if (preparing) null else destination)
    }
    return if (preparing) copy(workouts = workouts.map { if (it.id == destination) it.copy(exercises = attach(it.exercises)) else it })
    else copy(sessions = sessions.map { if (it.id == destination) it.copy(exercises = attach(it.exercises)) else it })
}

fun Book.started(w: Workout, now: Long = System.currentTimeMillis()): Book {
    require(activeId == null) { uiText("A workout is already running", "Ett träningspass pågår redan") }
    // This workout's last session decides how many sets each occurrence has; values come from the
    // newest training of the same set position in any workout.
    val previous = sessions.filter { it.templateId == w.id }.maxByOrNull { it.started }
    val history = History(this, now + 1)
    val s = Session(templateId = w.id, name = w.name, started = now, exercises = w.exercises.map { o ->
        val ordinal = w.exercises.ordinal(o)
        val shape = previous?.exercises?.firstOrNull { it.id == o.id }?.sets?.takeIf { it.isNotEmpty() } ?: history.latest(o.exerciseId, ordinal)?.sets ?: o.sets
        o.copy(sets = history.fill(o.exerciseId, ordinal, shape), comment = "")
    })
    return copy(sessions = sessions + s, activeId = s.id)
}
fun Book.again(s: Session): Book {
    require(activeId == null)
    val fresh = s.copy(id = id(), started = System.currentTimeMillis(), ended = null, lastCompleted = null, exercises = s.exercises.map { o ->
        o.copy(comment = "", sets = o.sets.map { r -> r.copy(id = id(), done = false, previous = r.summary(), manualWeight = false, manualReps = false) })
    })
    return copy(sessions = sessions + fresh, activeId = fresh.id)
}
fun Book.session(s: Session) = copy(sessions = sessions.map { if (it.id == s.id) s else it })

/** The catalogue commits each tap. Keep the order from entry even when several rows are
 * deselected and reselected out of order. New picks always follow the original rows. */
internal class ExerciseSelection(val initial: List<Occurrence>) {
    private val additions = mutableListOf<Occurrence>()

    fun toggle(rows: List<Occurrence>, exercise: Exercise, create: () -> Occurrence): List<Occurrence> {
        if (rows.any { it.exerciseId == exercise.id }) return rows.filterNot { it.exerciseId == exercise.id }
        val order = initial + additions
        val returning = order.filter { it.exerciseId == exercise.id }
        return if (returning.isEmpty()) rows + create().also { additions.add(it) }
            else insertOriginals(rows, returning, order)
    }

    fun removedFrom(session: Session): RemovedExercises? {
        val present = session.exercises.mapTo(mutableSetOf()) { it.id }
        val removed = initial.filter { o ->
            o.id !in present && (o.comment.isNotBlank() || o.sets.any { it.done })
        }
        return if (removed.isEmpty()) null else RemovedExercises(session.id, removed, session.exercises.map { it.id })
    }

    private fun insertOriginals(current: List<Occurrence>, returning: List<Occurrence>, order: List<Occurrence> = initial): List<Occurrence> {
        val existing = current.associateBy { it.id }
        val restored = returning.associateBy { it.id }
        val originalIds = order.mapTo(mutableSetOf()) { it.id }
        return order.mapNotNull { existing[it.id] ?: restored[it.id] } + current.filterNot { it.id in originalIds }
    }

    inner class RemovedExercises(val sessionId: String, val removed: List<Occurrence>, private val exitOrder: List<String>) {
        private fun eligible(book: Book): Session? {
            val session = book.sessions.firstOrNull { it.id == sessionId } ?: return null
            val rows = session.exercises
            if (rows.any { row -> removed.any { it.exerciseId == row.exerciseId } }) return null
            // Later additions and set/comment edits are independent. Never undo through a reorder.
            if (rows.take(exitOrder.size).map { it.id } != exitOrder) return null
            return session
        }

        fun available(book: Book) = eligible(book) != null
        fun restore(book: Book): Book {
            val session = eligible(book) ?: return book
            return book.session(session.copy(exercises = insertOriginals(session.exercises, removed)))
        }
    }
}

fun Book.ended(now: Long = System.currentTimeMillis()) = copy(sessions = sessions.map { if (it.id == activeId) it.copy(ended = now) else it }, activeId = null)

/** Undo only owns the removed session. If a workout started meanwhile, keep the cancelled one in History. */
fun Book.restoreSession(removed: Session, original: Book, deletedAt: Long): Book {
    if (sessions.any { it.id == removed.id }) return this
    if (original.activeId != removed.id) return copy(sessions = sessions + removed)
    val earlierIds = original.sessions.mapTo(mutableSetOf()) { it.id }
    return if (activeId == null && sessions.all { it.id in earlierIds })
        copy(sessions = sessions + removed, activeId = removed.id)
    else copy(sessions = sessions + removed.copy(ended = deletedAt))
}

fun Occurrence.addSet() = copy(sets = sets + (sets.lastOrNull()?.copy(id = id(), done = false, previous = "", manualWeight = false, manualReps = false) ?: SetRow(weight = "", reps = "")))

// ---- Records ---------------------------------------------------------------------------------

/** A comment can explain why even the first set was skipped. Keep repeated blocks separate. */
fun Book.exerciseHistory(exercise: String): List<Pair<Session, List<Occurrence>>> =
    sessions.sortedByDescending { it.started }.mapNotNull { session ->
        val blocks = session.exercises.filter { it.exerciseId == exercise && (it.comment.isNotBlank() || it.sets.any(SetRow::completed)) }
        if (blocks.isEmpty()) null else session to blocks
    }

data class Record(val session: Session, val occurrence: Occurrence, val set: SetRow)
fun Book.records(exercise: String): List<Record> = sessions.sortedByDescending { it.started }.flatMap { s -> s.exercises.filter { it.exerciseId == exercise }.flatMap { o -> o.completed().map { Record(s, o, it) } } }
data class Bests(val heaviest: Record?, val volume: Record?, val estimate: Record?)
fun Book.bests(exercise: String): Bests {
    val r = records(exercise)
    return Bests(r.maxWithOrNull(compareBy<Record> { it.set.load() }.thenBy { it.set.count() }), r.maxByOrNull { it.set.load()!! * it.set.count()!! }, r.maxByOrNull { it.set.estimate() })
}
/** Most reps ever completed at exactly this load: the number a reps PB at this weight has to beat. */
fun Book.mostReps(exercise: String, load: Double?): Record? = if (load == null) null else records(exercise).filter { it.set.load() == load }.maxByOrNull { it.set.count()!! }
