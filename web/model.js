// The persisted book follows Android's Codec version 1. IDs describe occurrences, not names.
export const id = () => globalThis.crypto.randomUUID();
export const clone = x => structuredClone(x);
// Android's JSONObject.put(key, null) omits optional keys; explicit JSON null breaks getLong.
export const encode = (book,space=0) => JSON.stringify(book,(_key,value)=>value===null?undefined:value,space);
export const equipment = ['Body weight', 'Dumbbell', 'Barbell', 'Other'];
export const parts = ['Chest', 'Back', 'Shoulders', 'Arms', 'Legs', 'Core', 'Other'];
export const classics = () => ['Bench press|Barbell|Chest','Squat|Barbell|Legs','Deadlift|Barbell|Back','Overhead press|Barbell|Shoulders','Row|Dumbbell|Back','Bicep curl|Dumbbell|Arms','Skull crusher|Dumbbell|Arms','Lateral raise|Dumbbell|Shoulders','Pull-up|Body weight|Back','Push-up|Body weight|Chest','Lunge|Dumbbell|Legs','Plank|Body weight|Core','Leg press|Other|Legs','Lat pulldown|Other|Back'].map((s,i) => {const [name,equipment,part]=s.split('|');return {id:`classic-${i}`,name,equipment,part};});
export const freshBook = () => ({version:1,exercises:classics(),workouts:[],sessions:[],active:null,rest:true});
export const kg = v => typeof v === 'string' && v.trim() !== '' && /^\d+(?:[.,]\d*)?$/.test(v) && Number.isFinite(Number(v.replace(',','.'))) && Number(v.replace(',','.')) <= 10000 ? Number(v.replace(',','.')) : null;
export const reps = v => typeof v === 'string' && /^\d+$/.test(v) && Number(v)>=1 && Number(v)<=10000 ? Number(v) : null;
export const valid = r => kg(r.weight)!==null && reps(r.reps)!==null;
export const num = n => Number(n.toFixed(1)).toString();
export const label = r => `${kg(r.weight)===null?'–':num(kg(r.weight))}kg×${reps(r.reps)??'–'}`;
export const touched = r => r.manualWeight || r.manualReps || r.done;
export const setRow = (weight='',repsValue='') => ({id:id(),weight,reps:repsValue,done:false,previous:'',manualWeight:false,manualReps:false});
export const ordinal = (rows,o) => rows.filter(x=>x.exercise===o.exercise).findIndex(x=>x.id===o.id);
export function earlier(book,exercise,ord=0,before=Infinity,skip=null) {
  return book.sessions.filter(s=>s.id!==skip && s.started<before).sort((a,b)=>b.started-a.started).map(s=>{const os=s.exercises.filter(o=>o.exercise===exercise);return os[ord]??os.at(-1);}).filter(Boolean);
}
export function lastSet(book,exercise,ord,index,before=Infinity,skip=null,done=true) {
  return earlier(book,exercise,ord,before,skip).map(o=>o.sets[index]).find(r=>r && valid(r) && (!done || r.done));
}
export function fill(book,o,rows,shape=o.sets,before=Infinity,skip=null) {
  return shape.map((r,i)=>{const prev=lastSet(book,o.exercise,ordinal(rows,o),i,before,skip)??lastSet(book,o.exercise,ordinal(rows,o),i,before,skip,false);return {...setRow((prev??r).weight,(prev??r).reps),previous:prev?label(prev):''};});
}
export function occurrence(book,e,rows=[],skip=null,before=Infinity) {
  const o={id:id(),exercise:e.id,name:e.name,equipment:e.equipment,group:null,sets:Array.from({length:3},()=>setRow(e.equipment==='Body weight'?'0':''))};
  const shape=earlier(book,e.id,rows.filter(x=>x.exercise===e.id).length,before,skip).find(o=>o.sets.length)?.sets;
  if(shape) o.sets=fill(book,o,[...rows,o],shape,before,skip);
  return o;
}
// Capture the follower run at editor entry: later keystrokes must not stop at the edited row.
// Keep each planned increase intact. Capture the original run on focus so
// that the first digit typed never changes which rows the second digit fills.
export function followers(o,index,field) {
  const result=[],base=o.sets[index]?.[field];
  for(const row of o.sets.slice(index+1)){
    if(touched(row))break;
    const value=row[field];
    if(field&&value&&(!base||Number(value.replace(',','.'))!==Number(base.replace(',','.'))))break;
    result.push(row.id);
  }
  return result;
}
export function lastComment(book,exercise,ord,before,skip){
  return earlier(book,exercise,ord,before,skip).find(o=>o.comment?.trim())?.comment||'';
}
export function copyPrevious(o,index,last,live=true){
  if(!last?.done||!valid(last))return;
  const row=o.sets[index];
  if(kg(row.weight)===kg(last.weight)&&reps(row.reps)===reps(last.reps))return;
  const old=clone(o.sets);
  for(const field of ['weight','reps'])editValue(o,index,field,last[field],followers(o,index,live?field:null));
  if(!old[index].done||!valid(old[index]))return;
  return old.flatMap((before,i)=>{
    const after=clone(o.sets[i]);
    return JSON.stringify(before)===JSON.stringify(after)?[]:[{before,after}];
  });
}
export function undoCopy(o,changes){
  if(!changes.length)return;
  const [source,...followers]=changes;
  const current=o.sets.find(r=>r.id===source.after.id);
  if(!current||Object.keys(source.after).some(k=>current[k]!==source.after[k]))return;
  Object.assign(current,source.before);
  for(const {before,after} of followers){
    const row=o.sets.find(r=>r.id===after.id);
    if(!row||row.done)continue;
    if(!row.manualWeight&&row.weight===after.weight)row.weight=before.weight;
    if(!row.manualReps&&row.reps===after.reps)row.reps=before.reps;
  }
}
export function editValue(o,index,field,value,follow=followers(o,index),manual=true) {
  o.sets[index][field]=value;o.sets[index][field==='weight'?'manualWeight':'manualReps']=manual;
  for(const r of o.sets) if(follow.includes(r.id) && !touched(r)) r[field]=value;
}
export function requireReady(w) {
  if(!w.name.trim() || !w.exercises.length || w.exercises.some(o=>!o.sets.length)) throw Error('Name the workout and add an exercise with at least one set.');
}

