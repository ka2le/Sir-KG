import {test} from 'node:test';
import assert from 'node:assert/strict';
import * as M from '../model.js';
const workout=b=>{const w={id:M.id(),name:'Upper',exercises:[M.occurrence(b,b.exercises[0])]};b.workouts.push(w);return w;};
test('new workout: blank rows propagate by column and stop at any touched row',()=>{
  const b=M.freshBook(),o=workout(b).exercises[0];assert.equal(o.sets[0].weight,'');
  M.editValue(o,0,'weight','20');assert.deepEqual(o.sets.map(r=>r.weight),['20','20','20']);
  M.editValue(o,1,'reps','6');M.editValue(o,0,'weight','25');assert.deepEqual(o.sets.map(r=>r.weight),['25','20','20']);
  assert.equal(o.sets[2].manualWeight,false);assert.equal(o.sets[2].reps,'6');
});
test('captured followers continue through successive input keystrokes, completed rows are protected',()=>{
  const o=workout(M.freshBook()).exercises[0],follow=M.followers(o,0);M.editValue(o,0,'weight','2',follow);M.editValue(o,0,'weight','24.5',follow);assert.equal(o.sets[2].weight,'24.5');o.sets[1].done=true;M.editValue(o,0,'weight','30');assert.equal(o.sets[2].weight,'24.5');
});
test('history follows set position across workouts and unfinished recent values do not hide completed values',()=>{
  const b=M.freshBook(),w=workout(b),s=M.start(b,w,1000);s.exercises[0].sets[0]={...M.setRow('40','7'),done:true};s.exercises[0].sets[1]={...M.setRow('30','9'),done:true};s.ended=2000;b.active=null;
  const newer=M.start(b,w,3000);newer.exercises[0].sets[0]=M.setRow('99','1');newer.ended=4000;b.active=null;
  const other={id:M.id(),name:'Push',exercises:[M.occurrence(b,b.exercises[0])]};const next=M.start(b,other,5000);assert.equal(next.exercises[0].sets[0].weight,'40');assert.equal(next.exercises[0].sets[1].reps,'9');assert.equal(next.exercises[0].sets[0].manualWeight,false);assert.equal(w.exercises[0].sets[0].weight,'');
});
test('train again preserves session values and superset order while resetting completion',()=>{
  const b=M.freshBook(),w=workout(b);w.exercises.push(M.occurrence(b,b.exercises[1]));M.link(w.exercises,w.exercises[0].id,w.exercises[1].id);const s=M.start(b,w,1000);s.exercises[0].sets[0]={...M.setRow('12.5','4'),done:true};s.ended=2000;b.active=null;const next=M.start(b,s,3000,true);assert.equal(next.exercises[0].sets[0].weight,'12.5');assert.equal(next.exercises[0].sets[0].done,false);assert.equal(M.groups(next.exercises)(next.exercises[1]).tag,'A2');assert.notEqual(s.exercises[0].sets[0].id,next.exercises[0].sets[0].id);
});
test('records exclude invalid and unchecked rows; Epley uses actual load for one rep',()=>{
  const b=M.freshBook(),w=workout(b),s=M.start(b,w,1000);s.exercises[0].sets=[{...M.setRow('100','1'),done:true},{...M.setRow('80','10'),done:true},{...M.setRow('999','3'),done:false},{...M.setRow('110','2.5'),done:true}];const r=M.records(b,b.exercises[0].id);assert.equal(r.heaviest.r.weight,'100');assert.equal(r.volume.r.weight,'80');assert.equal(r.estimate.r.weight,'80');assert.equal(M.estimate(r.heaviest.r),100);assert.equal(M.volume(s),900);s.exercises[0].sets[1].done=false;assert.equal(M.records(b,b.exercises[0].id).estimate.r.weight,'100');
});
test('superset linking moves target adjacent and dissolves a singleton on unlink',()=>{
  const b=M.freshBook(),w=workout(b);w.exercises.push(...b.exercises.slice(1,4).map(e=>M.occurrence(b,e)));const [a,,c]=w.exercises;M.link(w.exercises,a.id,c.id);assert.equal(w.exercises[1].id,c.id);assert.equal(M.groups(w.exercises)(c).tag,'A2');M.link(w.exercises,a.id,c.id);assert.equal(a.group,null);assert.equal(c.group,null);
});
test('backup round trip retains active session, drafts, zero load, groups, manual values and rest timestamp',()=>{
  const b=M.freshBook(),w=workout(b),s=M.start(b,w,1000);s.last=1500;s.exercises[0].sets[0]={...M.setRow('0','8'),done:true,manualWeight:true};assert.deepEqual(M.decode(JSON.stringify(b)),b);
});
test('encoded backup omits Android nullable keys and decodes to the same web book',()=>{
  const b=M.freshBook(),s=M.start(b,workout(b),1000);s.template=null;
  const raw=M.encode(b),encoded=JSON.parse(raw);
  assert.equal(Object.hasOwn(encoded.sessions[0],'ended'),false);
  assert.equal(Object.hasOwn(encoded.sessions[0],'last'),false);
  assert.equal(Object.hasOwn(encoded.sessions[0],'template'),false);
  assert.equal(Object.hasOwn(encoded.sessions[0].exercises[0],'group'),false);
  assert.deepEqual(M.decode(raw),b);
});
test('invalid backups fail before replacement; legacy Android manual flags default conservatively',()=>{
  const b=M.freshBook(),w=workout(b);w.exercises[0].sets[0].weight='20';delete w.exercises[0].sets[0].manualWeight;assert.equal(M.decode(JSON.stringify(b)).workouts[0].exercises[0].sets[0].manualWeight,true);assert.throws(()=>M.decode('{broken'));assert.throws(()=>M.decode({...b,version:2}));assert.throws(()=>M.decode({...b,active:'missing'}));const invalid=M.clone(b);invalid.workouts.push(M.clone(w));assert.throws(()=>M.decode(invalid),/Duplicate IDs/);
});
test('imported IDs cannot collide with object properties used by selection recovery',()=>{
  for(const name of ['__proto__','constructor','prototype']){
    const b=M.freshBook();b.exercises[0].id=name;assert.throws(()=>M.decode(b),/Invalid exercise/);
  }
});
test('imported identifiers cannot inject markup into training controls',()=>{
  const b=M.freshBook();b.exercises[0].id='classic-0" onclick="alert(1)';assert.throws(()=>M.decode(b),/Invalid exercise/);
});
test('CSV shares Android columns, uses offset timestamps, escapes names and neutralizes spreadsheet formulas',()=>{
  const b=M.freshBook(),w=workout(b),s=M.start(b,w,1000);s.name='=SUM(1,2)\n"heavy"';const out=M.csv(b);assert.ok(out.startsWith('\uFEFF"Session ID","Workout","Started","Ended","Status"'));assert.ok(out.includes('"\'=SUM(1,2)\n""heavy"""'));assert.ok(out.includes('"Weight (kg)","Reps","Completed"'));assert.match(out,/[+-]\d\d:\d\d/);assert.ok(out.includes('"In progress"'));assert.equal(M.kg('0'),0);assert.equal(M.kg('1,5'),1.5);assert.equal(M.kg(' '),null);assert.equal(M.reps('2.5'),null);
});
test('history prioritizes records and stops counting an interrupted inactive session',()=>{
  const b=M.freshBook(),w=workout(b),past=M.start(b,w,100);
  const [heavy,volume]=past.exercises[0].sets;
  Object.assign(heavy,{weight:'45',reps:'1',done:true});
  Object.assign(volume,{weight:'35',reps:'20',done:true});
  past.last=300;
  assert.equal(M.duration(b,past,500),400);
  b.active=null;
  const next=M.start(b,w,1000);
  Object.assign(next.exercises[0].sets[0],{weight:'55',reps:'1',done:true});
  const score=M.historyScore(past.exercises[0],M.records(b,b.exercises[0].id));
  assert.equal(score.best,volume);
  assert.equal(score.holder,true);
  assert.equal(M.duration(b,past,1250),200);
  assert.equal(M.duration(b,{...past,last:null},1250),null);
});
test('switching interface languages preserves names, snapshots, CSV and encoded data',async()=>{
  const L=await import('../assets/language.js');
  const b=M.freshBook(),s=M.start(b,workout(b)),bench=b.exercises[0];
  const saved=M.encode(b),csv=M.csv(b);
  assert.equal(L.locale,'en-GB');
  L.setLanguage('sv');
  assert.equal(L.displayName(bench),'Bänkpress');
  assert.equal(L.displayName(s.exercises[0]),'Bänkpress');
  assert.equal(L.displayName({...bench,id:'custom'}),'Bench press');
  assert.equal(L.displayName({...bench,name:'Press A'}),'Press A');
  assert.equal(L.category('Back'),'Rygg');
  assert.equal(L.t('Back'),'Tillbaka');
  assert.equal(L.decimal('42.5'),'42,5');
  assert.equal(M.encode(b),saved);
  assert.equal(M.csv(b),csv);
  L.setLanguage('en');
  assert.equal(L.displayName(bench),'Bench press');
});

