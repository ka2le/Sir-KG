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
 override fun onStart(){try{if(mode=="recovery")recoveryChecks()else if(mode=="layouts")layoutChecks()else if(mode=="selected")selectedChecks()else if(mode=="tape")tapeChecks()else if(mode=="keypad")keypadChecks()else if(mode=="cleanup")cleanupChecks()else if(mode=="compact")compactChecks()else checks();finish(Activity.RESULT_OK,Bundle().apply{putString("stream","\n$passed native checks passed.\n")})}catch(e:Throwable){capture("failure");finish(Activity.RESULT_CANCELED,Bundle().apply{putString("stream",e.stackTraceToString())})}}
 private fun check(label:String,value:Boolean){require(value){label};passed++;sendStatus(0,Bundle().apply{putString("stream","PASS $label\n")})}
 private fun await(label:String,f:()->Boolean){val until=SystemClock.uptimeMillis()+15000;while(SystemClock.uptimeMillis()<until){if(f())return;SystemClock.sleep(120)};error("Timed out: $label")}
 private fun root():Node?{if(android.os.Build.VERSION.SDK_INT>=33)uiAutomation.clearCache();return uiAutomation.rootInActiveWindow}
 private fun walk(n:Node?,match:(Node)->Boolean):Node?{if(n==null)return null;if(match(n))return n;for(i in 0 until n.childCount)walk(n.getChild(i),match)?.let{return it};return null}
 private fun find(text:String)=walk(root()){it.text?.toString()==text||it.contentDescription?.toString()==text}
 private fun findPrefix(text:String)=walk(root()){it.text?.toString()?.startsWith(text)==true||it.contentDescription?.toString()?.startsWith(text)==true}
 private fun tap(text:String){await(text){find(text)!=null};var n=find(text);while(n!=null&&!n.isClickable)n=n.parent;require(n?.performAction(Node.ACTION_CLICK)==true){"Cannot tap $text"};waitForIdleSync();SystemClock.sleep(250)}
 /** Runs a custom accessibility action (the ruler's Increase, a card's Move down) by its label. */
 private fun act(actionLabel:String,on:String?=null){
  await(actionLabel){walk(root()){n->(on==null||n.contentDescription?.toString()==on)&&n.actionList.any{it.label?.toString()==actionLabel}}!=null}
  val n=walk(root()){n->(on==null||n.contentDescription?.toString()==on)&&n.actionList.any{it.label?.toString()==actionLabel}}!!
  require(n.performAction(n.actionList.first{it.label?.toString()==actionLabel}.id)){"Cannot $actionLabel"};waitForIdleSync();SystemClock.sleep(350)
 }
 private fun shell(s:String){uiAutomation.executeShellCommand(s).use{android.os.ParcelFileDescriptor.AutoCloseInputStream(it).readBytes()}}
 private fun swipeUp(){val m=targetContext.resources.displayMetrics;val x=m.widthPixels/2;shell("input swipe $x ${m.heightPixels*7/10} $x ${m.heightPixels*3/10} 400");SystemClock.sleep(300)}
 private fun swipeDown(){val m=targetContext.resources.displayMetrics;val x=m.widthPixels/2;shell("input swipe $x ${m.heightPixels*3/10} $x ${m.heightPixels*7/10} 400");SystemClock.sleep(300)}
 private fun reveal(text:String){repeat(8){if(find(text)!=null)return;swipeUp()};await(text){find(text)!=null}}
 /** Closes the value tape (or any popup) the way a person would: Back, same as tapping outside. */
 private fun back(){shell("input keyevent 4");SystemClock.sleep(400)}
 /** Swipes a set row sideways from right to left, past the delete threshold. */
 private fun swipeAway(label:String){await(label){find(label)!=null};val r=android.graphics.Rect();find(label)!!.getBoundsInScreen(r);val m=targetContext.resources.displayMetrics;shell("input swipe ${m.widthPixels*9/10} ${r.centerY()} ${m.widthPixels/12} ${r.centerY()} 350");SystemClock.sleep(800)}
 private fun capture(name:String){SystemClock.sleep(300);uiAutomation.takeScreenshot()?.let{b->val dir=File(targetContext.filesDir,"checks").apply{mkdirs()};File(dir,"$name.png").outputStream().use{b.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};b.recycle()}}
 private fun launch():MainActivity{shell("cmd statusbar collapse");return startActivitySync(Intent(targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity}
 private fun fresh(book:Book){Store(targetContext).change{book};targetContext.getSharedPreferences("view",0).edit().clear().commit();targetContext.getSharedPreferences("scroll",0).edit().clear().commit()}

 /** A physical tap must reach a visible Undo behind a focusable editor window. */
 private fun recoveryChecks() {
  val bench = Occurrence(exerciseId="classic-0", name="Bench press", equipment="Barbell",
      sets=List(3) { SetRow(weight="52.5", reps="8") })
  val row = Occurrence(exerciseId="classic-4", name="Row", equipment="Dumbbell",
      sets=listOf(SetRow(weight="40", reps="10")))
  val w = Workout(name="Upper A", exercises=listOf(bench,row))
  fresh(Book(workouts=listOf(w)))
  val activity = launch()
  fun bounds(label: String): android.graphics.Rect {
   await(label) { find(label) != null }
   return android.graphics.Rect().also { find(label)!!.getBoundsInScreen(it) }
  }
  fun touch(r: android.graphics.Rect) {
   shell("input tap ${r.centerX()} ${r.centerY()}")
   waitForIdleSync()
   SystemClock.sleep(350)
  }
  fun rows() = activity.store.book.let { book ->
   book.sessions.firstOrNull { it.id==book.activeId }?.exercises ?: book.workouts.single().exercises
  }
  fun undoWithKeypad(reps: String, digit: String, name: String) {
   val undo = bounds("Undo")
   tap("Reps, set 1: $reps")
   tap("Digit $digit")
   capture("undo-$name")
   touch(undo)
   check("One Undo tap restores only the deletion during $name",
      rows().first().sets.size==3 && rows().first().sets.first().reps==digit && find("Digit $digit")==null)
  }
  tap("Edit Upper A")
  swipeAway("Reps, set 3: 8")
  undoWithKeypad("8","9","preparation")
  tap("Bench press settings")
  tap("Superset with…")
  check("The cue identifies the link control",find("Tap the link icon to pair with Bench press")!=null)
  tap("Superset Row with Bench press")
  tap("Done")
  check("Chain control still pairs the two lifts",rows()[0].group!=null && rows()[0].group==rows()[1].group)
  reveal("Start workout")
  tap("Start workout")
  swipeAway("Reps, set 3: 8")
  undoWithKeypad("9","7","training")
  val settings = bounds("Row settings")
  tap("Weight, set 1: 52.5 kg")
  capture("decimal-tape")
  touch(bounds("Digit 6"))
  check("A key covering the first card keeps the tap",rows().first().sets.first().weight=="6" && find("Digit 1")!=null)
  touch(settings)
  check("A tap outside the keypad closes it without activating a control",find("Digit 1")==null && find("Replace exercise")==null)
  tap("Row settings")
  tap("Remove from workout")
  undoWithKeypad("7","8","paired-exercise")
  check("Undo restores the linked partner",rows().size==2 && rows()[0].group==rows()[1].group)
  tap("Complete set 6 kg, 8 reps")
  tap("Complete set 40 kg, 10 reps")
  val before = rows()
  reveal("Add exercise")
  tap("Add exercise")
  tap("Bench press")
  tap("Row")
  tap("Deadlift")
  back()
  check("Back commits mixed picker changes",rows().single().name=="Deadlift")
  tap("Undo")
  check("Both checked lifts return in order and the addition stays",rows().take(2)==before && rows().last().name=="Deadlift")
  capture("restored-logs")
 }

 /** Native layout fixture for checking system text scaling and narrow displays. */
 private fun layoutChecks() {
  val long = Exercise(name="Seated cable row with rope attachment, wide grip",equipment="Other",part="Core")
  val bench = Occurrence(exerciseId=long.id,name=long.name,equipment=long.equipment,
      sets=listOf(SetRow(weight="57.5",reps="8",done=true)))
  val w = Workout(name="Upper A",exercises=listOf(bench))
  val yesterday = java.time.LocalDate.now().minusDays(1)
  fun time(m: Int) = yesterday.atTime(8,m).atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
  val past = listOf(35,38).map { m -> Session(name=w.name,exercises=w.exercises,started=time(m),ended=time(m+1)) }
  val active = Session(name="Upper B",exercises=emptyList())
  fresh(Book(exercises=listOf(long)+classics(),workouts=listOf(w),sessions=past+active,activeId=active.id))
  launch()
  tap("Start Upper A")
  capture("switch")
  back()
  tap("Edit Upper A")
  tap("${long.name} settings")
  tap("Replace exercise")
  tap("Find or create an exercise")
  waitForIdleSync()
  SystemClock.sleep(900)
  tap("Replace ${long.name}")
  await("revealed full replacement name") { find(long.name)!=null }
  capture("replacement")
  back()
  tap("Back")
  tap("Back")
  tap("History")
  await("visible weekly chart") { find("Last 6 weeks")!=null }
  capture("chart")
  tap("Exercises")
  await("visible catalogue") { find("Find an exercise")!=null }
  capture("tabs")
  tap(long.name)
  await("visible record tiles") { find("Heaviest")!=null }
  capture("records")
  reveal("08:35")
  check("Identical dates and workout names expose start times",find("08:35")!=null && find("08:38")!=null)
  capture("times")
  tap("08:35")
  await("earlier session") { find("Workout settings")!=null }
  back()
  await("return to earlier start") { find("08:35")!=null }
  check("Back from a session returns to the exercise",find("08:35")!=null)
  capture("return")
  tap("08:38")
  await("later session") { find("Workout settings")!=null }
  tap("Back")
  await("return to later start") { find("08:38")!=null }
  check("Toolbar Back returns to the same exercise",find("08:38")!=null)
  back()
  tap("History")
 }

 private fun selectedChecks(){
  val w=Workout(name="Context workout")
  val monday=java.time.LocalDate.now().with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY))
  fun time(d:java.time.LocalDate)=d.atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
  val old=Session(name="Earlier partial",started=time(monday.minusWeeks(1)),ended=time(monday.minusWeeks(1))+1000,exercises=emptyList())
  val recent=Session(name="Current partial",started=time(monday),ended=time(monday)+1000,exercises=emptyList())
  fresh(Book(workouts=listOf(w),sessions=listOf(old,recent)))
  var a=launch();tap("Edit Context workout");tap("Add exercise");tap("Create exercise")
  fun name(value:String){val n=walk(root()){it.isEditable}!!;require(n.performAction(Node.ACTION_SET_TEXT,Bundle().apply{putCharSequence(Node.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)}));waitForIdleSync()}
  name("Custom body weight");tap("Body weight");back()
  runOnMainSync{a.finish()};waitForIdleSync();a=launch()
  await("restored custom editor"){find("Body weight")!=null}
  check("Interrupted custom draft reopens without early attachment",a.store.book.workouts.single().exercises.isEmpty()&&a.store.book.exercises.last().name=="Custom body weight")
  tap("Back")
  await("attached custom"){a.store.book.workouts.single().exercises.size==1}
  val added=a.store.book.workouts.single().exercises.single()
  check("Custom creation attaches final body-weight draft once and returns to workout",added.name=="Custom body weight"&&added.equipment=="Body weight"&&added.sets.all{it.weight=="0"}&&find("Add exercise")!=null)
  capture("selected-custom")
  tap("Custom body weight settings");tap("Replace exercise");tap("Create exercise");name("Replacement");back();tap("Back")
  check("Custom replacement replaces just the requested occurrence",a.store.book.workouts.single().exercises.single().name=="Replacement")
  back();tap("Exercises");tap("New exercise");name("Catalogue only");back();tap("Back")
  check("Standalone creation stays catalogue-only",a.store.book.workouts.single().exercises.size==1&&a.store.book.exercises.any{it.name=="Catalogue only"})
  tap("History");val label="Week of ${shortDate(monday.minusWeeks(1))}: 1 session start";tap(label)
  check("Selecting a week reveals only its matching session starts",find("Earlier partial")!=null&&find("Current partial")==null&&find("Partial")!=null)
  capture("selected-history");tap("Earlier partial");back()
  check("Returning from session preserves selected week",find("Earlier partial")!=null&&find("Current partial")==null&&find("All sessions")!=null)
  runOnMainSync{a.finish()};waitForIdleSync();a=launch()
  check("Fresh activity retains selected period",find("All sessions")!=null&&find("Current partial")==null)
  tap("All sessions");check("All sessions restores the full history",find("Current partial")!=null)
  runOnMainSync{a.finish()};waitForIdleSync()
  val file=File(targetContext.filesDir,"training.json");val saved=file.readBytes()
  file.writeText("broken fixture")
  a=launch();await("read failure"){find("Retry opening training")!=null};check("Read failure offers opening recovery",find("Retry opening training")!=null);capture("selected-read-error")
  file.writeBytes(saved);tap("Retry opening training")
  check("Read retry opens the preserved original",a.store.book.workouts.single().exercises.single().name=="Replacement")
  require(file.delete());require(file.mkdir());File(file,"blocker").writeText("force write failure")
  runOnMainSync{a.store.change{it.copy(rest=false)}}
  await("write failure"){find("Retry saving")!=null}
  check("Failed write offers Retry saving and retains pending edits",find("Retry saving")!=null&&!a.store.book.rest);capture("selected-write-error")
  require(File(file,"blocker").delete());require(file.delete());tap("Retry saving")
  check("Retry saving persists the pending edit",!Store(targetContext).book.rest&&a.store.error==null)
  runOnMainSync{a.store.change{error("mutation fixture")}}
  check("Mutation errors do not claim opening or saving is the cure",a.store.recoveryLabel==null&&a.store.error!!.contains("mutation fixture"))
 }

 private fun checks(){
  val e=Exercise("curl","Bicep curl","Dumbbell");val a=Occurrence("one",e.id,e.name,e.equipment,listOf(SetRow("first","8","35"),SetRow("second","18","4")));val b=Occurrence("two",e.id,e.name,e.equipment,listOf(SetRow("third","5","8")));val w=Workout("upper","Upper",listOf(a,b))
  fresh(Book(exercises=listOf(e)+classics().filterNot{it.name==e.name},workouts=listOf(w)))
  var activity=launch();tap("Start Upper");await("active session"){activity.store.book.activeId!=null};check("Tapping a workout immediately starts it",activity.store.book.sessions.size==1)
  tap("Complete set 8 kg, 35 reps");tap("Complete set 18 kg, 4 reps");check("Different sets supply different PBs",activity.store.book.bests(e.id).heaviest!!.set.weight=="18"&&activity.store.book.bests(e.id).volume!!.set.weight=="8")
  check("Record-holding sets carry the medal",find("Personal best")!=null)
  val rest=activity.store.book.sessions.last().lastCompleted;tap("Complete set 8 kg, 35 reps");check("Unchecking keeps the saved rest timestamp",activity.store.book.sessions.last().lastCompleted==rest);tap("Complete set 8 kg, 35 reps");capture("01-active-sets")
  tap("Weight, set 1: 8 kg");await("weight tape"){find("Weight in kg")!=null};repeat(3){act("Increase","Weight in kg")};capture("02-weight-tape")
  check("The tape steps in half kilos and updates the set in place",activity.store.book.sessions.last().exercises.first().sets.first().weight=="9.5")
  SystemClock.sleep(800);check("Slid values are saved",Store(targetContext).book.sessions.last().exercises.first().sets.first().weight=="9.5")
  back();check("Back (like tapping outside) closes the tape and keeps the value",find("Weight in kg")==null&&find("Weight, set 1: 9.5 kg")!=null)
  reveal("Add a set to Bicep curl");tap("Add a set to Bicep curl");check("Another set copies the preceding row independently",activity.store.book.sessions.last().exercises.sumOf{it.sets.size}==4&&activity.store.book.sessions.last().exercises.any{o->o.sets.indices.any{i->i>0&&o.sets[i].id !in setOf("first","second","third")&&o.sets[i].weight==o.sets[i-1].weight&&o.sets[i].reps==o.sets[i-1].reps}})
  check("The added set opens its weight on the tape",find("Weight in kg")!=null);back()
  val sets=activity.store.book.sessions.last().exercises.sumOf{it.sets.size};val label=walk(root()){it.contentDescription?.toString()?.startsWith("Reps, set 3:")==true}!!.contentDescription.toString()
  swipeAway(label);check("Swiping a set row far enough deletes it, with Undo",activity.store.book.sessions.last().exercises.sumOf{it.sets.size}==sets-1&&find("Undo")!=null)
  tap("Undo");check("Undo brings the swiped set back",activity.store.book.sessions.last().exercises.sumOf{it.sets.size}==sets)
  tap("Bicep curl settings");tap("Superset with…");await("link toggles"){findPrefix("Superset Bicep curl with")!=null};tap("Superset Bicep curl with Bicep curl")
  check("Linking two exercises makes a superset tagged A1 and A2",activity.store.book.sessions.last().exercises.map{it.group}.distinct().size==1&&activity.store.book.sessions.last().exercises.first().group!=null&&find("A1")!=null&&find("A2")!=null)
  capture("05-superset");tap("Done")
  val order=activity.store.book.sessions.last().exercises.map{it.id};act("Move Bicep curl down");check("Exercise cards reorder (accessible Move down; the same as hold and drag)",activity.store.book.sessions.last().exercises.map{it.id}==order.reversed())
  reveal("End & keep partial");tap("End & keep partial");check("Ending preserves a partial session",activity.store.book.activeId==null&&!activity.store.book.sessions.last().complete)
  check("History opens with six weeks of plate stacks and score cards",find("Last 6 weeks")!=null&&findPrefix("Week of")!=null);capture("03-history")
  tap("Upper");reveal("Train again");tap("Train again");check("Train again keeps the exact session version",activity.store.book.sessions.last().exercises.map{it.sets.map{r->r.weight}}==activity.store.book.sessions.first().exercises.map{it.sets.map{r->r.weight}})
  shell("input keyevent 4");tap("Workouts");await("continue banner"){findPrefix("Continue Upper")!=null};check("A running workout shows as Continue above the tabs",findPrefix("Continue Upper")!=null);tap("Start Upper");await("active guard"){find("Keep partial & start")!=null};check("Starting another workout asks about current progress",activity.store.book.sessions.size==2);tap("Continue current")
  val active=activity.store.book.activeId;runOnMainSync{activity.finish()};waitForIdleSync();activity=launch();await("Restored training screen"){findPrefix("Complete set")!=null};check("Activity recreation restores the running workout",activity.store.book.activeId==active)
  capture("04-restored")
  reveal("Cancel session");tap("Cancel session");check("Cancel session removes the running session, with Undo",activity.store.book.activeId==null&&find("Undo")!=null)
 }

 private fun tapeChecks(){
  val e=Exercise("motion","Lateral raise","Dumbbell")
  val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=List(3){SetRow(weight="10",reps="10",manualWeight=false,manualReps=false)})
  val w=Workout(name="Tape motion",exercises=listOf(o))
  fresh(Book(exercises=listOf(e),workouts=listOf(w)))
  val a=launch();tap("Edit Tape motion");tap("Reps, set 1: 10")
  await("tape popup"){find("Repetitions")!=null&&find("10")!=null}
  val bounds=android.graphics.Rect();find("Repetitions")!!.getBoundsInScreen(bounds)
  val step=bounds.height()/5f
  val slop=android.view.ViewConfiguration.get(targetContext).scaledTouchSlop.toFloat()
  fun centre(label:String):Int{await(label){find(label)!=null};val r=android.graphics.Rect();find(label)!!.getBoundsInScreen(r);return r.centerY()}
  val baseline=centre("10")
  var down=SystemClock.uptimeMillis()
  val x=bounds.centerX().toFloat();val y=bounds.centerY()+step
  fun touch(action:Int,at:Float){
   val event=android.view.MotionEvent.obtain(down,SystemClock.uptimeMillis(),action,x,at,0)
   require(uiAutomation.injectInputEvent(event,true));event.recycle();waitForIdleSync();SystemClock.sleep(80)
  }
  touch(android.view.MotionEvent.ACTION_DOWN,y)
  touch(android.view.MotionEvent.ACTION_MOVE,y-slop-step*.2f)
  check("Numbers visibly follow the first part of an upward drag",centre("10")<baseline-5)
  capture("tape-departing")
  touch(android.view.MotionEvent.ACTION_MOVE,y-slop-step*.8f)
  val arrived=centre("11")
  check("The next value arrives centred before a full row of travel",kotlin.math.abs(arrived-baseline)<=3)
  touch(android.view.MotionEvent.ACTION_MOVE,y-slop-step*.95f)
  check("Continued finger travel holds the arrived value centred",kotlin.math.abs(centre("11")-arrived)<=2)
  capture("tape-dwell")
  touch(android.view.MotionEvent.ACTION_MOVE,y-slop-step*1.15f)
  check("The next row of finger travel visibly starts leaving the held value",centre("11")<arrived-5)
  capture("tape-leaving-dwell")
  touch(android.view.MotionEvent.ACTION_UP,y-slop-step*1.15f);SystemClock.sleep(200)
  check("Release settles onto a centred value and persists it",kotlin.math.abs(centre("11")-baseline)<=3&&a.store.book.workouts.first().exercises.first().sets.all{it.reps=="11"})
  capture("tape-released")
  down=SystemClock.uptimeMillis()
  touch(android.view.MotionEvent.ACTION_DOWN,y)
  touch(android.view.MotionEvent.ACTION_MOVE,y+slop+step*.2f)
  check("A downward drag also starts with visible motion",centre("11")>baseline+5)
  touch(android.view.MotionEvent.ACTION_UP,y+slop+step*.2f);SystemClock.sleep(200)
  check("Short downward movement settles back without drifting",kotlin.math.abs(centre("11")-baseline)<=3)
  back()
 }

 private fun keypadChecks(){
  val e=Exercise("keypad","Lateral raise","Dumbbell")
  val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=List(3){SetRow(weight="24",reps="10",manualWeight=false,manualReps=false)})
  val w=Workout(name="Keypad check",exercises=listOf(o))
  fresh(Book(exercises=listOf(e),workouts=listOf(w)))
  val a=launch();tap("Edit Keypad check")
  check("Direct scroll vibration permission is granted",targetContext.checkSelfPermission(android.Manifest.permission.VIBRATE)==android.content.pm.PackageManager.PERMISSION_GRANTED)
  val settingBounds=android.graphics.Rect();find("Lateral raise settings")!!.getBoundsInScreen(settingBounds)
  val repsBounds=android.graphics.Rect();find("Reps, set 1: 10")!!.getBoundsInScreen(repsBounds)
  check("Preparation settings stay at the card's top-right",settingBounds.right>=repsBounds.right-4&&settingBounds.bottom<=repsBounds.top)
  fun rows()=a.store.book.workouts.first().exercises.first().sets
  tap("Weight, set 1: 24 kg");tap("Backspace");tap("Digit 8")
  check("Backspace continues from 24, then 8 makes 28",rows().map{it.weight}==listOf("28","28","28"))
  check("Only the edited value is marked manual",rows().first().manualWeight&&rows().drop(1).none{it.touched})
  back();tap("Weight, set 1: 28 kg");tap("Digit 8")
  check("A first digit replaces the selected value",rows().all{it.weight=="8"})
  tap("Decimal comma");tap("Digit 5")
  check("Comma continues the typed number",rows().all{it.weight=="8,5"})
  capture("keypad-weight");back();tap("Weight, set 1: 8,5 kg");tap("Decimal comma");tap("Digit 2")
  check("Comma as the first key continues an existing decimal",rows().first().weight=="8,52")
  act("Increase","Weight in kg");tap("Digit 3")
  check("A digit after scrolling replaces the scrolled value",rows().all{it.weight=="3"})
  // Use an actual finger gesture; release must leave one value centred in its window.
  val bounds=android.graphics.Rect();find("Weight in kg")!!.getBoundsInScreen(bounds)
  shell("input swipe ${bounds.centerX()} ${bounds.centerY()+50} ${bounds.centerX()} ${bounds.centerY()-50} 300");SystemClock.sleep(350)
  val slid=rows().first().weight;SystemClock.sleep(400)
  check("Dragging selects discrete steps and stops changing on release",slid!="3"&&slid==rows().first().weight)
  back();tap("Weight, set 2: $slid kg");tap("Digit 1");tap("Digit 2");back()
  check("Editing row two updates the untouched third row",rows().map{it.weight}==listOf(slid,"12","12"))
  tap("Reps, set 1: 10")
  check("Reps keypad has digits and Backspace without a decimal key",find("Decimal comma")==null&&find("Digit 0")!=null&&find("Backspace")!=null)
  shell("input keyevent 55");shell("input keyevent 56");tap("Digit 6")
  check("Reps ignore hardware decimal keys and keep first-digit replacement",rows().first().reps=="6")
  capture("keypad-reps");back()
  check("A manual weight also protects that row's reps from above",rows().map{it.reps}==listOf("6","10","10"))
  tap("Weight, set 1: $slid kg");tap("Digit 4");back()
  check("Later edits above stop at a manual row",rows().map{it.weight}==listOf("4","12","12"))
  SystemClock.sleep(900);check("Manual flags and automatic real values survive disk reload",Store(targetContext).book.workouts.first().exercises.first().sets==rows())
  reveal("Start workout");tap("Start workout");await("new workout"){a.store.book.activeId!=null}
  check("Starting a workout resets values to prefilled",a.store.book.sessions.last().exercises.first().sets.none{it.touched})
  tap("Weight, set 1: 4 kg");tap("Digit 7");back()
  check("Fresh-session edits stop at the next different load",a.store.book.sessions.last().exercises.first().sets.map{it.weight}==listOf("7","12","12"))
  capture("keypad-live")
 }

 private fun cleanupChecks(){
  val e=Exercise("cleanup","Bicep curl","Dumbbell");val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="9.5",reps="7",done=true),SetRow(weight="12",reps="5",done=true)));val old=Session(name="Last arms",started=10,exercises=listOf(o));val w=Workout(name="New arms")
  fresh(Book(exercises=listOf(e)+classics().filterNot{it.name==e.name},workouts=listOf(w),sessions=listOf(old)))
  val a=launch();tap("Edit New arms");tap("Add exercise");tap(e.name)
  val original=a.store.book.workouts.first().exercises.single()
  tap(e.name)
  check("Tapping a selected exercise again deselects it",find("Done")!=null&&a.store.book.workouts.first().exercises.isEmpty())
  tap(e.name)
  check("Reselecting restores one exercise with the same draft",a.store.book.workouts.first().exercises==listOf(original))
  val rows=a.store.book.workouts.first().exercises;check("Selected exercise inherits its last-session set values",rows.single().sets.map{it.weight}==listOf("9.5","12")&&rows.single().sets.none{it.done})
  capture("keypad-catalogue")
  tap("Squat");tap("Done");await("exercise rows"){findPrefix("Weight, set 1")!=null}
  tap("Add a set to Bicep curl");SystemClock.sleep(500)
  check("Another set copies the row above",a.store.book.workouts.first().exercises.first().sets.last().let{it.weight=="12"&&it.reps=="5"});check("The appended set opens the weight tape",find("Weight in kg")!=null);capture("cleanup-added-set-tape");back()
  tap("Weight, set 1: 9.5 kg");act("Increase","Weight in kg");back();tap("Last time 9.5 kg, 7 reps")
  check("Tapping last time's 9.5kg×7 puts it back in the set",a.store.book.workouts.first().exercises.first().sets.first().let{it.weight=="9.5"&&it.reps=="7"})
  reveal("Squat settings");val squat=a.store.book.workouts.first().exercises.last()
  check("A new exercise without history starts empty",squat.sets.all{it.weight.isEmpty()&&it.reps.isEmpty()})
  reveal("Reps, set 1: empty");tap("Reps, set 1: empty");act("Increase","Repetitions")
  check("Empty sets underneath take the edited value",a.store.book.workouts.first().exercises.last().sets.map{it.reps}==listOf("9","9","9"));capture("cleanup-inherited-reps");back()
  tap("Squat settings");tap("Replace exercise");await("replace chooser"){find("Replace Squat")!=null};tap("Deadlift")
  check("Replace swaps the exercise in place",a.store.book.workouts.first().exercises.map{it.name}==listOf("Bicep curl","Deadlift"));capture("cleanup-preparation")
  shell("input keyevent 4");tap("Exercises");tap("Body part");repeat(3){swipeDown()};await("body part groups"){find("Chest")!=null};check("Exercises group by body part",find("Chest")!=null&&find("Back")!=null);capture("cleanup-exercises-by-part")
  tap("A–Z");tap("Manual");check("Manual order offers drag handles",find("Hold to drag")!=null)
 }
 private fun compactChecks(){
  val e=Exercise("compact","Overhead dumbbell extension","Dumbbell");val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="0",reps="12"),SetRow(weight="18.5",reps="8")));val session=Session(name="Shoulders & arms",exercises=listOf(o))
  Store(targetContext).change{Book(exercises=listOf(e),sessions=listOf(session),activeId=session.id)};targetContext.getSharedPreferences("view",0).edit().clear().putString("screen","session").putString("selected",session.id).commit();targetContext.getSharedPreferences("scroll",0).edit().clear().commit()
  val a=launch();await("compact set"){find("Weight, set 1: 0 kg")!=null};tap("Weight, set 1: 0 kg");act("Increase","Weight in kg");shell("input keyevent 67");tap("Digit 5");SystemClock.sleep(600);capture("compact-tape");back()
  tap("Complete set 0.5 kg, 12 reps");check("Compact ruler and set controls remain usable",a.store.book.sessions.last().exercises.first().sets.first().let{it.done&&it.weight=="0.5"});capture("compact-sets")
 }
}
