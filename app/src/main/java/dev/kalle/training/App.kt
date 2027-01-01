package dev.kalle.training

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.Saver
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.window.Popup
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleStartEffect
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import org.json.JSONArray
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

fun date(t: Long, zone: ZoneId = ZoneId.systemDefault()): String = Instant.ofEpochMilli(t).atZone(zone).format(DateTimeFormatter.ofPattern("EEE d MMM yyyy, HH:mm", AppLanguage.locale))
fun shortDate(t: Long): String = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM", AppLanguage.locale))
fun shortDate(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", AppLanguage.locale))
/** 52 min, 1 h 05 min. */
private fun formatMinutes(m: Long): String = if (m < 60) "$m min" else "${m / 60} h ${(m % 60).toString().padStart(2, '0')} min"
/** 2 340 kg: thousands split by a thin space. */
fun kilos(kg: Double): String = String.format(Locale.UK, "%,d", kg.roundToLong()).replace(',', ' ') + " kg"

private data class WorkoutStart(val name: String, val action: () -> Unit)

/** A session opened from exercise history can itself lead to another exercise and session. */
private data class ExerciseOrigin(val parent: String, val selected: String, val exercise: String)
private fun List<ExerciseOrigin>.encodeOrigins() = JSONArray(map { JSONArray(listOf(it.parent, it.selected, it.exercise)) }).toString()
private fun decodeOrigins(value: String) = runCatching {
    val array = JSONArray(value)
    List(array.length()) { i ->
        val item = array.getJSONArray(i)
        ExerciseOrigin(item.getString(0), item.getString(1), item.getString(2))
    }
}.getOrDefault(emptyList())

@Composable fun TrainingApp(store: Store, historyNow: () -> ZonedDateTime = { ZonedDateTime.now() }) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("view", 0) }
    var screen by rememberSaveable { mutableStateOf(prefs.getString("screen", "home")!!) }
    var tab by rememberSaveable { mutableStateOf(prefs.getString("tab", "Workouts")!!) }
    var selected by rememberSaveable { mutableStateOf(prefs.getString("selected", "")!!) }
    var exercise by rememberSaveable { mutableStateOf(prefs.getString("exercise", "")!!) }
    var origin by rememberSaveable { mutableStateOf(prefs.getString("origin", "home")!!) }
    var chooseOrigin by rememberSaveable { mutableStateOf(prefs.getString("chooseOrigin", "workout")!!) }
    // The occurrence being replaced from the catalogue; empty when the catalogue adds exercises.
    var chooseTarget by rememberSaveable { mutableStateOf(prefs.getString("chooseTarget", "")!!) }
    var query by rememberSaveable { mutableStateOf(prefs.getString("query", "")!!) }
    var sort by rememberSaveable { mutableStateOf(runCatching { Sort.valueOf(prefs.getString("sort", "Manual")!!) }.getOrDefault(Sort.Manual)) }
    var chooseQuery by rememberSaveable { mutableStateOf(prefs.getString("chooseQuery", "")!!) }
    var historyWeek by rememberSaveable { mutableStateOf(prefs.getString("historyWeek", "")!!) }
    var focusNew by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<WorkoutStart?>(null) }
    var origins by rememberSaveable(stateSaver = Saver<List<ExerciseOrigin>, String>(save = { it.encodeOrigins() }, restore = ::decodeOrigins)) {
        mutableStateOf(decodeOrigins(prefs.getString("exerciseOrigins", "[]")!!))
    }
    val book = store.book
    val inCatalogue = screen == "choose" || (screen == "exercise" && origin == "choose")
    val selection = if (inCatalogue && chooseTarget.isEmpty()) {
        rememberSaveable(saver = Saver<ExerciseSelection, String>(save = { Codec.encodeSelection(it) }, restore = Codec::decodeSelection)) {
            val rows = if (chooseOrigin == "workout") book.workouts.firstOrNull { it.id == selected }?.exercises
                else book.sessions.firstOrNull { it.id == selected }?.exercises
            ExerciseSelection(rows.orEmpty())
        }
    } else null
    val editTarget = remember { mutableStateOf<EditTarget?>(null) }
    val snack = remember { SnackbarHostState() }
    val exports = rememberExportActions(snack)
    val scope = rememberCoroutineScope()
    val workoutList = savedList("workouts"); val exerciseList = savedList("exercises"); val historyList = savedList("history")
    SideEffect {
        prefs.edit().putString("screen", screen).putString("tab", tab).putString("selected", selected).putString("exercise", exercise).putString("origin", origin)
            .putString("exerciseOrigins", origins.encodeOrigins())
            .putString("chooseOrigin", chooseOrigin).putString("chooseTarget", chooseTarget).putString("chooseQuery", chooseQuery).putString("query", query).putString("sort", sort.name).putString("historyWeek", historyWeek).apply()
    }
    fun offerUndo(message: String, valid: (() -> Boolean)? = null, action: () -> Unit) {
        scope.launch {
            snack.currentSnackbarData?.dismiss()
            val offer = coroutineContext.job
            val expiry = valid?.let { check -> launch { snapshotFlow { check() }.first { !it }; offer.cancel() } }
            try {
                if (snack.showSnackbar(message, uiText("Undo", "Ångra"), duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                    editTarget.value = null
                    if (valid?.invoke() != false) action()
                }
            } finally { expiry?.cancel() }
        }
    }
    fun undo(message: String, action: () -> Unit) = offerUndo(message, action = action)
    fun finishSelection() {
        if (chooseOrigin == "session" && selection != null) {
            store.book.sessions.firstOrNull { it.id == selected }?.let { selection.removedFrom(it) }?.let { recovery ->
                val count = recovery.removed.size
                val message = if (count == 1) {
                    val name = recovery.removed.single().displayName
                    uiText("$name removed", "$name har tagits bort")
                } else uiText("$count exercises removed", "$count övningar har tagits bort")
                offerUndo(message, { recovery.available(store.book) }) { store.change(recovery::restore) }
            }
        }
        chooseTarget = ""
        screen = chooseOrigin
    }
    fun back() {
        if (screen == "exercise" && origin == "choose") {
            val destination = selected
            val preparing = chooseOrigin == "workout"
            val oldRows = if (preparing) store.book.workouts.firstOrNull { it.id == destination }?.exercises else store.book.sessions.firstOrNull { it.id == destination }?.exercises
            val old = oldRows?.firstOrNull { it.id == chooseTarget }
            store.change { it.attachCustom(exercise, selected, chooseOrigin == "workout", chooseTarget) }
            val newRows = if (preparing) store.book.workouts.firstOrNull { it.id == destination }?.exercises else store.book.sessions.firstOrNull { it.id == destination }?.exercises
            val fresh = newRows?.firstOrNull { it.exerciseId == exercise }
            if (old != null && fresh != null && old.id != fresh.id) undo((if (AppLanguage.swedish) "${old.displayName} har bytts ut" else "${old.displayName} replaced")) {
                store.change { b ->
                    fun restore(rows: List<Occurrence>) = rows.map { if (it.id == fresh.id) old else it }
                    if (preparing) b.copy(workouts = b.workouts.map { if (it.id == destination) it.copy(exercises = restore(it.exercises)) else it })
                    else b.copy(sessions = b.sessions.map { if (it.id == destination) it.copy(exercises = restore(it.exercises)) else it })
                }
            }
            finishSelection()
        } else if (screen == "choose") {
            finishSelection()
        } else if (screen == "session" && origins.isNotEmpty()) {
            val caller = origins.last()
            origins = origins.dropLast(1)
            selected = caller.selected
            exercise = caller.exercise
            origin = caller.parent
            screen = "exercise"
        } else screen = if (screen == "exercise") origin else "home"
    }
    fun enterSession(id: String) { origins = emptyList(); selected = id; screen = "session" }
    fun launch(name: String, begin: (Book) -> Book) {
        val request = WorkoutStart(name) { store.change(begin); store.book.activeId?.let(::enterSession) }
        if (book.activeId != null) pending = request else request.action()
    }
    fun start(w: Workout) = launch(w.name) { it.started(w) }
    fun again(s: Session) = launch(s.name) { it.again(s) }
    fun changeRowsOf(preparing: Boolean, id: String, f: (List<Occurrence>) -> List<Occurrence>) = store.change { b ->
        if (preparing) b.copy(workouts = b.workouts.map { if (it.id == id) it.copy(exercises = f(it.exercises)) else it })
        else b.copy(sessions = b.sessions.map { if (it.id == id) it.copy(exercises = f(it.exercises)) else it })
    }
    fun openExercise(id: String, from: String) { exercise = id; origin = from; screen = "exercise" }
    BackHandler(screen != "home") { back() }
    val active = book.sessions.firstOrNull { it.id == book.activeId }
    val activeTime = if (screen == "home" && active != null) rememberWorkoutTime(active.started) else null

    Box(Modifier.fillMaxSize().background(Night)) {
        Column(Modifier.fillMaxSize().safeDrawingPadding()) {
            store.error?.let { message ->
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp).clip(Soft).background(Panel).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(message, color = Danger, fontSize = 15.sp)
                    store.recoveryLabel?.let { label -> QuietAction(label, Modifier.offset(x = (-12).dp), action = store::retry) }
                }
            }
            Box(Modifier.weight(1f)) {
                when (screen) {
                    "home" -> Home(store, book, activeTime, exports, tab, query, { query = it }, sort, { sort = it }, when (tab) { "Workouts" -> workoutList; "Exercises" -> exerciseList; else -> historyList }, historyWeek, { historyWeek = it; scope.launch { historyList.scrollToItem(0) } },
                        historyNow = historyNow,
                        newWorkout = { val w = Workout(); store.change { it.copy(workouts = it.workouts + w) }; selected = w.id; screen = "workout"; focusNew = true },
                        newExercise = { val e = Exercise(); store.change { it.copy(exercises = it.exercises + e) }; focusNew = true; openExercise(e.id, "home") },
                        start = ::start, edit = { selected = it.id; screen = "workout" },
                        openExercise = { openExercise(it.id, "home") }, openSession = { enterSession(it.id) })
                    "workout", "session" -> WorkoutScreen(store, book, exports, selected, screen == "workout", focusNew, { focusNew = false }, ::back, editTarget,
                        openExercise = { openExercise(it, screen) },
                        choose = { target ->
                            chooseOrigin = screen; chooseTarget = target.orEmpty(); chooseQuery = ""
                            screen = "choose"
                        },
                        start = ::start, again = ::again, ended = { origins = emptyList(); screen = "home"; tab = "History" },
                        deleted = { origins = emptyList(); screen = "home" }, undo = ::undo)
                    "choose" -> {
                        val preparing = chooseOrigin == "workout"
                        val rows = if (preparing) book.workouts.firstOrNull { it.id == selected }?.exercises else book.sessions.firstOrNull { it.id == selected }?.exercises
                        val target = rows?.firstOrNull { it.id == chooseTarget }
                        val skip = if (preparing) null else selected
                        Chooser(book, rows.orEmpty(), target, chooseQuery, { chooseQuery = it }, sort, { sort = it }, done = ::finishSelection,
                            pick = { e ->
                                if (rows == null) return@Chooser
                                if (target == null && selection != null) changeRowsOf(preparing, selected) { current ->
                                    selection.toggle(current, e) { store.book.newOccurrence(e, current, skip) }
                                }
                                else if (target != null) {
                                    if (e.id == target.exerciseId) { chooseTarget = ""; screen = chooseOrigin; return@Chooser }
                                    if (rows.any { it.id != target.id && it.exerciseId == e.id }) return@Chooser
                                    val at = rows.indexOfFirst { it.id == target.id }
                                    val next = store.book.replaced(rows, target.id, e, skip)
                                    val fresh = next[at]
                                    changeRowsOf(preparing, selected) { current -> current.map { if (it.id == target.id) fresh else it } }
                                    chooseTarget = ""; screen = chooseOrigin
                                    val destination = selected
                                    undo((if (AppLanguage.swedish) "${target.displayName} har bytts ut" else "${target.displayName} replaced")) { changeRowsOf(preparing, destination) { current -> current.map { if (it.id == fresh.id) target else it } } }
                                }
                            },
                            custom = { val e = Exercise(name = chooseQuery); store.change { it.copy(exercises = it.exercises + e) }; focusNew = true; openExercise(e.id, "choose") })
                    }
                    "exercise" -> ExercisePage(book, exercise, focusNew, { focusNew = false }, { e -> store.change { it.copy(exercises = it.exercises.map { old -> if (old.id == e.id) e else old }) } },
                        { s -> origins = origins + ExerciseOrigin(origin, selected, exercise); selected = s.id; screen = "session" }, ::back)
                }
            }
            if (screen == "home") {
                // While a workout runs, it stays one tap away above the tabs.
                if (active != null && activeTime != null) ContinueBanner(active, activeTime, Modifier.zIndex(1f)) { enterSession(active.id) }
                TabBar(listOf("Workouts", "Exercises", "History"), tab) { tab = it }
            }
        }
        // The focusable tape owns its own keys. Only the snackbar above this shield can
        // handle an outside tap. Everything else just closes the editor.
        if (editTarget.value != null) Box(Modifier.matchParentSize().pointerInput(Unit) {
            detectTapGestures { editTarget.value = null }
        })
        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).safeDrawingPadding().padding(bottom = if (screen != "home") 8.dp else if (active != null) 128.dp else 72.dp)) { data ->
            Snackbar(data, shape = Soft, containerColor = Raised, contentColor = Ink, actionColor = Sky)
        }
    }
    pending?.let { request ->
        val current = active?.name.orEmpty().ifBlank { uiText("Workout", "Träningspass") }
        val next = request.name.ifBlank { uiText("Workout", "Träningspass") }
        val destination = if (next == current) uiText("a new $next", "ett nytt $next") else next
        AlertDialog(onDismissRequest = { pending = null }, containerColor = Panel, titleContentColor = Ink, textContentColor = Quiet, shape = CardShape,
            title = { Text(uiText("A workout is in progress", "Ett pass pågår")) },
            text = { Text(uiText("Save $current to History with your progress so far and start $destination?", "Spara $current i historiken med det du har gjort hittills och starta $destination?"),
                Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { QuietAction(uiText("Keep partial & start", "Spara och starta nytt")) { store.change { it.ended() }; pending = null; request.action() } },
            dismissButton = { QuietAction(uiText("Continue current", "Fortsätt pågående pass"), color = Ink) { pending = null; active?.let { enterSession(it.id) } } })
    }
}

/** The running workout, tucked over the top edge of the tabs: its name and how long it has been going. */
@Composable private fun ContinueBanner(s: Session, now: LongState, modifier: Modifier = Modifier, resume: () -> Unit) {
    val elapsed = clock(now.longValue - s.started)
    val name = s.name.ifBlank { uiText("workout", "pass") }
    Row(modifier.fillMaxWidth().padding(horizontal = 20.dp).offset(y = 10.dp).clip(hud(12.dp, 3.dp)).background(Sky)
        .clickable(onClickLabel = (if (AppLanguage.swedish) "Fortsätt $name" else "Continue $name")) { resume() }.semantics(mergeDescendants = true) { contentDescription = (if (AppLanguage.swedish) "Fortsätt $name, $elapsed" else "Continue $name, $elapsed") }
        .heightIn(min = 50.dp).padding(start = 16.dp, end = 12.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.padding(end = 10.dp).size(8.dp)) { drawCircle(Night) }
        FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(uiText("Continue", "Fortsätt"), color = Night, fontSize = 16.sp, lineHeight = 19.sp)
            Text(name, color = Night, fontSize = 16.sp, lineHeight = 19.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Text(elapsed, Modifier.padding(horizontal = 8.dp), color = Night, fontSize = 16.sp, style = Figures, maxLines = 1)
        Glyph(Mark.Go, Night, Modifier.size(18.dp))
    }
}

// ---- Overview --------------------------------------------------------------------------------

/** Android signals local midnight and clock changes. Catch up after a stop without polling. */
@Composable private fun rememberHistoryTime(readNow: () -> ZonedDateTime): ZonedDateTime {
    val context = LocalContext.current
    var time by remember { mutableStateOf(readNow()) }
    LifecycleStartEffect(context, readNow) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { time = readNow() }
        }
        val filter = IntentFilter(Intent.ACTION_DATE_CHANGED).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        time = readNow()
        onStopOrDispose { context.unregisterReceiver(receiver) }
    }
    return time
}