test('live fills respect weight progressions and undo leaves later edits alone',()=>{
  const o={sets:['40','40.0','','45','40'].map(w=>M.setRow(w,'8'))};
  o.sets[0].done=true;
  const patch=M.copyPrevious(o,0,{...M.setRow('42','9'),done:true});
  assert.deepEqual(o.sets.map(r=>r.weight),['42','42','42','45','40']);
  o.sets[1].weight='44';o.sets[1].manualWeight=true;
  o.sets[2].done=true;
  M.undoCopy(o,patch);
  assert.equal(o.sets[1].reps,'8');
  assert.equal(o.sets[2].reps,'9');
  assert.deepEqual(o.sets.map(r=>r.weight),['40','44','42','45','40']);
});
test('comments survive a backup and stay with the earlier exercise',()=>{
  const b=M.freshBook(),w=workout(b),past=M.start(b,w,1000);
  past.exercises[0].comment='Slow down';past.ended=2000;b.active=null;
  const fresh=M.start(b,past,3000,true),id=fresh.exercises[0].exercise;
  assert.equal(fresh.exercises[0].comment,undefined);
  assert.equal(M.lastComment(M.decode(M.encode(b)),id,0,3000,fresh.id),'Slow down');
});

test('copy recovery never undoes a new check or replaces an edited source',()=>{
  const row=M.setRow(),o={sets:[row]},prior={...M.setRow('30','6'),done:true};
  assert.equal(M.copyPrevious(o,0,prior),undefined);
  assert.equal(row.weight,'30');
  row.done=true;
  const patch=M.copyPrevious(o,0,{...prior,reps:'8'});
  row.done=false;
  M.undoCopy(o,patch);
  assert.equal(row.reps,'8');
});
