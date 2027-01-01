package dev.kalle.training

import org.json.JSONArray
import org.json.JSONObject

object Codec {
    private fun arr(a: JSONArray) = (0 until a.length()).map { a.getJSONObject(it) }
    private fun set(r: SetRow) = JSONObject().put("id", r.id).put("weight", r.weight).put("reps", r.reps).put("done", r.done).put("previous", r.previous).put("manualWeight", r.manualWeight).put("manualReps", r.manualReps)
    private fun set(j: JSONObject) = SetRow(j.getString("id"), j.getString("weight"), j.getString("reps"), j.optBoolean("done"), j.optString("previous"),
        j.optBoolean("manualWeight", j.getString("weight").isNotBlank()), j.optBoolean("manualReps", j.getString("reps").isNotBlank()))
    private fun occ(o: Occurrence) = JSONObject().put("id", o.id).put("exercise", o.exerciseId).put("name", o.name).put("equipment", o.equipment)
        .put("sets", JSONArray(o.sets.map(::set))).put("group", o.group).put("comment", o.comment.takeIf { it.isNotBlank() })
    private fun occ(j: JSONObject) = Occurrence(j.getString("id"), j.getString("exercise"), j.getString("name"), j.getString("equipment"),
        arr(j.getJSONArray("sets")).map(::set), j.optString("group").takeIf { it.isNotEmpty() }, j.opt("comment") as? String ?: "")
    internal fun encodeSelection(selection: ExerciseSelection) = JSONArray(selection.initial.map(::occ)).toString()
    internal fun decodeSelection(raw: String) = ExerciseSelection(arr(JSONArray(raw)).map(::occ))
    // Exercises saved before body parts existed take their classic's part, otherwise Other.
    private val classicParts = classics().associate { it.id to it.part }
    private fun exercise(j: JSONObject) = Exercise(j.getString("id"), j.getString("name"), j.getString("equipment"), j.optString("part").ifEmpty { classicParts[j.getString("id")] ?: "Other" })
    fun encode(b: Book): String = JSONObject().put("version", 1).put("exercises", JSONArray(b.exercises.map { JSONObject().put("id", it.id).put("name", it.name).put("equipment", it.equipment).put("part", it.part) }))
        .put("workouts", JSONArray(b.workouts.map { JSONObject().put("id", it.id).put("name", it.name).put("exercises", JSONArray(it.exercises.map(::occ))) }))
        .put("sessions", JSONArray(b.sessions.map { JSONObject().put("id", it.id).put("template", it.templateId).put("name", it.name).put("started", it.started).put("ended", it.ended).put("last", it.lastCompleted).put("exercises", JSONArray(it.exercises.map(::occ))) }))
        .put("active", b.activeId).put("rest", b.rest).toString()
    fun decode(raw: String): Book {
        val j = JSONObject(raw); require(j.getInt("version") == 1)
        return Book(arr(j.getJSONArray("exercises")).map(::exercise),
            arr(j.getJSONArray("workouts")).map { Workout(it.getString("id"), it.getString("name"), arr(it.getJSONArray("exercises")).map(::occ)) },
            arr(j.getJSONArray("sessions")).map { Session(it.getString("id"), it.optString("template").takeIf { s -> s.isNotEmpty() }, it.getString("name"), it.getLong("started"), if (it.has("ended")) it.getLong("ended") else null, arr(it.getJSONArray("exercises")).map(::occ), if (it.has("last")) it.getLong("last") else null) },
            j.optString("active").takeIf { it.isNotEmpty() }, j.optBoolean("rest", true))
    }
}
