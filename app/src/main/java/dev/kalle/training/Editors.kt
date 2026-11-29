package dev.kalle.training
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp

@Composable fun ExerciseCard(o:Occurrence,preparing:Boolean,index:Int,count:Int,open:()->Unit,move:(Int)->Unit,remove:()->Unit,edit:(Occurrence)->Unit,toggle:(SetRow)->Unit,removedSet:(SetRow,Int)->Unit){
 var menu by remember{mutableStateOf(false)}
 var focusSet by remember{mutableStateOf<String?>(null)}
 Surface(color=Panel,shape=RoundedCornerShape(6.dp)){Column(Modifier.fillMaxWidth().padding(12.dp)){
 Row(verticalAlignment=Alignment.CenterVertically){Column(Modifier.weight(1f).clickable(onClick=open).padding(vertical=6.dp)){Text(o.name,style=MaterialTheme.typography.titleLarge);Text(o.equipment,color=Quiet,style=MaterialTheme.typography.bodyMedium)};Box{TextButton(onClick={menu=true},modifier=Modifier.semantics{contentDescription="Options for ${o.name}"}){Text("•••")};DropdownMenu(menu,{menu=false}){if(index>0)DropdownMenuItem(text={Text("Move up")},onClick={menu=false;move(-1)});if(index<count-1)DropdownMenuItem(text={Text("Move down")},onClick={menu=false;move(1)});DropdownMenuItem(text={Text("Remove exercise")},onClick={menu=false;remove()})}}}
 Row(Modifier.fillMaxWidth().padding(vertical=6.dp)){Text("Last",Modifier.width(58.dp),color=Quiet,fontSize=12.sp);Text("kg",Modifier.weight(1f),color=Quiet);Text("reps",Modifier.weight(.85f),color=Quiet);Spacer(Modifier.width(if(preparing)10.dp else 56.dp))}
 o.sets.forEachIndexed{at,r->key(r.id){SetLine(r,preparing,{next->edit(o.copy(sets=o.sets.map{if(it.id==r.id)next else it}))},{toggle(r)},{removedSet(r,at)},focusSet==r.id,{focusSet=null})}}
 TextButton(onClick={val next=o.addSet();focusSet=next.sets.last().id;edit(next)},modifier=Modifier.fillMaxWidth()){Text("+ Set")}
 }}
}
@Composable fun SetLine(r:SetRow,preparing:Boolean,edit:(SetRow)->Unit,toggle:()->Unit,remove:()->Unit,focusNew:Boolean=false,focused:()->Unit={}){
 var menu by remember{mutableStateOf(false)};val focus=LocalFocusManager.current
 val requester=remember{FocusRequester()};val reveal=remember{BringIntoViewRequester()};var attempted by remember{mutableStateOf(false)}
 LaunchedEffect(focusNew){if(focusNew){requester.requestFocus();reveal.bringIntoView();focused()}}
 Column(Modifier.padding(vertical=4.dp)){
 Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(6.dp)){
 Box(Modifier.width(52.dp)){TextButton(onClick={menu=true},contentPadding=PaddingValues(0.dp),modifier=Modifier.semantics{contentDescription="Previous ${r.previous.ifBlank{"not recorded"}}; set options"}){Text(r.previous.replace(" kg × "," kg\n× ").ifBlank{"—"},fontSize=11.sp,color=Quiet,fontFamily=Mono,textAlign=TextAlign.Center)};DropdownMenu(menu,{menu=false}){if(r.previous.isNotEmpty())DropdownMenuItem(text={Text("Previous: ${r.previous}")},onClick={menu=false});DropdownMenuItem(text={Text("Remove set")},onClick={menu=false;remove()})}}
 OutlinedTextField(r.weight,{edit(r.copy(weight=it))},Modifier.weight(1f).focusRequester(requester).bringIntoViewRequester(reveal).semantics{contentDescription="Weight in kg"},singleLine=true,textStyle=MaterialTheme.typography.bodyLarge.copy(fontFamily=Mono,fontSize=19.sp),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal,imeAction=ImeAction.Next),isError=r.weight.isNotEmpty()&&r.load()==null)
 OutlinedTextField(r.reps,{edit(r.copy(reps=it))},Modifier.weight(.85f).semantics{contentDescription="Repetitions"},singleLine=true,textStyle=MaterialTheme.typography.bodyLarge.copy(fontFamily=Mono,fontSize=19.sp),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number,imeAction=ImeAction.Done),keyboardActions=KeyboardActions(onDone={focus.clearFocus()}),isError=r.reps.isNotEmpty()&&r.count()==null)
 if(!preparing)Checkbox(r.done,{attempted=true;toggle()},Modifier.size(56.dp).semantics{contentDescription="Complete set ${r.summary()}"})else Spacer(Modifier.width(10.dp))
 }
 if(attempted&&!r.valid())Text("Enter 0–10000 kg and 1–10000 reps to complete this set.",color=MaterialTheme.colorScheme.error,fontSize=12.sp)
 }
}
@Composable fun ExercisePage(book:Book,exercise:String,focusNew:Boolean,focused:()->Unit,edit:(Exercise)->Unit,open:(Session)->Unit){
 val e=book.exercises.firstOrNull{it.id==exercise};val historic=book.sessions.flatMap{it.exercises}.firstOrNull{it.exerciseId==exercise};val best=book.bests(exercise)
 Column(Modifier.verticalScroll(savedScroll("exercise-$exercise")).padding(horizontal=16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
 val requester=remember{FocusRequester()};LaunchedEffect(focusNew){if(focusNew){requester.requestFocus();focused()}}
 if(e!=null){TextField(e.name,{edit(e.copy(name=it))},Modifier.fillMaxWidth().focusRequester(requester),placeholder={Text("Exercise name")},colors=TextFieldDefaults.colors(focusedContainerColor=Panel,unfocusedContainerColor=Panel),textStyle=MaterialTheme.typography.headlineLarge);Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){equipment.forEach{tag->FilterChip(selected=e.equipment==tag,onClick={edit(e.copy(equipment=tag))},label={Text(tag)})}}}else Text(historic?.name?:"Exercise",style=MaterialTheme.typography.headlineLarge)
 Text("Personal bests",style=MaterialTheme.typography.titleLarge)
 listOf("Heaviest" to best.heaviest,"Set volume" to best.volume,"Estimated 1RM" to best.estimate).forEachIndexed{index,(label,record)->Column(Modifier.fillMaxWidth().background(Panel,RoundedCornerShape(4.dp)).padding(12.dp)){Text(label,color=Quiet);Text(if(record==null)"No completed sets"else when(index){1->"${number(record.set.load()!!*record.set.count()!!)} kg·reps";2->"${number(record.set.estimate())} kg";else->record.set.summary()},fontFamily=Mono,fontSize=22.sp);record?.let{Text("${it.set.summary()} · ${date(it.session.started)}",color=Quiet)}}}
 Text("Epley estimate: kg × (1 + reps ÷ 30). A single rep uses its actual load.",color=Quiet,style=MaterialTheme.typography.bodyMedium)
 Text("Set history",style=MaterialTheme.typography.titleLarge)
 if(book.records(exercise).isEmpty())Text("Complete a valid set to record it here.",color=Quiet)
 book.records(exercise).groupBy{it.session.id}.forEach{(_,records)->val s=records.first().session;Column(Modifier.fillMaxWidth().clickable{open(s)}.padding(vertical=8.dp)){Text(date(s.started));Text(s.name,color=Quiet);Text(records.joinToString(" · "){it.set.summary()},fontFamily=Mono);HorizontalDivider(Modifier.padding(top=12.dp))}}
 Spacer(Modifier.height(20.dp))
 }
}

