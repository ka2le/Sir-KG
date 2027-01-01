package dev.kalle.training
import org.junit.Test
import org.junit.Assert.*
class ModelChecks {
    @Test fun lastCommentSkipsBlankSessionsAndUsesOnlyTheEarlierMatchingBlock() {
        fun past(time: Long, first: String, second: String) = Session(name = "Day $time", started = time,
            exercises = listOf(o.copy(comment = first), o.copy(id = id(), sets = emptyList(), comment = second)))
        val current = past(40, "In progress", "Also in progress")
        val book = Book(sessions = listOf(past(10, "Old", "Old second"), past(30, "  ", "New second"), current,
            past(20, "Stopped early", ""), past(50, "Later", "Later second")))
        val history = History(book, current.started, current.id)
        assertEquals("Stopped early", history.lastComment(e.id, 0))
        assertEquals("New second", history.lastComment(e.id, 1))
        assertNull(history.lastComment("another", 0))
        assertNull(History(book, 10).lastComment(e.id, 0))
    }

    @Test fun commentsStayWithOneBlockAndDoNotCountAsCompletedSets() {
        val note = "Stopped because it hurt.\nTried a lighter weight."
        val skipped = o.copy(id = id(), sets = listOf(SetRow(done = false)), comment = note)
        val partial = Session(name = "Short session", started = 20, exercises = listOf(skipped))
        val repeated = Session(name = "Two blocks", started = 10, exercises = listOf(o.copy(comment = "Warm-up"), skipped))
        val empty = Session(name = "No work", started = 30, exercises = listOf(skipped.copy(comment = "")))
        val book = Book(sessions = listOf(repeated, empty, partial))
        val saved = Codec.decode(Codec.encode(book))
        assertEquals(book, saved)
        val history = saved.exerciseHistory(e.id)
        assertEquals(listOf(partial, repeated), history.map { it.first })
        assertEquals(listOf("Warm-up", note), history.last().second.map { it.comment })
        assertEquals(2, saved.records(e.id).size)
        assertEquals(0.0, partial.lifted(), 0.0)
        assertTrue(saved.exerciseHistory("other").isEmpty())

        val plan = Workout(exercises = listOf(o))
        assertEquals("", saved.started(plan, 40).sessions.last().exercises.single().comment)
        assertEquals("", saved.newOccurrence(e).comment)
        val again = saved.again(repeated)
        assertTrue(again.sessions.last().exercises.all { it.comment.isEmpty() })
        assertEquals(repeated, again.sessions.first())
        assertFalse(Codec.encode(Book(sessions = listOf(empty))).contains("\"comment\""))
    }

    @Test fun undoOnlyResumesTheCancelledWorkoutIfNothingElseStarted() {
        val cancelled = Session(name = "A", started = 10, lastCompleted = 15, exercises = emptyList())
        val original = Book(sessions = listOf(cancelled), activeId = cancelled.id)
        val after = Book()
        assertEquals(original, after.restoreSession(cancelled, original, 20))
        val finished = after.started(Workout(name = "B"), 21).ended(30)
        val restored = finished.restoreSession(cancelled, original, 20)
        assertNull(restored.activeId)
        assertEquals(listOf(30L, 20L), restored.sessions.map { it.ended })
        assertEquals(restored, restored.restoreSession(cancelled, original, 20))
        val old = restored.sessions.last()
        assertNull(after.restoreSession(old, restored, 40).activeId)
    }

