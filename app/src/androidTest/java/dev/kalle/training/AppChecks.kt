package dev.kalle.training
import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo as Node
import java.io.File
class AppChecks:Instrumentation(){
 private var passed=0
 private var mode=""
 override fun onCreate(arguments:Bundle?){mode=arguments?.getString("mode")?:"";super.onCreate(arguments);start()}
 override fun onStart(){try{if(mode=="cleanup")cleanupChecks()else if(mode=="compact")compactChecks()else checks();finish(Activity.RESULT_OK,Bundle().apply{putString("stream","\n$passed native checks passed.\n")})}catch(e:Throwable){capture("failure");finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",e.stackTraceToString())})}}
 private fun check(label:String,value:Boolean){require(value){label};passed++;sendStatus(0,Bundle().apply{putString("stream","PASS $label\n")})}
 private fun await(label:String,f:()->Boolean){val until=SystemClock.uptimeMillis()+15000;while(SystemClock.uptimeMillis()<until){if(f())return;SystemClock.sleep(120)};error("Timed out: $label")}
 private fun find(text:String):Node?{if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.clearCache();fun walk(n:Node?):Node?{if(n==null)return null;if(n.text?.toString()==text||n.contentDescription?.toString()==text)return n;for(i in 0 until n.childCount)walk(n.getChild(i))?.let{return it};return null};return walk(uiAutomation.rootInActiveWindow)}
 private fun tap(text:String){await(text){find(text)!=null};var n=find(text);while(n!=null&&!n.isClickable)n=n.parent;require(n?.performAction(Node.ACTION_CLICK)==true){"Cannot tap $text"};waitForIdleSync();SystemClock.sleep(200)}
 private fun shell(s:String){uiAutomation.executeShellCommand(s).use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()}}
 private fun input(label:String,value:String){tap(label);var n=find(label);while(n!=null&&!n.isEditable)n=n.parent;require(n?.performAction(Node.ACTION_SET_TEXT,Bundle().apply{putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)})==true);waitForIdleSync();SystemClock.sleep(200)}
 private fun capture(name:String){SystemClock.sleep(300);uiAutomation.takeScreenshot()?.let{b->val dir=File(targetContext.filesDir,"checks").apply{mkdirs()};File(dir,"$name.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}}
 private fun launch():MainActivity{shell("cmd statusbar collapse");return startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity}
 private fun checks(){
  val e=Exercise("curl","Bicep curl","Dumbbell");val a=Occurrence("one",e.id,e.name,e.equipment,listOf(SetRow("first","8","35"),SetRow("second","18","4")));val b=Occurrence("two",e.id,e.name,e.equipment,listOf(SetRow("third","5","8")));val w=Workout("upper","Upper",listOf(a,b))
  Store(targetContext).change{Book(exercises=listOf(e)+classics().filterNot{it.name==e.name},workouts=listOf(w))};targetContext.getSharedPreferences("view",0).edit().clear().commit();targetContext.getSharedPreferences("scroll",0).edit().clear().commit()
  var activity=launch();tap("Start Upper");await("active session"){activity.store.book.activeId!=null};check("Tapping a workout immediately starts it",activity.store.book.sessions.size==1)
  tap("Complete set 8 kg × 35");tap("Complete set 18 kg × 4");check("Different sets supply different PBs",activity.store.book.bests(e.id).heaviest!!.set.weight=="18"&&activity.store.book.bests(e.id).volume!!.set.weight=="8")
  val rest=activity.store.book.sessions.last().lastCompleted;tap("Complete set 8 kg × 35");check("Unchecking keeps the saved rest timestamp",activity.store.book.sessions.last().lastCompleted==rest);tap("Complete set 8 kg × 35");capture("01-active-sets")
  input("Weight in kg","9.5");capture("02-inline-keyboard");shell("input keyevent 4");check("Inline decimal edits persist",Store(targetContext).book.sessions.last().exercises.first().sets.first().weight=="9.5")
  shell("input swipe 220 650 220 250 400");SystemClock.sleep(300);tap("+ Set");check("Another set copies the preceding row independently",activity.store.book.sessions.last().exercises.sumOf{it.sets.size}==4 && activity.store.book.sessions.last().exercises.any{o->o.sets.indices.any{i->i>0&&o.sets[i].id !in setOf("first","second","third")&&o.sets[i].weight==o.sets[i-1].weight&&o.sets[i].reps==o.sets[i-1].reps}})
  shell("input swipe 220 700 220 250 400");SystemClock.sleep(200);tap("End & keep partial");check("Ending preserves a partial session",activity.store.book.activeId==null&&!activity.store.book.sessions.last().complete)
  tap("Upper");repeat(4){shell("input swipe 850 800 850 2100 400");SystemClock.sleep(150)};await("Train again"){find("Train again")!=null};capture("03-history");tap("Train again");check("Train again keeps the exact session version",activity.store.book.sessions.last().exercises.map{it.sets.map{r->r.weight}}==activity.store.book.sessions.first().exercises.map{it.sets.map{r->r.weight}})
  shell("input keyevent 4");tap("Workouts");tap("Start Upper");await("active guard"){find("Keep partial & start")!=null};check("Starting another workout asks about current progress",activity.store.book.sessions.size==2);tap("Continue current")
  val active=activity.store.book.activeId;runOnMainSync{activity.finish()};waitForIdleSync();activity=launch();await("Restored training screen"){find("Training")!=null};check("Activity recreation restores the running workout",activity.store.book.activeId==active&&find("Training")!=null)
  capture("04-restored")
 }

 private fun cleanupChecks(){
 val e=Exercise("cleanup","Bicep curl","Dumbbell");val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="9.5",reps="7",done=true),SetRow(weight="12",reps="5",done=true)));val old=Session(name="Last arms",started=10,exercises=listOf(o));val w=Workout(name="New arms")
 Store(targetContext).change{Book(exercises=listOf(e),workouts=listOf(w),sessions=listOf(old))};targetContext.getSharedPreferences("view",0).edit().clear().commit();targetContext.getSharedPreferences("scroll",0).edit().clear().commit()
 val a=launch();tap("Edit");tap("+ Exercise");tap(e.name);tap(e.name)
 check("Consecutive exercise additions keep the catalogue open",find("Done")!=null&&a.store.book.workouts.first().exercises.size==2)
 val rows=a.store.book.workouts.first().exercises;check("Added occurrences inherit distinct last-session set values independently",rows.all{it.sets.map{r->r.weight}==listOf("9.5","12")&&!it.sets.any{r->r.done}}&&rows[0].sets[0].id!=rows[1].sets[0].id)
 tap("Done");await("exercise rows"){find("Weight in kg")!=null};tap("+ Set");SystemClock.sleep(700)
 check("Another set copies the row above",a.store.book.workouts.first().exercises.first().sets.last().let{it.weight=="12"&&it.reps=="5"});capture("cleanup-added-set-keyboard")
 check("The appended set receives keyboard focus",run{fun focused(n:Node?):Boolean{if(n==null)return false;if(n.isEditable&&n.isFocused&&n.text?.toString()=="12")return true;return (0 until n.childCount).any{focused(n.getChild(it))}};focused(uiAutomation.rootInActiveWindow)})
 shell("input keyevent 4");capture("cleanup-preparation")
 }
 private fun compactChecks(){val e=Exercise("compact","Overhead dumbbell extension","Dumbbell");val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="0",reps="12"),SetRow(weight="18.5",reps="8")));val session=Session(name="Shoulders & arms",exercises=listOf(o));Store(targetContext).change{Book(exercises=listOf(e),sessions=listOf(session),activeId=session.id)};targetContext.getSharedPreferences("view",0).edit().clear().putString("screen","session").putString("selected",session.id).commit();targetContext.getSharedPreferences("scroll",0).edit().clear().commit();val a=launch();await("compact set"){find("Weight in kg")!=null};input("Weight in kg","0.5");SystemClock.sleep(1200);capture("compact-keyboard");shell("input keyevent 4");tap("Complete set 0.5 kg × 12");check("Compact inline set controls remain usable",a.store.book.sessions.last().exercises.first().sets.first().done);capture("compact-sets")}
}