export function start(book,w,now=Date.now(),again=false) {
  if(book.active) throw Error('Continue or finish your current workout first.');
  requireReady(w);
  const s={id:id(),template:again?(w.template??null):w.id,name:w.name,started:now,ended:null,last:null,exercises:clone(w.exercises)};
  const prev=book.sessions.filter(s=>s.template===w.id).sort((a,b)=>b.started-a.started)[0];
  s.exercises.forEach(o=>{
    delete o.comment;
    const shape=prev?.exercises.find(x=>x.id===o.id)?.sets;
    o.sets=again?o.sets.map(r=>({...setRow(r.weight,r.reps),previous:label(r)})):fill(book,o,s.exercises,shape?.length?shape:earlier(book,o.exercise,ordinal(s.exercises,o),now+1).find(x=>x.sets.length)?.sets??o.sets,now+1);
  });
  book.sessions.push(s);book.active=s.id;return s;
}
export const complete = s => s.exercises.length>0 && s.exercises.every(o=>o.sets.length>0 && o.sets.every(r=>r.done&&valid(r)));
export const volume = s => s.exercises.reduce((n,o)=>n+o.sets.filter(r=>r.done&&valid(r)).reduce((n,r)=>n+kg(r.weight)*reps(r.reps),0),0);
export const estimate = r => kg(r.weight)*(reps(r.reps)===1?1:1+reps(r.reps)/30);
export function records(book,exercise) {
  const rows=book.sessions.toSorted((a,b)=>b.started-a.started).flatMap(s=>s.exercises.filter(o=>o.exercise===exercise).flatMap(o=>o.sets.filter(r=>r.done&&valid(r)).map(r=>({s,o,r}))));
  const best = score => rows.reduce((a,b)=>!a||score(b.r)>score(a.r)?b:a,null);
  return {heaviest:rows.reduce((a,b)=>!a||kg(b.r.weight)>kg(a.r.weight)||(kg(b.r.weight)===kg(a.r.weight)&&reps(b.r.reps)>reps(a.r.reps))?b:a,null),volume:best(r=>kg(r.weight)*reps(r.reps)),estimate:best(estimate),rows};
}
// Match Android's score card. A record for volume or estimated 1RM outranks
// a heavier set from the same workout that holds no current record.
export function historyScore(occurrence,records) {
  const holders=new Set([records.heaviest,records.volume,records.estimate].map(x=>x?.r));
  const rows=occurrence.sets.filter(r=>r.done&&valid(r))
    .sort((a,b)=>kg(b.weight)-kg(a.weight)||reps(b.reps)-reps(a.reps));
  const record=rows.find(row=>holders.has(row));
  return {best:record??rows[0],holder:!!record};
}
export function duration(book,session,now=Date.now()) {
  const end=session.ended??(session.id===book.active?now:session.last);
  return end==null?null:Math.max(0,end-session.started);
}

