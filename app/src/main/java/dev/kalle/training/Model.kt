package dev.kalle.training

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

fun id(): String = UUID.randomUUID().toString()
data class Exercise(val id: String = id(), val name: String = "", val equipment: String = "Dumbbell")
val equipment = listOf("Body weight", "Dumbbell", "Barbell", "Other")
data class SetRow(val id: String = id(), val weight: String = "0", val reps: String = "8", val done: Boolean = false, val previous: String = "") {
    fun load(): Double? = weight.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 && it <= 10000 }
    fun count(): Int? = reps.toIntOrNull()?.takeIf { it in 1..10000 }
    fun valid() = load() != null && count() != null
    fun summary() = "$weight kg × $reps"
    fun estimate() = load()!! * if(count() == 1) 1.0 else (1.0 + count()!! / 30.0)
}
data class Occurrence(val id: String = id(), val exerciseId: String, val name: String, val equipment: String, val sets: List<SetRow> = listOf(SetRow(), SetRow(), SetRow()))
data class Workout(val id: String = id(), val name: String = "", val exercises: List<Occurrence> = emptyList())
data class Session(val id: String = id(), val templateId: String? = null, val name: String, val started: Long = System.currentTimeMillis(), val ended: Long? = null, val exercises: List<Occurrence>, val lastCompleted: Long? = null) {
    val complete get() = exercises.isNotEmpty() && exercises.all { it.sets.isNotEmpty() && it.sets.all { s -> s.done && s.valid() } }
}
data class Book(val exercises: List<Exercise> = classics(), val workouts: List<Workout> = emptyList(), val sessions: List<Session> = emptyList(), val activeId: String? = null, val rest: Boolean = true)
fun classics(): List<Exercise> = listOf("Bench press|Barbell", "Squat|Barbell", "Deadlift|Barbell", "Overhead press|Barbell", "Row|Dumbbell", "Bicep curl|Dumbbell", "Skull crusher|Dumbbell", "Lateral raise|Dumbbell", "Pull-up|Body weight", "Push-up|Body weight", "Lunge|Dumbbell", "Plank|Body weight", "Leg press|Other", "Lat pulldown|Other").mapIndexed { i, s -> Exercise("classic-$i", s.substringBefore('|'), s.substringAfter('|')) }
fun Book.lastSets(exerciseId: String): List<SetRow>? = sessions.sortedByDescending { it.started }.firstNotNullOfOrNull { s -> s.exercises.firstOrNull { it.exerciseId == exerciseId && it.sets.isNotEmpty() }?.sets }
fun Book.newOccurrence(e: Exercise): Occurrence = Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment).let { o -> lastSets(e.id)?.let { sets -> o.copy(sets=sets.map { it.copy(id=id(),done=false,previous=it.summary()) }) } ?: o }
fun Book.started(w: Workout, now: Long = System.currentTimeMillis()): Book {
    require(activeId == null) { "A workout is already running" }
    val previous = sessions.filter { it.templateId == w.id }.maxByOrNull { it.started }
    val s = Session(templateId = w.id, name = w.name, started = now, exercises = w.exercises.map { o ->
        val earlier = previous?.exercises?.firstOrNull { it.id == o.id }?.sets ?: lastSets(o.exerciseId)
        val source = earlier ?: o.sets
        o.copy(sets = source.map { it.copy(id = id(), done = false, previous = if(earlier != null) it.summary() else "") })
    })
    return copy(sessions = sessions + s, activeId = s.id)
}
fun Book.again(s: Session): Book {
    require(activeId == null)
    val fresh = s.copy(id = id(), started = System.currentTimeMillis(), ended = null, lastCompleted = null, exercises = s.exercises.map { it.copy(sets = it.sets.map { r -> r.copy(id = id(), done = false, previous = r.summary()) }) })
    return copy(sessions = sessions + fresh, activeId = fresh.id)
}
fun Book.session(s: Session) = copy(sessions = sessions.map { if(it.id == s.id) s else it })
fun Book.ended(now: Long = System.currentTimeMillis()) = copy(sessions = sessions.map { if(it.id == activeId) it.copy(ended = now) else it }, activeId = null)
fun Occurrence.addSet() = copy(sets = sets + (sets.lastOrNull()?.copy(id = id(), done = false, previous = "") ?: SetRow()))
data class Record(val session: Session, val occurrence: Occurrence, val set: SetRow)
fun Book.records(exercise: String): List<Record> = sessions.sortedByDescending { it.started }.flatMap { s -> s.exercises.filter { it.exerciseId == exercise }.flatMap { o -> o.sets.filter { it.done && it.valid() }.map { Record(s, o, it) } } }
data class Bests(val heaviest: Record?, val volume: Record?, val estimate: Record?)
fun Book.bests(exercise: String): Bests {
    val r = records(exercise)
    return Bests(r.maxWithOrNull(compareBy<Record> { it.set.load() }.thenBy { it.set.count() }), r.maxByOrNull { it.set.load()!! * it.set.count()!! }, r.maxByOrNull { it.set.estimate() })
}
object Codec {
    private fun arr(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
    private fun set(r: SetRow) = JSONObject().put("id",r.id).put("weight",r.weight).put("reps",r.reps).put("done",r.done).put("previous",r.previous)
    private fun set(j: JSONObject) = SetRow(j.getString("id"),j.getString("weight"),j.getString("reps"),j.optBoolean("done"),j.optString("previous"))
    private fun occ(o: Occurrence) = JSONObject().put("id",o.id).put("exercise",o.exerciseId).put("name",o.name).put("equipment",o.equipment).put("sets",JSONArray(o.sets.map(::set)))
    private fun occ(j: JSONObject) = Occurrence(j.getString("id"),j.getString("exercise"),j.getString("name"),j.getString("equipment"),arr(j.getJSONArray("sets")).map(::set))
    fun encode(b: Book): String = JSONObject().put("version",1).put("exercises", JSONArray(b.exercises.map { JSONObject().put("id",it.id).put("name",it.name).put("equipment",it.equipment) }))
        .put("workouts",JSONArray(b.workouts.map { JSONObject().put("id",it.id).put("name",it.name).put("exercises",JSONArray(it.exercises.map(::occ))) }))
        .put("sessions",JSONArray(b.sessions.map { JSONObject().put("id",it.id).put("template",it.templateId).put("name",it.name).put("started",it.started).put("ended",it.ended).put("last",it.lastCompleted).put("exercises",JSONArray(it.exercises.map(::occ))) }))
        .put("active",b.activeId).put("rest",b.rest).toString()
    fun decode(raw: String): Book { val j = JSONObject(raw); require(j.getInt("version") == 1)
        return Book(arr(j.getJSONArray("exercises")).map { Exercise(it.getString("id"),it.getString("name"),it.getString("equipment")) }, arr(j.getJSONArray("workouts")).map { Workout(it.getString("id"),it.getString("name"),arr(it.getJSONArray("exercises")).map(::occ)) }, arr(j.getJSONArray("sessions")).map { Session(it.getString("id"),it.optString("template").takeIf { s -> s.isNotEmpty() },it.getString("name"),it.getLong("started"),if(it.has("ended")) it.getLong("ended") else null,arr(it.getJSONArray("exercises")).map(::occ),if(it.has("last")) it.getLong("last") else null) }, j.optString("active").takeIf { it.isNotEmpty() },j.optBoolean("rest",true))
    }
}