    @Test fun addingAndReplacingInHistoryOnlyUseEarlierTraining() {
        fun bench(time: Long, weight: String, reps: String, count: Int) = Session(name = "Bench", started = time,
            exercises = listOf(o.copy(sets = List(count) { SetRow(weight = weight, reps = reps, done = true) })))
        val earlier = bench(10, "40", "8", 1)
        val old = o.copy(exerciseId = "squat", name = "Squat")
        val target = Session(name = "Middle", started = 20, exercises = listOf(old))
        val book = Book(sessions = listOf(earlier, target, bench(20, "60", "6", 2), bench(30, "90", "4", 4)))
        fun changes(b: Book, skip: String?) = listOf(
            b.newOccurrence(e, target.exercises, skip),
            b.replaced(target.exercises, old.id, e, skip).single()
        )
        for (row in changes(book, target.id)) {
            val set = row.sets.single()
            assertEquals("40kg×8", set.summary())
            assertEquals(set.summary(), set.previous)
            assertFalse(set.touched)
        }
        for (row in changes(book.copy(sessions = book.sessions - earlier), target.id)) {
            assertEquals(3, row.sets.size)
            assertTrue(row.sets.all { it.weight.isEmpty() && it.reps.isEmpty() && it.previous.isEmpty() })
        }
        for (row in changes(book, null)) assertEquals(List(4) { "90kg×4" }, row.sets.map { it.summary() })
    }

