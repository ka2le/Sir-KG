package dev.kalle.training

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
fun date(t: Long) = Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM yyyy · HH:mm",Locale.UK))
fun number(d: Double) = String.format(Locale.UK,"%.1f",d).removeSuffix(".0")
@Composable fun TrainingApp(store: Store) {
 val context=LocalContext.current;val prefs=remember{context.getSharedPreferences("view",0)}
 var screen by rememberSaveable{mutableStateOf(prefs.getString("screen","home")!!)}
 var tab by rememberSaveable{mutableStateOf(prefs.getString("tab","Workouts")!!)}
 var selected by rememberSaveable{mutableStateOf(prefs.getString("selected","")!!)}
 var exercise by rememberSaveable{mutableStateOf(prefs.getString("exercise","")!!)}
 var origin by rememberSaveable{mutableStateOf(prefs.getString("origin","home")!!)}
 var chooseOrigin by rememberSaveable{mutableStateOf(prefs.getString("chooseOrigin","workout")!!)}
 var query by rememberSaveable{mutableStateOf(prefs.getString("query","")!!)}
 var chooseQuery by rememberSaveable{mutableStateOf("")}
 var focusNew by remember{mutableStateOf(false)}
 var pending by remember{mutableStateOf<(() -> Unit)?>(null)}
 val book=store.book;val snack=remember{SnackbarHostState()};val scope=rememberCoroutineScope()
 val workoutList=savedList("workouts");val exerciseList=savedList("exercises");val historyList=savedList("history")
 SideEffect{prefs.edit().putString("screen",screen).putString("tab",tab).putString("selected",selected).putString("exercise",exercise).putString("origin",origin).putString("chooseOrigin",chooseOrigin).putString("query",query).apply()}
 fun back(){screen=when(screen){"exercise"->origin;"choose"->chooseOrigin;else->"home"}}
 fun undo(message:String,action:()->Unit){scope.launch{snack.currentSnackbarData?.dismiss();if(snack.showSnackbar(message,"Undo",duration=SnackbarDuration.Long)==SnackbarResult.ActionPerformed)action()}}
 fun launch(action:()->Unit){if(book.activeId!=null)pending=action else action()}
 fun start(w:Workout){launch{store.change{it.started(w)};store.book.activeId?.let{selected=it;screen="session"}}}
 fun again(s:Session){launch{store.change{it.again(s)};store.book.activeId?.let{selected=it;screen="session"}}}
 BackHandler(screen!="home"){back()}
 Surface(Modifier.fillMaxSize(),color=Night){Scaffold(containerColor=Night,snackbarHost={SnackbarHost(snack)},bottomBar={if(screen=="home")NavigationBar(containerColor=Panel){listOf("Workouts","Exercises","History").forEach{name->NavigationBarItem(selected=tab==name,onClick={tab=name},icon={},label={Text(name)})}}}){padding->
 Column(Modifier.fillMaxSize().padding(padding).safeDrawingPadding().imePadding()){
 store.error?.let{Text(it,Modifier.padding(12.dp),color=MaterialTheme.colorScheme.error);TextButton(onClick=store::retry){Text("Retry opening training")}}
 if(screen!="home")Row(verticalAlignment=Alignment.CenterVertically){TextButton(onClick=::back){Text("‹ Back")};Text(when(screen){"session"->if(selected==book.activeId)"Training"else"History";"workout"->"Prepare workout";"choose"->"Add exercise";else->"Exercise"},modifier=Modifier.weight(1f),style=MaterialTheme.typography.titleLarge);if(screen=="choose")TextButton(onClick={screen=chooseOrigin}){Text("Done")}}
 when(screen){
 "home"->{
 Row(Modifier.fillMaxWidth().padding(start=18.dp,end=8.dp,top=8.dp),verticalAlignment=Alignment.CenterVertically){Text(tab,Modifier.weight(1f),style=MaterialTheme.typography.headlineLarge);if(tab=="Workouts")TextButton(onClick={val w=Workout();store.change{it.copy(workouts=it.workouts+w)};selected=w.id;screen="workout";focusNew=true}){Text("+ Workout")};if(tab=="Exercises")TextButton(onClick={val e=Exercise();store.change{it.copy(exercises=it.exercises+e)};exercise=e.id;origin="home";screen="exercise";focusNew=true}){Text("+ Exercise")}}
 if(tab=="Exercises")OutlinedTextField(query,{query=it},Modifier.fillMaxWidth().padding(16.dp),placeholder={Text("Find an exercise")},singleLine=true)
 LazyColumn(state=when(tab){"Workouts"->workoutList;"Exercises"->exerciseList;else->historyList},contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
 if(tab=="Workouts"){
 book.sessions.firstOrNull{it.id==book.activeId}?.let{s->item(key="active"){Surface(color=Panel,shape=RoundedCornerShape(6.dp)){Column(Modifier.fillMaxWidth().padding(16.dp)){Text(s.name.ifBlank{"Workout"},style=MaterialTheme.typography.titleLarge);Text("${s.exercises.sumOf{it.sets.count{r->r.done}}} sets completed · in progress",color=Quiet);Button(onClick={selected=s.id;screen="session"},modifier=Modifier.fillMaxWidth().padding(top=8.dp)){Text("Continue workout")}}}}}
 if(book.workouts.isEmpty())item{Text("Prepare a workout with exercises and sets. Tap it here to start.",color=Quiet)}
 items(book.workouts,key={it.id}){w->Surface(color=Panel,shape=RoundedCornerShape(6.dp)){Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable{start(w)}.semantics{contentDescription="Start ${w.name}"}.padding(16.dp)){Text(w.name.ifBlank{"Untitled workout"},style=MaterialTheme.typography.titleLarge);Text(w.exercises.joinToString(" · "){it.name}.ifBlank{"Add exercises"},color=Quiet,modifier=Modifier.padding(top=5.dp))};TextButton(onClick={selected=w.id;screen="workout"}){Text("Edit")}}}}
 }
 if(tab=="Exercises")items(book.exercises.filter{it.name.contains(query,true)},key={it.id}){e->Column(Modifier.fillMaxWidth().clickable{exercise=e.id;origin="home";screen="exercise"}.padding(vertical=12.dp)){Text(e.name.ifBlank{"New exercise"},style=MaterialTheme.typography.titleLarge);Text(e.equipment,color=Quiet);HorizontalDivider(Modifier.padding(top=12.dp))}}
 if(tab=="History"){if(book.sessions.isEmpty())item{Text("Your training sessions will appear here.",color=Quiet)};items(book.sessions.sortedByDescending{it.started},key={it.id}){s->Column(Modifier.fillMaxWidth().clickable{selected=s.id;screen="session"}.padding(vertical=10.dp)){Text(s.name.ifBlank{"Workout"},style=MaterialTheme.typography.titleLarge);Text(date(s.started),color=Quiet);Text(if(s.id==book.activeId)"In progress"else if(s.complete)"Completed"else"Partial",color=Mint);Text(s.exercises.joinToString(" · "){it.name},color=Quiet);HorizontalDivider(Modifier.padding(top=12.dp))}}}
 }
 }
 "workout","session"->{
 val preparing=screen=="workout";val w=book.workouts.firstOrNull{it.id==selected};val s=book.sessions.firstOrNull{it.id==selected}
 val name=if(preparing)w?.name else s?.name;val rows=if(preparing)w?.exercises else s?.exercises
 if(name==null||rows==null){Text("This workout is no longer available.",Modifier.padding(16.dp))}else{
 fun changeRows(next:List<Occurrence>){store.change{b->if(preparing)b.copy(workouts=b.workouts.map{if(it.id==selected)it.copy(exercises=next)else it})else b.session(b.sessions.first{it.id==selected}.copy(exercises=next))}}
 Column(Modifier.weight(1f).verticalScroll(savedScroll("session-$selected")).padding(horizontal=12.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 val requester=remember{FocusRequester()};LaunchedEffect(focusNew){if(focusNew){requester.requestFocus();focusNew=false}}
 TextField(name,{v->store.change{b->if(preparing)b.copy(workouts=b.workouts.map{if(it.id==selected)it.copy(name=v)else it})else b.session(b.sessions.first{it.id==selected}.copy(name=v))}},Modifier.fillMaxWidth().focusRequester(requester),placeholder={Text("Workout name")},colors=TextFieldDefaults.colors(focusedContainerColor=Panel,unfocusedContainerColor=Panel),textStyle=MaterialTheme.typography.headlineLarge,singleLine=true)
 if(s!=null){Text(date(s.started),color=Quiet);if(s.id==book.activeId)Rest(s,book.rest){store.change{it.copy(rest=!it.rest)}}else Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(if(s.complete)"Completed session"else"Partial session",color=Quiet);Button(onClick={again(s)}){Text("Train again")}}}
 if(rows.isEmpty())Text("Add your first exercise below.",color=Quiet,modifier=Modifier.padding(12.dp))
 rows.forEachIndexed{index,o->key(o.id){ExerciseCard(o,preparing,index,rows.size,open={exercise=o.exerciseId;origin=screen;screen="exercise"},move={delta->changeRows(rows.toMutableList().apply{add(index+delta,removeAt(index))})},remove={changeRows(rows.filterNot{it.id==o.id});undo("${o.name} removed"){val current=if(preparing)store.book.workouts.first{it.id==selected}.exercises else store.book.sessions.first{it.id==selected}.exercises;changeRows(current.toMutableList().apply{add(index.coerceAtMost(size),o)})}},edit={next->changeRows(rows.map{if(it.id==o.id)next else it})},toggle={r->
 if(r.valid()||r.done){val before=book.bests(o.exerciseId);store.change{b->val current=b.sessions.first{it.id==selected};b.session(current.copy(exercises=current.exercises.map{if(it.id==o.id)it.copy(sets=it.sets.map{row->if(row.id==r.id)row.copy(done=!row.done)else row})else it},lastCompleted=if(!r.done&&b.activeId==selected)System.currentTimeMillis()else current.lastCompleted))};val after=store.book.bests(o.exerciseId);if(!r.done){val wins=buildList{if(after.heaviest?.set?.id==r.id&&before.heaviest?.set?.id!=r.id)add("heaviest");if(after.volume?.set?.id==r.id&&before.volume?.set?.id!=r.id)add("set volume");if(after.estimate?.set?.id==r.id&&before.estimate?.set?.id!=r.id)add("estimated 1RM")};if(wins.isNotEmpty())scope.launch{snack.showSnackbar("${o.name} · new ${wins.joinToString()} PB")}}}
 },removedSet={r,at->val current=rows.map{if(it.id==o.id)it.copy(sets=it.sets.filterNot{s->s.id==r.id})else it};changeRows(current);undo("Set removed"){val latest=if(preparing)store.book.workouts.first{it.id==selected}.exercises else store.book.sessions.first{it.id==selected}.exercises;changeRows(latest.map{if(it.id==o.id)it.copy(sets=it.sets.toMutableList().apply{add(at.coerceAtMost(size),r)})else it})}})}}
 OutlinedButton(onClick={chooseOrigin=screen;screen="choose"},modifier=Modifier.fillMaxWidth()){Text("+ Exercise")}
 if(preparing){Button(onClick={start(w!!)},enabled=rows.isNotEmpty()&&name.isNotBlank(),modifier=Modifier.fillMaxWidth()){Text("Start workout")};if(rows.isEmpty()||name.isBlank())Text("A name and an exercise are needed to start.",color=Quiet)}
 if(s!=null&&s.id==book.activeId)Button(onClick={store.change{it.ended()};screen="home";tab="History"},modifier=Modifier.fillMaxWidth()){Text(if(s.complete)"Finish workout"else"End & keep partial")}
 TextButton(onClick={store.change{if(preparing)it.copy(workouts=it.workouts.filterNot{w->w.id==selected})else it.copy(sessions=it.sessions.filterNot{s->s.id==selected},activeId=it.activeId.takeUnless{a->a==selected})};screen="home";undo(if(preparing)"Workout deleted"else"Session deleted"){store.change{if(w!=null)it.copy(workouts=it.workouts+w)else it.copy(sessions=it.sessions+s!!,activeId=book.activeId)}}}){Text(if(preparing)"Delete workout"else"Delete session",color=MaterialTheme.colorScheme.error)}
 Spacer(Modifier.height(16.dp))
 }
 }
 }
 "choose"->{OutlinedTextField(chooseQuery,{chooseQuery=it},Modifier.fillMaxWidth().padding(12.dp),placeholder={Text("Find or create an exercise")},singleLine=true);LazyColumn(contentPadding=PaddingValues(12.dp)){
 items(book.exercises.filter{it.name.contains(chooseQuery,true)},key={it.id}){e->TextButton(onClick={val o=book.newOccurrence(e);store.change{b->if(chooseOrigin=="workout")b.copy(workouts=b.workouts.map{if(it.id==selected)it.copy(exercises=it.exercises+o)else it})else b.session(b.sessions.first{it.id==selected}.let{it.copy(exercises=it.exercises+o)})};scope.launch{snack.currentSnackbarData?.dismiss();snack.showSnackbar("${e.name} added")}},modifier=Modifier.fillMaxWidth().heightIn(min=64.dp)){Column(Modifier.fillMaxWidth()){Text(e.name,style=MaterialTheme.typography.titleLarge);Text(e.equipment,color=Quiet)}}}
 item{TextButton(onClick={val e=Exercise(name=chooseQuery);store.change{it.copy(exercises=it.exercises+e)};exercise=e.id;origin="choose";screen="exercise";focusNew=true},modifier=Modifier.fillMaxWidth()){Text("+ Custom exercise")}}
 }}
 "exercise"->ExercisePage(book,exercise,focusNew,{focusNew=false},{e->store.change{it.copy(exercises=it.exercises.map{old->if(old.id==e.id)e else old})}},{s->selected=s.id;screen="session"})
 }
 }
 }}
 pending?.let{action->AlertDialog(onDismissRequest={pending=null},title={Text("A workout is in progress")},text={Text("Keep its progress in History before starting another workout.")},confirmButton={TextButton(onClick={store.change{it.ended()};pending=null;action()}){Text("Keep partial & start")}},dismissButton={TextButton(onClick={pending=null;selected=book.activeId!!;screen="session"}){Text("Continue current")}})}
}
@Composable fun Rest(s:Session,enabled:Boolean,toggle:()->Unit){var now by remember{mutableLongStateOf(System.currentTimeMillis())};LaunchedEffect(enabled,s.lastCompleted){while(enabled){now=System.currentTimeMillis();delay(1000)}};Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){Text(if(!enabled)"Rest timer off"else s.lastCompleted?.let{val sec=((now-it)/1000).coerceAtLeast(0);"Rest ${sec/60}:${(sec%60).toString().padStart(2,'0')}"}?:"Rest starts after a set",modifier=Modifier.weight(1f),fontFamily=Mono,color=Mint);Switch(enabled,{toggle()},Modifier.semantics{contentDescription="Rest timer"})}}

