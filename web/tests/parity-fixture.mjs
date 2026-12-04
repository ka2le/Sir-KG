import * as M from '../model.js';
import {writeFile} from 'node:fs/promises';
export function fixture(){
  const b=M.freshBook(),w={id:'reference-workout',name:'Upper A',exercises:[]};
  for(const name of ['Bench press','Row']){const e=b.exercises.find(e=>e.name===name),o=M.occurrence(b,e,w.exercises);o.sets.forEach(r=>{r.weight=name==='Row'?'18':'40';r.reps='8';});w.exercises.push(o);}
  M.link(w.exercises,w.exercises[0].id,w.exercises[1].id);b.workouts.push(w);
  const past=M.start(b,w,Date.now()-86400000*2);past.exercises.forEach(o=>o.sets.forEach(r=>r.done=true));past.ended=past.started+1800000;b.active=null;
  return b;
}
if(process.argv[2])await writeFile(process.argv[2],M.encode(fixture(),2));