@Composable private fun Home(store: Store, book: Book, activeTime: LongState?, exports: ExportActions, tab: String, query: String, setQuery: (String) -> Unit, sort: Sort, setSort: (Sort) -> Unit, list: LazyListState,
                             historyWeek: String, selectWeek: (String) -> Unit, historyNow: () -> ZonedDateTime,
                             newWorkout: () -> Unit, newExercise: () -> Unit, start: (Workout) -> Unit, edit: (Workout) -> Unit, openExercise: (Exercise) -> Unit, openSession: (Session) -> Unit) {
    val picked = pickedFeedback()
    var historyMenu by remember(tab) { mutableStateOf(false) }
    val monday = runCatching { LocalDate.parse(historyWeek) }.getOrNull()
    val time = if (tab == "Workouts" || tab == "Exercises") null else rememberHistoryTime(historyNow)
    val historySessions = if (time == null) emptyList() else remember(book.sessions, monday, time.zone) {
        book.sessionsInWeek(monday, time.zone)
    }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp, top = 8.dp).heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(tabLabel(tab), Modifier.weight(1f), fontSize = 30.sp, fontWeight = FontWeight.SemiBold)
            if (tab == "Workouts") PlusButton(uiText("New workout", "Nytt pass"), action = newWorkout)
            if (tab == "Exercises") PlusButton(uiText("New exercise", "Ny övning"), action = newExercise)
            if (tab == "History") Box {
                Tool(Mark.Plate, uiText("History options", "Alternativ för historik"), tint = Quiet) { historyMenu = true }
                DropdownMenu(historyMenu, { historyMenu = false }, shape = Soft, containerColor = Raised) {
                    if (historySessions.isNotEmpty()) {
                        if (exports.busy) MenuItem(uiText("Export in progress…", "Exporterar…"), enabled = false) {}
                        else {
                            MenuItem(uiText("Export as PDF", "Exportera som PDF")) { historyMenu = false; exports.save(historyExport(book, monday, ExportFormat.Pdf)) }
                            MenuItem(uiText("Export as CSV", "Exportera som CSV")) { historyMenu = false; exports.save(historyExport(book, monday, ExportFormat.Csv)) }
                        }
                    }
                    LanguageSetting(Modifier.width(256.dp))
                    WorkoutSharingSetting(Modifier.width(256.dp))
                }
            }
        }
        HudRule(Modifier.padding(start = 20.dp, end = 16.dp, top = 2.dp, bottom = 6.dp))
        when (tab) {
            "Workouts" -> {
                val keys = book.workouts.map { it.id }
                val reorder = rememberReorder(list, keys) { from, to -> store.change { b -> b.copy(workouts = b.workouts.moved(keys[from], keys[to]) { it.id }) } }
                val last = remember(book) { book.sessions.filter { it.templateId != null }.groupBy { it.templateId!! }.mapValues { (_, s) -> s.maxOf { it.started } } }
                LazyColumn(Modifier.fillMaxSize().reorderable(reorder, picked = picked), state = list,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (book.workouts.isEmpty()) item(key = "empty") { Text(uiText("Prepare a workout with exercises and sets, then tap it here to start.", "Lägg till övningar och set i ett pass. Tryck sedan på passet här för att starta det."), Modifier.padding(4.dp), color = Quiet, fontSize = 15.sp, lineHeight = 21.sp) }
                    items(book.workouts, key = { it.id }) { w -> WorkoutCard(w, last[w.id], Modifier.reorderItem(reorder, w.id, w.name.ifBlank { uiText("workout", "pass") }), { start(w) }, { edit(w) }) }
                }
            }
            "Exercises" -> {
                SearchField(query, setQuery, uiText("Find an exercise", "Sök övning"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
                SortPills(sort, setSort, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp))
                val shown = book.exercises.filter { it.displayName.contains(query, true) }.ordered(sort)
                val keys = shown.map { it.id }
                val reorder = rememberReorder(list, keys) { from, to -> store.change { b -> b.copy(exercises = b.exercises.moved(keys[from], keys[to]) { it.id }) } }
                LazyColumn(Modifier.fillMaxSize().reorderable(reorder, enabled = sort == Sort.Manual, picked = picked), state = list,
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp)) {
                    exerciseItems(shown, sort) { e ->
                        ExerciseRow(e, sort, if (sort == Sort.Manual) Modifier.reorderItem(reorder, e.id, e.displayName.ifBlank { uiText("exercise", "övning") }) else Modifier, trailing = {
                            if (sort == Sort.Manual) Glyph(Mark.Grip, Quiet.copy(alpha = .6f), Modifier.size(22.dp).semantics { contentDescription = uiText("Hold to drag", "Håll ned för att dra") })
                        }) { openExercise(e) }
                    }
                    if (shown.isEmpty()) item(key = "none") { Text(uiText("No exercise matches. Use the plus to create it.", "Ingen övning hittades. Tryck på plus för att skapa en."), Modifier.padding(8.dp), color = Quiet, fontSize = 15.sp) }
                }
            }
            else -> {
                val records = remember(book) { book.recordSets() }
                val now = checkNotNull(time)
                val weeks = remember(book.sessions, now) { book.weekly(now.toInstant().toEpochMilli(), now.zone) }
                val sessions = historySessions
                LazyColumn(Modifier.fillMaxSize(), state = list, contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item(key = "weeks") { WeekChart(weeks, monday) { selectWeek(it?.toString().orEmpty()) } }
                    if (sessions.isEmpty()) item(key = "empty") { Text(if (monday == null) uiText("Your training sessions will appear here.", "Här visas dina träningspass.") else uiText("No sessions started this week.", "Inga pass påbörjades den här veckan."), Modifier.padding(4.dp), color = Quiet, fontSize = 15.sp) }
                    items(sessions, key = { it.id }) { s -> ScoreCard(s, book, records, activeTime, now.zone) { openSession(s) } }
                }
            }
        }
    }
}