export function groups(rows) {
  const live=[...new Set(rows.map(o=>o.group).filter(g=>g && rows.filter(o=>o.group===g).length>1))];
  return o=>{const i=live.indexOf(o.group);return i<0?null:{index:i,tag:`${String.fromCharCode(65+i)}${rows.filter(x=>x.group===o.group).findIndex(x=>x.id===o.id)+1}`};};
}
export function normalizeGroups(rows) {for(const o of rows) if(o.group && rows.filter(x=>x.group===o.group).length<2)o.group=null;}
export function link(rows,source,target) {
  const s=rows.find(o=>o.id===source),t=rows.find(o=>o.id===target);if(!s||!t||s===t)return;
  if(s.group && s.group===t.group){t.group=null;normalizeGroups(rows);return;}
  s.group??=id();t.group=s.group;rows.splice(rows.indexOf(t),1);rows.splice(rows.findLastIndex(o=>o.group===s.group)+1,0,t);normalizeGroups(rows);
}
export function move(rows,index,delta) {const target=index+delta;if(target>=0&&target<rows.length)rows.splice(target,0,rows.splice(index,1)[0]);}
export function week(time) {const d=new Date(time);d.setHours(0,0,0,0);d.setDate(d.getDate()-((d.getDay()+6)%7));return `${d.getFullYear()}-${String(d.getMonth()+1).padStart(2,'0')}-${String(d.getDate()).padStart(2,'0')}`;}
export const status = (book,s) => book.active===s.id?'In progress':complete(s)?'Completed':'Partial';
export function timestamp(t) {const d=new Date(t),offset=-d.getTimezoneOffset(),sign=offset>=0?'+':'-',pad=n=>String(Math.abs(n)).padStart(2,'0');return `${d.getFullYear()}-${pad(d.getMonth()+1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}${sign}${pad(Math.trunc(offset/60))}:${pad(offset%60)}`;}
export function csv(book,sessions=book.sessions) {
  const rows=[['Session ID','Workout','Started','Ended','Status','Exercise order','Exercise ID','Exercise','Equipment','Superset','Set','Weight (kg)','Reps','Completed']];
  for(const s of sessions){const a=[s.id,s.name,timestamp(s.started),s.ended==null?'':timestamp(s.ended),status(book,s)],g=groups(s.exercises);if(!s.exercises.length)rows.push([...a,...Array(9).fill('')]);s.exercises.forEach((o,i)=>{const b=[...a,i+1,o.exercise,o.name,o.equipment,g(o)?.tag??''];if(!o.sets.length)rows.push([...b,'','','','']);o.sets.forEach((r,j)=>rows.push([...b,j+1,kg(r.weight)??r.weight,reps(r.reps)??r.reps,r.done]));});}
  return '\uFEFF'+rows.map(row=>row.map(v=>{let s=String(v);if(/^[\t\r]|^\s*[=+\-@]/.test(s))s="'"+s;return '"'+s.replaceAll('"','""')+'"';}).join(',')).join('\r\n')+'\r\n';
}
// Strict validation before replacing a book, including imported Android Codec saves.
export function decode(raw) {
  const b=typeof raw==='string'?JSON.parse(raw):clone(raw);
  const require=(v,m)=>{if(!v)throw Error(m);};
  require(b && b.version===1,'Unsupported backup version. Expected Sir KG version 1.');
  const text=(s)=>typeof s==='string' && s.length<=20000;
  const identifier=s=>typeof s==='string' && s.length>0 && s.length<200 && /^[A-Za-z0-9_.:-]+$/.test(s) && !['__proto__','prototype','constructor'].includes(s);
  const list=(a,m)=>{require(Array.isArray(a)&&a.length<=100000,`Invalid ${m}.`);require(new Set(a.map(x=>x?.id)).size===a.length,`Duplicate IDs in ${m}.`);};
  list(b.exercises,'catalogue');list(b.workouts,'workouts');list(b.sessions,'sessions');
  b.exercises.forEach(e=>{require(identifier(e.id)&&text(e.name)&&equipment.includes(e.equipment),'Invalid exercise.');e.part=parts.includes(e.part)?e.part:classics().find(x=>x.id===e.id)?.part??'Other';});
  const rows=xs=>{list(xs,'exercise occurrences');xs.forEach(o=>{require(identifier(o.id)&&identifier(o.exercise)&&text(o.name)&&equipment.includes(o.equipment),'Invalid workout exercise.');require(o.group==null||identifier(o.group),'Invalid superset.');o.group??=null;if(o.comment!=null)require(text(o.comment),'Invalid exercise comment.');list(o.sets,'sets');o.sets.forEach(r=>{require(identifier(r.id)&&text(r.weight)&&text(r.reps)&&typeof r.done==='boolean','Invalid set.');r.previous=text(r.previous)?r.previous:'';r.manualWeight=typeof r.manualWeight==='boolean'?r.manualWeight:r.weight!=='';r.manualReps=typeof r.manualReps==='boolean'?r.manualReps:r.reps!=='';});});normalizeGroups(xs);};
  const time=t=>Number.isSafeInteger(t)&&t>=0&&t<=8640000000000000;
  b.workouts.forEach(w=>{require(identifier(w.id)&&text(w.name),'Invalid workout.');rows(w.exercises);});
  b.sessions.forEach(s=>{require(identifier(s.id)&&text(s.name)&&time(s.started)&&(s.ended==null||(time(s.ended)&&s.ended>=s.started))&&(s.last==null||time(s.last)),'Invalid session timestamp or name.');require(s.template==null||identifier(s.template),'Invalid template reference.');s.template??=null;s.ended??=null;s.last??=null;rows(s.exercises);});
  b.active??=null;require(b.active===null||b.sessions.some(s=>s.id===b.active&&s.ended===null),'Active session is missing or already ended.');b.rest=typeof b.rest==='boolean'?b.rest:true;return b;
}