    @Test fun contextualCreationUsesFinalDraftExactlyOnceAndKeepsReplacementPosition() {
        val custom = Exercise(name="Final body weight name",equipment="Body weight")
        val old = Occurrence(exerciseId="old",name="Old",equipment="Barbell",group="pair")
        val partner = old.copy(id=id(),exerciseId="partner")
        val w = Workout(exercises=listOf(old,partner))
        val b = Book(exercises=listOf(custom),workouts=listOf(w))
        val added = b.attachCustom(custom.id,w.id,true,"")
        assertEquals(added,added.attachCustom(custom.id,w.id,true,""))
        assertEquals(custom.name,added.workouts.single().exercises.last().name)
        assertTrue(added.workouts.single().exercises.last().sets.all { it.weight=="0" })
        val replaced=b.attachCustom(custom.id,w.id,true,old.id)
        assertEquals(listOf(custom.id,partner.exerciseId),replaced.workouts.single().exercises.map { it.exerciseId })
        assertEquals("pair",replaced.workouts.single().exercises.first().group)
        assertEquals(b,b.attachCustom(custom.id,w.id,true,"missing"))
        val s=Session(name="Live",exercises=listOf(old,partner))
        val live=b.copy(sessions=listOf(s),activeId=s.id).attachCustom(custom.id,s.id,false,old.id)
        assertEquals(custom.id,live.sessions.single().exercises.first().exerciseId)
        assertEquals(b.workouts,live.workouts)
    }
    @Test fun weekDrilldownUsesLocalStartBoundariesWithoutDiscardingPartialOrActive() {
        val zone=java.time.ZoneId.of("Europe/Budapest")
        val monday=java.time.LocalDate.of(2026,10,19)
        fun at(day:java.time.LocalDate)=day.atStartOfDay(zone).toInstant().toEpochMilli()
        val starts=listOf(at(monday)-1,at(monday),at(monday.plusWeeks(1))-1,at(monday.plusWeeks(1)))
        val sessions=starts.map { Session(name="Test",started=it,exercises=emptyList()) }
        val b=Book(sessions=sessions,activeId=sessions[2].id)
        assertEquals(listOf(sessions[2],sessions[1]),b.sessionsInWeek(monday,zone))
        assertEquals(2,b.weekly(at(monday),zone,1).single().second)
        assertEquals(4,b.sessionsInWeek(null,zone).size)
    }
    private val e=Exercise(name="Curl")
    private val o=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="8",reps="35",done=true),SetRow(weight="18",reps="4",done=true)))
    @Test fun independentRecordsAndTies(){val s=Session(name="A",exercises=listOf(o));val b=Book(sessions=listOf(s));assertEquals("18",b.bests(e.id).heaviest!!.set.weight);assertEquals("8",b.bests(e.id).volume!!.set.weight);val edited=s.copy(exercises=listOf(o.copy(sets=o.sets+SetRow(weight="18",reps="5",done=true))));assertEquals("5",b.session(edited).bests(e.id).heaviest!!.set.reps);assertEquals(20.0,SetRow(weight="20",reps="1").estimate(),0.001)}
    @Test fun defaultValuesKeepOccurrenceAndSetDifferences(){val o2=o.copy(id=id(),sets=listOf(SetRow(weight="3",reps="12")));val w=Workout(name="Workout",exercises=listOf(o,o2));val b=Book(workouts=listOf(w)).started(w,10);assertNotEquals(b.sessions[0].exercises[0].id,b.sessions[0].exercises[1].id);val s=b.sessions[0].copy(exercises=listOf(o.copy(sets=listOf(SetRow(weight="9.5",reps="5"),SetRow(weight="10",reps="3"))),o2));val next=b.session(s).ended().started(w,20).sessions.last();assertEquals(listOf("9.5","10"),next.exercises[0].sets.map{it.weight});assertEquals("3",next.exercises[1].sets[0].weight);assertTrue(next.exercises.all{it.sets.none{it.done}})}
    @Test fun snapshotsTrainAgainAndExtraSet(){val s=Session(name="Old",exercises=listOf(o));val b=Book(sessions=listOf(s)).again(s);assertEquals(s.exercises.map{it.name},b.sessions.last().exercises.map{it.name});assertEquals("4",o.addSet().sets.last().reps);assertNotEquals(o.sets.last().id,o.addSet().sets.last().id);assertFalse(o.addSet().sets.last().done)}
    @Test fun invalidAndUncheckedExcludedAndEditsRecalculate(){val s=Session(name="A",exercises=listOf(o.copy(sets=listOf(SetRow(weight="100",reps="3",done=false),SetRow(weight="-1",reps="2",done=true),SetRow(weight="0",reps="5",done=true)))));assertEquals(1,Book(sessions=listOf(s)).records(e.id).size);assertEquals("0",Book(sessions=listOf(s)).bests(e.id).heaviest!!.set.weight)}
    @Test fun roundTripDraftsAndTimestamps(){val s=Session(name="",exercises=listOf(o.copy(sets=listOf(SetRow(weight="1,",reps="",previous="8 kg × 3")))),lastCompleted=20);val b=Book(exercises=listOf(e),sessions=listOf(s),activeId=s.id);assertEquals(b,Codec.decode(Codec.encode(b)))}
    @Test fun exerciseHistoryDefaultsCrossWorkoutAndLiveAdd(){val prior=Session(name="Old",started=10,exercises=listOf(o));val b=Book(sessions=listOf(prior));val fresh=b.newOccurrence(e);assertEquals(listOf("8","18"),fresh.sets.map{it.weight});assertEquals(listOf("35","4"),fresh.sets.map{it.reps});assertTrue(fresh.sets.none{it.done});assertNotEquals(o.sets.first().id,fresh.sets.first().id);val w=Workout(name="Other",exercises=listOf(Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment)));val started=b.started(w,20).sessions.last();assertEquals(listOf("8","18"),started.exercises.first().sets.map{it.weight});assertEquals("8kg×35",started.exercises.first().sets.first().previous)}
    @Test(expected=IllegalArgumentException::class) fun neverReplaceActive(){val w=Workout(name="A",exercises=listOf(o));Book().started(w).started(w)}

    @Test fun weightScaleUsesHalfKilosUpToThirtyThenWholeKilos(){
        val w=Scale.weights
        assertEquals(listOf(0.0,0.5,1.0),w.take(3))
        assertTrue(29.5 in w&&30.0 in w&&31.0 in w&&32.0 in w)
        assertFalse(30.5 in w||31.5 in w)
        assertTrue(w.zipWithNext().all{(a,b)->b-a==if(a<30.0)0.5 else 1.0})
        assertEquals(listOf(1,2,3),Scale.reps.take(3))
        // A value between steps stays where it is until the user slides away from it.
        assertTrue(32.5 in Scale.weights(listOf(32.5)))
        assertEquals(Scale.weights.indexOf(12.0),Scale.weights.nearest(12.2))
    }
    @Test fun untouchedPrefillsFollowUntilAManuallyEditedRow(){
        val x=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=List(4){SetRow(weight="20",reps="10",manualWeight=false,manualReps=false)})
        val top=x.edited(0,Field.Weight,"24")
        assertEquals(listOf("24","24","24","24"),top.sets.map{it.weight})
        assertTrue(top.sets.first().manualWeight)
        assertFalse(top.sets[1].manualWeight)
        val second=top.edited(1,Field.Weight,"28").edited(1,Field.Reps,"8")
        assertEquals(listOf("24","28","28","28"),second.sets.map{it.weight})
        assertEquals(listOf("10","8","8","8"),second.sets.map{it.reps})
        // Editing either column protects the entire row and ends inheritance from above.
        val again=second.edited(0,Field.Weight,"30").edited(0,Field.Reps,"12")
        assertEquals(listOf("30","28","28","28"),again.sets.map{it.weight})
        assertEquals(listOf("12","8","8","8"),again.sets.map{it.reps})
        assertEquals(again,Codec.decode(Codec.encode(Book(workouts=listOf(Workout(exercises=listOf(again)))))).workouts.first().exercises.first())
        // A completed automatic row is also protected.
        val completed=x.copy(sets=x.sets.mapIndexed{i,r->r.copy(done=i==1)}).edited(0,Field.Weight,"25")
        assertEquals(listOf("25","20","20","20"),completed.sets.map{it.weight})
    }
    @Test fun freshSessionsResetManualStatusAndKeepRealValues(){
        val w=Workout(name="A",exercises=listOf(o))
        val started=Book().started(w,10)
        val rows=started.sessions.last().exercises.first()
        assertTrue(rows.sets.none{it.touched})
        assertEquals(listOf("8","18"),rows.sets.map{it.weight})
        assertEquals(listOf("12","12"),rows.edited(0,Field.Weight,"12").sets.map{it.weight})
        val again=Book(sessions=listOf(Session(name="Old",exercises=listOf(o)))).again(Session(name="Old",exercises=listOf(o)))
        assertTrue(again.sessions.last().exercises.first().sets.none{it.touched})
        assertFalse(o.addSet().sets.last().touched)
        val oldJson=org.json.JSONObject(Codec.encode(Book(workouts=listOf(w)))).apply {
            val sets=getJSONArray("workouts").getJSONObject(0).getJSONArray("exercises").getJSONObject(0).getJSONArray("sets")
            for(i in 0 until sets.length()){sets.getJSONObject(i).remove("manualWeight");sets.getJSONObject(i).remove("manualReps")}
        }.toString()
        assertTrue(Codec.decode(oldJson).workouts.first().exercises.first().sets.all{it.touched})
    }
    @Test fun keypadReplacesDigitsButContinuesForCommaAndBackspace(){
        val entry=ValueEntry()
        assertEquals("8",entry.key("24","8"))
        assertEquals("85",entry.key("8","5"))
        entry.scrolled()
        assertEquals("2",entry.key("24","⌫"))
        assertEquals("28",entry.key("2","8"))
        entry.scrolled()
        assertEquals("24,",entry.key("24",","))
        assertEquals("24,8",entry.key("24,","8"))
        assertEquals("24,8",entry.key("24,8",","))
        entry.scrolled()
        assertEquals("24.5",entry.key("24.5",","))
        assertEquals("24.58",entry.key("24.5","8"))
        entry.scrolled()
        assertEquals("",entry.key("8","⌫"))
        assertEquals("8",entry.key("","8"))
        entry.scrolled()
        assertEquals("0,",entry.key("",","))
    }
    @Test fun sameSetPositionIsTheSameSetAcrossWorkouts(){
        val bench=Exercise(name="Bench press",equipment="Barbell")
        fun occ(vararg kg:String)=Occurrence(exerciseId=bench.id,name=bench.name,equipment=bench.equipment,sets=kg.map{SetRow(weight=it,reps="5",done=true)})
        val upper=Workout(name="Upper",exercises=listOf(occ("60","60","57.5").copy(id="upper-bench")))
        val monday=Session(templateId=upper.id,name="Upper",started=10,exercises=upper.exercises)
        val thursday=Session(name="Push",started=20,exercises=listOf(occ("62.5","62.5")))
        val b=Book(workouts=listOf(upper),sessions=listOf(monday,thursday))
        val h=History(b)
        assertEquals("62.5",h.done(bench.id,0,1)!!.weight)
        assertEquals("57.5",h.done(bench.id,0,2)!!.weight)
        val next=b.started(upper,30).sessions.last().exercises.first().sets
        // Upper keeps its own three sets; each takes what was last done at its position, in any workout.
        assertEquals(listOf("62.5","62.5","57.5"),next.map{it.weight})
        // Looking back from Thursday's session, its own sets don't count and Monday's do.
        assertEquals("60",History(b,before=20,skip=thursday.id).done(bench.id,0,0)!!.weight)
    }
    @Test fun newExerciseWithoutHistoryStartsEmptyAndReplaceKeepsPlace(){
        val squat=Exercise(name="Squat",equipment="Barbell");val push=Exercise(name="Push-up",equipment="Body weight")
        val blank=Book().newOccurrence(squat)
        assertTrue(blank.sets.all{it.weight.isEmpty()&&it.reps.isEmpty()})
        assertTrue(Book().newOccurrence(push).sets.all{it.weight=="0"&&it.reps.isEmpty()})
        val rows=listOf(o,blank)
        val b=Book(sessions=listOf(Session(name="Old",exercises=listOf(o.copy(exerciseId=push.id,name=push.name)))))
        val swapped=b.replaced(rows,o.id,push)
        assertEquals(listOf("Push-up","Squat"),swapped.map{it.name})
        assertNotEquals(o.id,swapped[0].id)
        assertEquals(listOf("8","18"),swapped[0].sets.map{it.weight})
        assertTrue(swapped[0].sets.none{it.done})
    }
    @Test fun mostRepsAtTheSameWeight(){
        val s=Session(name="A",exercises=listOf(o.copy(sets=listOf(SetRow(weight="12",reps="8",done=true),SetRow(weight="12",reps="10",done=true),SetRow(weight="12",reps="15"),SetRow(weight="14",reps="20",done=true)))))
        val b=Book(sessions=listOf(s))
        assertEquals("10",b.mostReps(e.id,12.0)!!.set.reps)
        assertNull(b.mostReps(e.id,13.0))
    }

    @Test fun setsAreWrittenOneWayEverywhere(){
        assertEquals("18kg×4",SetRow(weight="18",reps="4").summary())
        assertEquals("9.5kg×12",SetRow(weight="9,5",reps="12").summary())
        assertEquals("–kg×–",SetRow(weight="",reps="").summary())
        assertEquals("18 kg, 4 reps",SetRow(weight="18",reps="4").spoken())
    }
    @Test fun supersetsLinkMoveTogetherAndDissolve(){
        fun occ(n:String)=Occurrence(id=n,exerciseId=n,name=n,equipment="Dumbbell")
        val rows=listOf(occ("a"),occ("b"),occ("c"),occ("d"))
        // Linking pulls the chosen exercise directly under its partner.
        val ad=rows.linked("a","d")
        assertEquals(listOf("a","d","b","c"),ad.map{it.id})
        assertEquals(ad[0].group,ad[1].group);assertNotNull(ad[0].group)
        // A third member joins the same group and lands after the last member.
        val adc=ad.linked("a","c")
        assertEquals(listOf("a","d","c","b"),adc.map{it.id})
        assertEquals(1,adc.mapNotNull{it.group}.distinct().size)
        val tags=Supersets(adc)
        assertEquals(listOf("A1","A2","A3",null),adc.map{tags.tag(it)})
        // Leaving keeps the rest linked; the last pair dissolves to plain exercises.
        val left=adc.unlinked("d");assertEquals(listOf("A1",null,"A2",null),left.map{Supersets(left).tag(it)})
        assertTrue(left.unlinked("c").all{it.group==null})
        // A second group is B.
        val two=adc.unlinked("c").linked("c","b")
        assertEquals(listOf("A1","A2","B1","B2"),two.map{Supersets(two).tag(it)})
        // Removing a member from a pair leaves no lonely superset behind.
        assertTrue(two.filterNot{it.id=="a"}.tidyGroups().first{it.id=="d"}.group==null)
    }
    @Test fun scoreCardBestSetTotalsAndDuration(){
        val sets=listOf(SetRow("s1","20","5",done=true),SetRow("s2","22.5","3",done=true),SetRow("s3","22.5","4",done=true),SetRow("s4","30","1",done=false))
        val x=Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=sets)
        assertEquals("s3",x.bestSet()!!.id)
        // A record-holding set is the one shown, even when another set is heavier.
        assertEquals("s1",x.bestSet(setOf("s1"))!!.id)
        val s=Session(name="A",started=1_000,ended=61_000,exercises=listOf(x))
        assertEquals(20*5+22.5*3+22.5*4,s.lifted(),0.001)
        val b=Book(sessions=listOf(s))
        assertEquals(60_000L,b.duration(s))
        assertTrue("s3" in b.recordSets()||"s1" in b.recordSets())
        assertNull(Occurrence(exerciseId=e.id,name=e.name,equipment=e.equipment,sets=listOf(SetRow(weight="5",reps="5"))).bestSet())
    }
    @Test fun sixWeeksCountWorkoutsPerWeek(){
        val zone=java.time.ZoneOffset.UTC
        fun at(d:String)=java.time.LocalDate.parse(d).atStartOfDay(zone).toInstant().toEpochMilli()+3_600_000
        val now=at("2026-11-30") // a Monday
        val b=Book(sessions=listOf(at("2026-11-30"),at("2026-11-29"),at("2026-11-23"),at("2026-11-24"),at("2026-10-19"),at("2026-10-01")).map{Session(name="w",started=it,exercises=emptyList())})
        val w=b.weekly(now,zone)
        assertEquals(6,w.size)
        assertEquals(java.time.LocalDate.parse("2026-10-26"),w.first().first)
        assertEquals(listOf(0,0,0,0,3,1),w.map{it.second})
    }
    @Test fun exerciseOrderAndPartsSurviveSaving(){
        val list=classics()
        assertEquals("Bench press",list.ordered(Sort.Name).first().name)
        assertEquals(listOf("Chest","Chest"),list.ordered(Sort.Part).take(2).map{it.part})
        assertEquals(list,list.ordered(Sort.Manual))
        val moved=list.moved("classic-0","classic-2"){it.id}
        assertEquals(listOf("classic-1","classic-2","classic-0"),moved.take(3).map{it.id})
        // Old saves without body parts take the classic's part.
        val legacy=org.json.JSONObject(Codec.encode(Book(exercises=list))).apply{val a=getJSONArray("exercises");for(k in 0 until a.length())a.getJSONObject(k).remove("part")}.toString()
        assertFalse(legacy.contains("\"part\""))
        assertEquals(list.map{it.part},Codec.decode(legacy).exercises.map{it.part})
        val linked=listOf(o,o.copy(id="two")).linked(o.id,"two")
        val b=Book(sessions=listOf(Session(name="S",exercises=linked)))
        assertEquals(b,Codec.decode(Codec.encode(b)))
    }
}