@Composable private fun SortPills(sort: Sort, choose: (Sort) -> Unit, modifier: Modifier = Modifier) =
    Pills(Sort.entries.map { it.name }, sort.name, modifier, label = { categoryLabel(Sort.valueOf(it).label) }) { choose(Sort.valueOf(it)) }

/** Exercises in the chosen order; by body part they are grouped under a heading per part. */
private fun LazyListScope.exerciseItems(shown: List<Exercise>, sort: Sort, row: @Composable LazyItemScope.(Exercise) -> Unit) {
    if (sort != Sort.Part) { items(shown, key = { it.id }) { row(it) }; return }
    shown.groupBy { it.part }.forEach { (part, list) ->
        item(key = "part-$part") {
            Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(categoryLabel(part), color = Sky, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Text("${list.size}", Modifier.padding(start = 8.dp), color = Quiet, fontSize = 13.sp, style = Figures)
                HorizontalDivider(Modifier.padding(start = 10.dp).weight(1f), color = Hairline)
            }
        }
        items(list, key = { it.id }) { row(it) }
    }
}

@Composable private fun WorkoutSharingSetting(modifier: Modifier) {
    val context = LocalContext.current
    var sharing by remember { mutableStateOf(WorkoutCalendar.enabled(context)) }
    Row(
        modifier.toggleable(sharing, role = Role.Switch) {
            WorkoutCalendar.setEnabled(context, it)
            sharing = it
        }.heightIn(min = 52.dp).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(uiText("Share workout history with Calendar", "Dela träningshistorik med Kalender"),
            Modifier.weight(1f).padding(end = 8.dp), color = Ink, fontSize = 16.sp)
        Switch(sharing, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = Sky, checkedThumbColor = Night))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun ExerciseRow(e: Exercise, sort: Sort, modifier: Modifier = Modifier, label: String = uiText("Records and history", "Rekord och historik"), trailing: @Composable RowScope.() -> Unit = {}, click: () -> Unit) {
    Row(modifier.fillMaxWidth().clip(Soft).combinedClickable(onClickLabel = label, onLongClick = {}, hapticFeedbackEnabled = false, onClick = click)
        .heightIn(min = 58.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Glyph(equipmentMark(e.equipment), Quiet, Modifier.padding(end = 12.dp).size(22.dp))
        Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
            Text(e.displayName.ifBlank { uiText("New exercise", "Ny övning") }, fontSize = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(if (sort == Sort.Part) categoryLabel(e.equipment) else "${categoryLabel(e.equipment)}, ${categoryLabel(e.part).lowercase(AppLanguage.locale)}", color = Quiet, fontSize = 13.sp, maxLines = 1)
        }
        trailing()
    }
}

/** Exercise names; superset partners are joined with a plus. */
private fun names(rows: List<Occurrence>): String = buildString {
    val sets = Supersets(rows)
    rows.forEachIndexed { i, o -> if (i > 0) append(if (sets.linked(rows[i - 1], o)) " + " else " · "); append(o.displayName) }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable private fun WorkoutCard(w: Workout, last: Long?, modifier: Modifier, start: () -> Unit, edit: () -> Unit) {
    val name = w.name.ifBlank { uiText("Untitled workout", "Namnlöst pass") }
    Column(modifier.fillMaxWidth().clip(CardShape).background(Panel).combinedClickable(onClickLabel = uiText("Start", "Starta"), onLongClick = {}, hapticFeedbackEnabled = false) { start() }
        .semantics { contentDescription = (if (AppLanguage.swedish) "Starta ${w.name}" else "Start ${w.name}") }.padding(start = 16.dp, end = 4.dp, bottom = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name, Modifier.weight(1f).padding(top = 12.dp), fontSize = 19.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Tool(Mark.Pen, (if (AppLanguage.swedish) "Redigera $name" else "Edit $name"), Modifier.padding(top = 4.dp), tint = Quiet, action = edit)
        }
        Text(names(w.exercises).ifBlank { uiText("No exercises yet", "Inga övningar än") }, Modifier.padding(end = 12.dp), color = Quiet, fontSize = 14.sp, lineHeight = 20.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (last != null) (if (AppLanguage.swedish) "Senast ${shortDate(last)}" else "Last ${shortDate(last)}") else uiText("Not trained yet", "Aldrig tränat"), Modifier.weight(1f), color = Quiet, fontSize = 13.sp, style = Figures)
            Text((if (AppLanguage.swedish) "${w.exercises.sumOf { it.sets.size }} set" else "${w.exercises.sumOf { it.sets.size }} sets"), Modifier.padding(end = 10.dp), color = Quiet, fontSize = 13.sp, style = Figures)
            Glyph(Mark.Go, Sky, Modifier.size(18.dp))
        }
    }
}

/** One plate per session start, with a selectable local week. */
@Composable private fun WeekChart(weeks: List<Pair<LocalDate, Int>>, selected: LocalDate?, select: (LocalDate?) -> Unit) {
    val top = maxOf(4, weeks.maxOfOrNull { it.second } ?: 0)
    val total = weeks.sumOf { it.second }
    Column(Modifier.fillMaxWidth().clip(CardShape).background(Panel).padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 10.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(uiText("Last 6 weeks", "Senaste 6 veckorna"), Modifier.padding(end = 8.dp).align(Alignment.CenterVertically), fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
            Text(uiText(if (total == 1) "1 start" else "$total starts", "$total påbörjade pass"), Modifier.align(Alignment.CenterVertically), color = Quiet, fontSize = 13.sp, style = Figures)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 10.dp)) {
            val density = LocalDensity.current
            val measure = rememberTextMeasurer()
            val style = Figures.copy(fontSize = 11.sp)
            val labels = weeks.map { (date, _) -> uiText(shortDate(date), "${date.dayOfMonth}/${date.monthValue}") }
            val column = (constraints.maxWidth - with(density) { 8.dp.roundToPx() } * (weeks.size - 1)) / weeks.size
            val split = labels.any { measure.measure(it, style).size.width > column }
            val gap = if (split && measure.measure("Dec", style).size.width > column) 2.dp else 8.dp
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = Alignment.Bottom) {
                weeks.forEachIndexed { i, (monday, count) ->
                    val now = i == weeks.lastIndex
                    val starts = if (count == 1) "1 session start" else "$count session starts"
                    val label = if (!split) labels[i] else if (AppLanguage.swedish) "${monday.dayOfMonth}/\n${monday.monthValue}"
                        else "${monday.dayOfMonth}\n${monday.month.getDisplayName(java.time.format.TextStyle.SHORT, Locale.ENGLISH)}"
                    Column(Modifier.weight(1f).clip(Soft).background(if (selected == monday) Raised else Panel)
                        .selectable(selected == monday, role = Role.RadioButton, onClick = { select(monday) })
                        .semantics(mergeDescendants = true) { contentDescription = (if (AppLanguage.swedish) "Veckan som börjar ${shortDate(monday)}, $count påbörjade pass" else "Week of ${shortDate(monday)}: $starts") },
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", color = when { now -> Sky; count == 0 -> Quiet; else -> Ink }, fontSize = 14.sp, style = Figures)
                        Canvas(Modifier.padding(top = 4.dp).fillMaxWidth().height(76.dp)) {
                            val gap = 2.dp.toPx(); val inset = size.width * .14f
                            val plate = (size.height - gap * (top - 1)) / top
                            val color = if (now) Sky else Ribbon.copy(alpha = .8f)
                            drawLine(Hairline, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
                            for (n in 0 until count.coerceAtMost(top)) {
                                val y = size.height - (n + 1) * plate - n * gap
                                drawRoundRect(color, Offset(inset, y), Size(size.width - 2 * inset, plate), CornerRadius(2.dp.toPx()))
                            }
                        }
                        Text(label, Modifier.fillMaxWidth().padding(top = 4.dp), color = if (now) Sky else Quiet, style = style, textAlign = TextAlign.Center)
                    }
                }
            }
        }
        if (selected != null) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("${shortDate(selected)} – ${shortDate(selected.plusDays(6))}", Modifier.weight(1f), color = Ink, fontSize = 14.sp)
            QuietAction(uiText("All sessions", "Alla pass")) { select(null) }
        }
    }
}

/**
 * A session as a score card: one row per exercise with its best set (the medal when it holds a
 * record), and a footer with the time it took and the total weight lifted.
 */
@Composable private fun ScoreCard(s: Session, book: Book, records: Set<String>, activeTime: LongState?, zone: ZoneId, open: () -> Unit) {
    val active = s.id == book.activeId
    Column(Modifier.fillMaxWidth().clip(CardShape).background(Panel).clickable(onClickLabel = uiText("Open", "Öppna")) { open() }) {
        Column(Modifier.padding(start = 14.dp, end = 12.dp, top = 12.dp, bottom = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(s.name.ifBlank { uiText("Workout", "Träningspass") }, Modifier.weight(1f), fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val (status, on) = when { active -> uiText("In progress", "Pågår") to true; s.complete -> uiText("Completed", "Slutfört") to false; else -> uiText("Partial", "Delvis genomfört") to false }
                Text(status, Modifier.clip(Tag).background(if (on) Sky else Raised).padding(horizontal = 8.dp, vertical = 3.dp),
                    color = if (on) Night else if (s.complete) Ink else Quiet, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
            Text(date(s.started, zone), Modifier.padding(top = 2.dp, bottom = 4.dp), color = Quiet, fontSize = 12.sp, style = Figures)
            s.exercises.forEach { o ->
                val best = o.bestSet(records)
                Row(Modifier.fillMaxWidth().heightIn(min = 30.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(o.displayName.ifBlank { uiText("Exercise", "Övning") }, Modifier.weight(1f), color = if (best == null) Quiet else Ink, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (best != null && best.id in records) Medal(Modifier.padding(end = 6.dp).size(18.dp).semantics { contentDescription = uiText("Personal best", "Personbästa") })
                    if (best != null) SetFigure(best, Modifier.widthIn(max = 120.dp), color = if (best.id in records) Sky else Ink, size = 15.sp)
                    else Text("–", color = Quiet, fontSize = 15.sp, style = Figures)
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Raised.copy(alpha = .55f)).padding(horizontal = 14.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Mark.Clock, Quiet, Modifier.padding(end = 6.dp).size(15.dp))
            ScoreDuration(s, book, if (active) activeTime else null, Modifier.weight(1f))
            Glyph(Mark.Barbell, Quiet, Modifier.padding(end = 6.dp).size(17.dp))
            Text((if (AppLanguage.swedish) "${kilos(s.lifted())} lyft" else "${kilos(s.lifted())} lifted"), color = Ink, fontSize = 13.sp, style = Figures)
        }
    }
}

/** Keep second ticks out of the exercise rows and only refresh the footer on minute changes. */
@Composable private fun ScoreDuration(s: Session, book: Book, activeTime: LongState?, modifier: Modifier) {
    val minutes = if (activeTime == null) book.duration(s)?.div(60_000) else remember(s, book, activeTime) {
        derivedStateOf { book.duration(s, activeTime.longValue)?.div(60_000) }
    }.value
    Text(minutes?.let(::formatMinutes) ?: "–", modifier, color = Ink, fontSize = 13.sp, style = Figures)
}

// ---- Preparing, training and past sessions ---------------------------------------------------

@Composable private fun CopyUndo(copy: PreviousSetCopy, action: () -> Unit) {
    val old = figure(copy.original, inEditor = true).text
    Row(Modifier.fillMaxWidth().background(Raised, Soft).padding(start = 12.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(uiText("Replaced $old", "Ersatte $old"),
            Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, color = Ink, fontSize = 14.sp)
        QuietAction(uiText("Undo", "Ångra"), Modifier.semantics {
            contentDescription = uiText("Undo copy, restore ${copy.original.spoken()}", "Ångra kopiering, återställ ${copy.original.spoken()}")
        }, action = action)
    }
}

@Composable private fun WorkoutScreen(store: Store, book: Book, exports: ExportActions, selected: String, preparing: Boolean, focusNew: Boolean, focused: () -> Unit, back: () -> Unit, editTarget: MutableState<EditTarget?>,
    openExercise: (String) -> Unit, choose: (String?) -> Unit, start: (Workout) -> Unit, again: (Session) -> Unit, ended: () -> Unit, deleted: () -> Unit,
    undo: (String, () -> Unit) -> Unit) {
    val w = book.workouts.firstOrNull { it.id == selected }; val s = book.sessions.firstOrNull { it.id == selected }
    val name = if (preparing) w?.name else s?.name
    val rows = if (preparing) w?.exercises else s?.exercises
    if (name == null || rows == null) {
        Column { Tool(Mark.Back, uiText("Back", "Tillbaka"), Modifier.padding(4.dp), action = back); Text(uiText("This workout is no longer available.", "Passet finns inte längre."), Modifier.padding(16.dp), color = Quiet) }
        return
    }
    val mode = when { preparing -> Mode.Prepare; s!!.id == book.activeId -> Mode.Live; else -> Mode.Past }
    val history = remember(book, selected) { if (s == null) History(book) else History(book, s.started, s.id) }
    val records = remember(book) { book.recordSets() }
    val supersets = remember(rows) { Supersets(rows) }
    DisposableEffect(selected) { onDispose { editTarget.value = null } }
    var editing by editTarget
    // The exercise superset partners are being chosen for; the other cards show link toggles.
    var linking by remember(selected) { mutableStateOf<String?>(null) }
    val source = rows.firstOrNull { it.id == linking }
    LaunchedEffect(linking, source) { if (linking != null && source == null) linking = null }
    val focus = LocalFocusManager.current
    LaunchedEffect(editing, linking) { if (editing != null || linking != null) focus.clearFocus() }
    var menu by remember { mutableStateOf(false) }
    var requestFloat by rememberSaveable(selected) { mutableStateOf(false) }
    if (mode == Mode.Live) FloatingWorkoutRequest(store, requestFloat) { requestFloat = false }
    val haptic = LocalHapticFeedback.current
    val requester = remember { FocusRequester() }
    LaunchedEffect(focusNew) { if (focusNew) { requester.requestFocus(); focused() } }
    BackHandler(editing != null) { editing = null }
    BackHandler(linking != null) { linking = null }

    fun update(f: (Book) -> Book, adjust: Boolean) = if (adjust) store.adjust(f) else store.change(f)
    fun changeRows(adjust: Boolean = false, f: (List<Occurrence>) -> List<Occurrence>) = update({ b ->
        if (preparing) b.copy(workouts = b.workouts.map { if (it.id == selected) it.copy(exercises = f(it.exercises)) else it })
        else b.copy(sessions = b.sessions.map { if (it.id == selected) it.copy(exercises = f(it.exercises)) else it })
    }, adjust)
    fun changeOccurrence(id: String, adjust: Boolean = false, f: (Occurrence) -> Occurrence) = changeRows(adjust) { list -> list.map { if (it.id == id) f(it) else it } }
    fun rename(v: String) = store.change { b -> if (preparing) b.copy(workouts = b.workouts.map { if (it.id == selected) it.copy(name = v) else it }) else b.session(b.sessions.first { it.id == selected }.copy(name = v)) }

    val editor = SetEditor(store, selected, rows, history, editTarget, focus, haptic, ::changeOccurrence)
    // Keep recovery with its row, independent of the global removal Undo and lazy item lifetime.
    val copies = remember(selected, mode) { mutableStateMapOf<String, PreviousSetCopy>() }
    val accessibility = LocalAccessibilityManager.current
    for (copy in copies.values) key(copy) {
        val current = rows.any(copy::available)
        LaunchedEffect(current) {
            if (current) delay(accessibility?.calculateRecommendedTimeoutMillis(
                10_000L, containsText = true, containsControls = true) ?: 10_000L)
            copies.remove(copy.setId)
        }
    }
    fun addSet(o: Occurrence) {
        val added = o.addSet().sets.last()
        changeOccurrence(o.id) { it.copy(sets = it.sets + added) }
        editing = EditTarget(added.id, Field.Weight, emptySet())
        if (added.weight.isBlank()) { val v = editor.startValue(o.copy(sets = o.sets + added), o.sets.size, Field.Weight); changeOccurrence(o.id) { it.withValue(added.id, Field.Weight, v, emptySet(), manual = false) } }
    }
    fun removeSet(o: Occurrence, r: SetRow, at: Int) {
        editing = null
        changeOccurrence(o.id) { it.copy(sets = it.sets.filterNot { x -> x.id == r.id }) }
        undo(uiText("Set removed", "Setet har tagits bort")) { changeOccurrence(o.id) { it.copy(sets = it.sets.toMutableList().apply { add(at.coerceAtMost(size), r) }) } }
    }
    fun removeExercise(o: Occurrence, at: Int) {
        if (o.sets.any { it.id == editing?.setId }) editing = null
        changeRows { list -> list.filterNot { it.id == o.id } }
        undo((if (AppLanguage.swedish) "${o.displayName} har tagits bort" else "${o.displayName} removed")) { changeRows { list -> list.toMutableList().apply { add(at.coerceAtMost(size), o) } } }
    }
    fun toggleLink(target: Occurrence) {
        val from = source ?: return
        changeRows { list -> if (from.group != null && target.group == from.group) list.unlinked(target.id) else list.linked(from.id, target.id) }
    }
    fun delete() {
        menu = false
        val deletedAt = System.currentTimeMillis()
        store.change { if (preparing) it.copy(workouts = it.workouts.filterNot { x -> x.id == selected }) else it.copy(sessions = it.sessions.filterNot { x -> x.id == selected }, activeId = it.activeId.takeUnless { a -> a == selected }) }
        deleted()
        undo(when (mode) { Mode.Prepare -> uiText("Workout deleted", "Passet har tagits bort"); Mode.Live -> uiText("Session cancelled", "Passet har avbrutits"); Mode.Past -> uiText("Session deleted", "Passet har tagits bort") }) {
            store.change { if (preparing) it.copy(workouts = it.workouts + w!!) else it.restoreSession(s!!, book, deletedAt) }
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool(Mark.Back, uiText("Back", "Tillbaka"), action = back)
            TitleField(name, ::rename, uiText("Workout name", "Passets namn"), Modifier.weight(1f).focusRequester(requester))
            if (mode == Mode.Live && book.rest) s?.lastCompleted?.let { RestChip(it, Modifier.padding(start = 6.dp)) }
            Box {
                Tool(Mark.Plate, uiText("Workout settings", "Passinställningar"), tint = Quiet) { menu = true }
                DropdownMenu(menu, { menu = false }, shape = Soft, containerColor = Raised) {
                    MenuItem(if (exports.busy) uiText("Export in progress…", "Exporterar…") else uiText("Print-friendly PDF", "Utskriftsvänlig PDF"), enabled = !exports.busy) {
                        menu = false
                        exports.save(if (preparing) workoutExport(w!!) else sessionExport(book, s!!))
                    }
                    if (mode == Mode.Live && rows.any { it.nextSet >= 0 }) {
                        MenuItem(uiText("Float workout", "Flytande pass")) {
                            menu = false
                            focus.clearFocus()
                            editing = null
                            linking = null
                            requestFloat = true
                        }
                    }
                    if (mode == Mode.Live) MenuItem(uiText("Rest timer", "Vilotimer"), trailing = {
                        Switch(book.rest, { store.change { b -> b.copy(rest = !b.rest) } }, colors = SwitchDefaults.colors(checkedTrackColor = Sky, checkedThumbColor = Night))
                    }) { store.change { b -> b.copy(rest = !b.rest) } }
                    MenuItem(when (mode) { Mode.Prepare -> uiText("Delete workout", "Ta bort pass"); Mode.Live -> uiText("Cancel session", "Avbryt pass"); Mode.Past -> uiText("Delete session", "Ta bort pass") }, danger = true, onClick = ::delete)
                }
            }
        }
        // The dashboard strip under the title: shift lights while training, the date afterwards.
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 6.dp)) {
            if (s != null) {
                val done = s.exercises.sumOf { it.sets.count { r -> r.done } }; val total = s.exercises.sumOf { it.sets.size }
                if (mode == Mode.Live) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RevLights(s.exercises.map { o -> o.sets.map { it.done } }, Modifier.weight(1f).semantics { contentDescription = (if (AppLanguage.swedish) "$done av $total set klara" else "$done of $total sets done") })
                        Text("$done/$total", Modifier.padding(start = 10.dp), color = Sky, fontSize = 14.sp, style = Figures)
                    }
                    Text(date(s.started), Modifier.padding(top = 4.dp), color = Quiet, fontSize = 12.sp, style = Figures)
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(date(s.started), Modifier.weight(1f), color = Quiet, fontSize = 13.sp, style = Figures)
                        Text(if (s.complete) uiText("Completed", "Slutfört") else uiText("Partial", "Delvis genomfört"), color = if (s.complete) Ink else Quiet, fontSize = 13.sp)
                    }
                    HudRule(Modifier.padding(top = 6.dp))
                }
            } else HudRule()
        }
        if (source != null) {
            val color = linkColor(supersets.index(source) ?: supersets.count)
            Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp).padding(bottom = 6.dp).clip(Soft).background(Raised).padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Mark.Link, color, Modifier.padding(end = 10.dp).size(20.dp))
                Text(uiText("Tap the link icon to pair with ${source.displayName}", "Tryck på länkikonen för att para ihop med ${source.displayName}"), Modifier.weight(1f), color = Ink, fontSize = 14.sp, lineHeight = 18.sp)
                QuietAction(uiText("Done", "Klar")) { linking = null }
            }
        }
        val list = savedList("session-$selected")
        val reorder = rememberReorder(list, rows.map { it.id }) { from, to -> changeRows { it.toMutableList().apply { add(to, removeAt(from)) } } }
        val picked = pickedFeedback()
        LazyColumn(Modifier.fillMaxSize().reorderable(reorder, enabled = editing == null && linking == null, picked = picked), state = list,
            contentPadding = PaddingValues(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (rows.isEmpty()) item(key = "empty") { Text(uiText("Add your first exercise.", "Lägg till din första övning."), Modifier.padding(12.dp), color = Quiet, fontSize = 15.sp) }
            itemsIndexed(rows, key = { _, o -> o.id }) { index, o ->
                val index0 = supersets.index(o)
                val link = Link(supersets.tag(o), index0?.let(::linkColor), supersets.linked(rows.getOrNull(index - 1), o), supersets.linked(o, rows.getOrNull(index + 1)))
                val linkState = source?.let { from ->
                    Linking(source = from.id == o.id, joined = from.group != null && from.group == o.group, color = linkColor(supersets.index(from) ?: supersets.count), sourceName = from.displayName)
                }
                ExerciseCard(o, rows.ordinal(o), mode, book, history, editing, records, link, linkState, canLink = rows.size >= 2,
                    partnerNames = if (index0 == null) emptyList() else rows.filter { it.group == o.group && it.id != o.id }.map { it.displayName },
                    modifier = Modifier.reorderItem(reorder, o.id, o.displayName),
                    open = { openExercise(o.exerciseId) }, replace = { editing = null; choose(o.id) }, remove = { removeExercise(o, index) },
                    startLink = { editing = null; linking = o.id }, leaveLink = { changeRows { it.unlinked(o.id) } }, toggleLink = { toggleLink(o) }, endLink = { linking = null },
                    changeComment = { text -> changeOccurrence(o.id, adjust = true) { it.copy(comment = text) } },
                    adjust = { row, field -> editor.openEditor(o, row, field) }, value = { row, field, v -> editor.setValue(o, row, field, v) }, close = { editing = null },
                    useLast = { row, last ->
                        editor.useLast(o, row, last, historical = mode == Mode.Past)?.let { copies[it.setId] = it }
                    },
                    copyUndo = { row ->
                        copies[row.id]?.takeIf { it.available(o) }?.let { copy ->
                            CopyUndo(copy) {
                                copies.remove(copy.setId)
                                changeOccurrence(copy.occurrenceId, f = copy::restore)
                            }
                        }
                    },
                    toggle = { r -> editor.toggle(o, r) }, addSet = { addSet(o) }, removeSet = { r, at -> removeSet(o, r, at) })
            }
            item(key = "add") { AddAction(uiText("Add exercise", "Lägg till övning"), Mark.Dumbbell) { editing = null; linking = null; choose(null) } }
            item(key = "primary") {
                Column(Modifier.padding(top = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (mode) {
                        Mode.Prepare -> {
                            val ready = rows.isNotEmpty() && name.isNotBlank()
                            PrimaryBar(uiText("Start workout", "Starta pass"), enabled = ready) { start(w!!) }
                            if (!ready) Text(uiText("A name and an exercise are needed to start.", "Ange ett namn och lägg till en övning för att starta."), Modifier.padding(top = 8.dp, start = 4.dp), color = Quiet, fontSize = 14.sp)
                        }
                        Mode.Live -> {
                            PrimaryBar(if (s!!.complete) uiText("Finish workout", "Slutför pass") else uiText("End & keep partial", "Avsluta och spara det du gjort")) { editing = null; store.change { it.ended() }; ended() }
                            QuietAction(uiText("Cancel session", "Avbryt pass"), Modifier.padding(top = 6.dp), color = Danger, action = ::delete)
                        }
                        Mode.Past -> PrimaryBar(uiText("Train again", "Träna igen")) { again(s!!) }
                    }
                }
            }
        }
    }
}

// ---- Catalogue -------------------------------------------------------------------------------

/**
 * Adding stays open for consecutive toggles; each exercise can be selected once.
 * Replacing takes one eligible pick and returns. Uses the same order as the Exercises tab.
 */
@Composable private fun Chooser(book: Book, rows: List<Occurrence>, target: Occurrence?, query: String, setQuery: (String) -> Unit, sort: Sort, setSort: (Sort) -> Unit,
                                done: () -> Unit, pick: (Exercise) -> Unit, custom: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Tool(Mark.Back, uiText("Back", "Tillbaka"), action = done)
            if (target == null) Text(uiText("Add exercise", "Lägg till övning"), Modifier.weight(1f), fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            else ReplacementTitle(target.displayName, Modifier.weight(1f))
            if (target == null) QuietAction(uiText("Done", "Klar"), action = done)
        }
        SearchField(query, setQuery, uiText("Find or create an exercise", "Sök eller skapa en övning"), Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        SortPills(sort, setSort, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 4.dp))
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp)) {
            exerciseItems(book.exercises.filter { e -> e.displayName.contains(query, true) && (target == null || e.id == target.exerciseId || rows.none { it.exerciseId == e.id }) }.ordered(sort), sort) { e ->
                val picked = rows.any { it.exerciseId == e.id }
                ExerciseRow(e, sort, modifier = if (target == null) Modifier.semantics {
                    role = Role.Checkbox
                    toggleableState = if (picked) ToggleableState.On else ToggleableState.Off
                } else Modifier, label = if (target != null) (if (AppLanguage.swedish) "Byt till ${e.displayName}" else "Replace with ${e.displayName}") else if (picked) (if (AppLanguage.swedish) "Ta bort ${e.displayName}" else "Remove ${e.displayName}") else (if (AppLanguage.swedish) "Lägg till ${e.displayName}" else "Add ${e.displayName}"), trailing = {
                    if (target?.exerciseId == e.id) Text(uiText("Current", "Nuvarande"), color = Quiet, fontSize = 14.sp)
                    else if (target == null && picked) Glyph(Mark.Check, Sky, Modifier.padding(horizontal = 12.dp).size(22.dp))
                }) { pick(e) }
            }
            item(key = "custom") { AddAction(uiText("Custom exercise", "Egen övning"), Mark.Plus, Modifier.padding(top = 8.dp), description = uiText("Create exercise", "Skapa övning"), action = custom) }
        }
    }
}

@Composable private fun ReplacementTitle(name: String, modifier: Modifier) {
    val title = uiText("Replace $name", "Byt ut $name")
    var clipped by remember(title) { mutableStateOf(false) }
    var reveal by remember(title) { mutableStateOf(false) }
    LaunchedEffect(reveal) { if (reveal) { delay(3000); reveal = false } }
    BoxWithConstraints(modifier.heightIn(min = 48.dp).then(if (clipped) Modifier.clickable(
        onClickLabel = uiText("Show full name", "Visa hela namnet")) { reveal = !reveal } else Modifier),
        contentAlignment = Alignment.CenterStart) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            onTextLayout = { clipped = it.hasVisualOverflow })
        if (reveal && clipped) Popup(alignment = Alignment.TopStart, onDismissRequest = { reveal = false }) {
            Text(name, Modifier.widthIn(max = maxWidth).background(Raised, Soft).clickable { reveal = false }.padding(horizontal = 14.dp, vertical = 9.dp),
                color = Ink, fontSize = 16.sp)
        }
    }
}
