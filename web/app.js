import * as M from './model.js?v=20270101b';

import {setLanguage, sv, locale, t, category, displayName, decimal} from './assets/language.js';

const LANGUAGE='sir-kg.web.language.v1';
try { setLanguage(localStorage.getItem(LANGUAGE)); } catch { /* Still usable in English. */ }
const KEY='sir-kg.web.book.v1',UIKEY='sir-kg.web.view.v1';
const app=document.querySelector('#app'),notice=document.querySelector('#notice');
const esc=x=>String(x??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
function weekLabel(key){
  const d=new Date(key+'T12:00:00');
  return sv?d.getDate()+'/'+(d.getMonth()+1):shortDate(d);
}
function weekRange(key){
  const d=new Date(key+'T12:00:00'),start=shortDate(d);
  d.setDate(d.getDate()+6);
  return start+' – '+shortDate(d);
}
const elapsed=t=>{const s=Math.max(0,Math.floor(t/1000));return s>=3600?`${Math.floor(s/3600)}:${String(Math.floor(s/60)%60).padStart(2,'0')}:${String(s%60).padStart(2,'0')}`:`${Math.floor(s/60)}:${String(s%60).padStart(2,'0')}`;};
const shortDate=t=>new Date(t).toLocaleDateString(locale,{day:'numeric',month:'short'});
const nativeDate=t=>new Date(t).toLocaleDateString(locale,{weekday:'short',day:'numeric',month:'short',year:'numeric'}).replace(',','')+', '+new Date(t).toLocaleTimeString(locale,{hour:'2-digit',minute:'2-digit'});
const nativeMinutes=t=>{const m=Math.max(0,Math.floor(t/60000));return m<60?`${m} min`:`${Math.floor(m/60)} h ${String(m%60).padStart(2,'0')} min`;};
const nativeKilos=n=>Math.round(n).toLocaleString('en-GB').replaceAll(',',' ')+' kg';
let book=M.freshBook(),ui={tab:'workouts',page:null,query:'',sort:'manual',week:null},error='',blocked=false,unreadable=false,conflict=false;
let focusSet=null;
const copies=new Map();
let lastRaw=null,undo=null,pendingImport=null,editing=null,drag=null,rendering=false;
try {lastRaw=localStorage.getItem(KEY);if(lastRaw)book=M.decode(lastRaw);}
catch(e){blocked=true;unreadable=true;error=()=>`${t('Training data could not be opened. The original is kept.')} ${e.message}`;}
// View preferences are disposable; damage here must never make a valid training book unreadable.
try {const saved=JSON.parse(localStorage.getItem(UIKEY)||'null');if(saved&&['workouts','exercises','history'].includes(saved.tab))ui={...ui,...saved};}catch{/* Retain the default view and the intact training book. */}
ui.help=false;
ui.historyMenu=!!(window.history.state?.route?.historyMenu&&!ui.page&&ui.tab==='history');
ui.languageOpen=ui.historyMenu&&!!window.history.state.route.languageOpen;
const getObject=()=>ui.page?.type==='workout'?book.workouts.find(x=>x.id===ui.page.id):ui.page?.type==='session'?book.sessions.find(x=>x.id===ui.page.id):null;
function saveUI(){try{localStorage.setItem(UIKEY,JSON.stringify(ui));}catch{/* Book recovery still remains available. */}}
function save(){try{if(blocked)return false;const current=localStorage.getItem(KEY);if(current!==lastRaw){blocked=true;conflict=true;error=()=>t('Training changed in another tab. Reload its latest version before editing here.');return false;}const raw=M.encode(book);localStorage.setItem(KEY,raw);lastRaw=raw;error='';return true;}catch(e){error=()=>`${t('Training could not be saved in this browser. Keep this page open, retry saving or download a JSON backup.')} ${e.message}`;return false;}}
function change(fn,{redraw=true}={}){if(blocked){render();return false;}try{fn();save();if(redraw)render();else showError();return true;}catch(e){toast(t(e.message));return false;}}
function toast(message){notice.textContent=message;notice.classList.add('visible');clearTimeout(toast.timer);toast.timer=setTimeout(()=>notice.classList.remove('visible'),4500);}
function removeWithUndo(message,remove,restore){if(change(remove)){undo={message,restore};render();}}
const viewKey=()=>ui.picker?`chooser:${ui.page?.type}:${ui.page?.id}`:ui.page?`${ui.page.type}:${ui.page.id||''}`:ui.tab;
function rememberScroll(){ui.scrolls??={};ui.scrolls[viewKey()]=window.scrollY;}
function navigate(page,tab=ui.tab){rememberScroll();editing=null;ui={...ui,page,tab,link:null,picker:null,historyMenu:false,languageOpen:false};saveUI();render();window.scrollTo(0,ui.scrolls?.[viewKey()]||0);}
function openDetail(page,tab=ui.tab){ui.trail??=[];ui.trail.push({page:ui.page,tab:ui.tab});navigate(page,tab);}
// Browser Back follows the same nested screens as the app's Back action.
let routeReady=false,routeApplying=false,routePending=false,routeReplace=false,routeKeys=[],routeLast='';
const routeKey=()=>ui.page?viewKey():ui.historyMenu?'history-options':'home';
const routeSnapshot=()=>M.clone({page:ui.page,tab:ui.tab,historyMenu:ui.historyMenu,languageOpen:ui.languageOpen,picker:ui.picker,trail:ui.trail,returnTo:ui.returnTo,customOrigin:ui.customOrigin});
function routeState(){return {sirKgNavigation:true,keys:[...routeKeys],route:routeSnapshot()};}
function syncRoute(){
  if(routeApplying||routePending)return;
  const key=routeKey();
  if(!routeReady){
    window.history.scrollRestoration='manual';
    if(window.history.state?.sirKgNavigation)routeKeys=[...window.history.state.keys];
    else if(ui.page){const route={...routeSnapshot(),page:null,picker:null,trail:[],customOrigin:null};window.history.replaceState({sirKgNavigation:true,keys:['home'],route},'');routeKeys=['home',key];window.history.pushState(routeState(),'');}
    else routeKeys=['home'];
    routeKeys[routeKeys.length-1]=key;routeReady=true;routeLast=key;window.history.replaceState(routeState(),'');return;
  }
  if(key!==routeLast){
    const previous=routeKeys.lastIndexOf(key,routeKeys.length-2);
    if(previous>=0){routePending=true;routeLast=key;window.history.go(previous-routeKeys.length+1);return;}
    if(routeReplace){routeKeys[routeKeys.length-1]=key;routeReplace=false;window.history.replaceState(routeState(),'');}
    else {routeKeys.push(key);window.history.pushState(routeState(),'');}
    routeLast=key;
  }else window.history.replaceState(routeState(),'');
}
window.addEventListener('popstate',event=>{
  if(!event.state?.sirKgNavigation)return;
  const keys=[...event.state.keys];
  if(routePending){routePending=false;routeKeys=keys;routeLast=routeKey();window.history.replaceState(routeState(),'');return;}
  const opened=document.querySelector('details.menu[open]');
  if(editing||(opened&&!ui.historyMenu)||ui.link){
    if(editing){document.activeElement?.blur();closeTape();}else if(opened)opened.open=false;else {ui.link=null;routeApplying=true;render();routeApplying=false;}
    routeKeys=[...keys,routeKey()];window.history.pushState(routeState(),'');return;
  }
  const leavingMenu=ui.historyMenu;
  rememberScroll();routeApplying=true;
  if(ui.customOrigin&&ui.page?.type==='exercise')back();
  else {ui={...ui,...event.state.route};closeTape();render();window.scrollTo(0,ui.scrolls?.[viewKey()]||0);}
  if(leavingMenu)document.getElementById('history-options')?.focus({preventScroll:true});
  if(ui.historyMenu)document.querySelector('[data-action="data"]')?.focus({preventScroll:true});
  routeApplying=false;routeKeys=keys;routeLast=routeKey();window.history.replaceState(routeState(),'');saveUI();
});
function button(text,action,attrs='',cls=''){return `<button type="button" class="${cls}" data-action="${action}" ${attrs}>${text}</button>`;}
function option(values,selected){return values.map(x=>`<option value="${esc(x)}" ${x===selected?'selected':''}>${esc(x)}</option>`).join('');}
const plate='<svg aria-hidden="true" viewBox="0 0 24 24"><circle cx="12" cy="12" r="9"/><circle cx="12" cy="12" r="2"/><path d="M8 6q4-3 8 0M18 11q1 5-4 7M7 18q-5-2-4-7"/></svg>';
const medal='<svg class="medal" aria-hidden="true" viewBox="0 0 24 24"><path fill="#5f9ceb" d="M3.5.5h6L14.2 11.5 9.8 13.2Z"/><path fill="#8cc4ff" d="M20.5.5h-6L9.8 11.5 14.2 13.2Z"/><circle cx="12" cy="16.2" r="6.8" fill="#eaf3ff" stroke="#3d6fb8" stroke-width="1.3"/><path stroke="#0e131b" stroke-width="1.4" d="M9.4 16.2h5.2m-5.2-1.9v3.8m5.2-3.8v3.8"/></svg>';
function setFigure(row){const text=M.label(row),size=text.length>12?'font-size:10px':text.length>10?'font-size:12px':'';return `<span class="set-figure" style="${size}">${esc(M.kg(row.weight)===null?'–':decimal(M.num(M.kg(row.weight))))}<small>kg</small><span class="times">×</span>${M.reps(row.reps)??'–'}</span>`;}
const glyph=(name)=>`<svg aria-hidden="true" viewBox="0 0 24 24">${({back:'<path d="m14.5 5.5-6.5 6.5 6.5 6.5"/>',pen:'<path d="m15.5 4.5 4 4-10.5 10.5-4.5.5.5-4.5zM13 7l4 4"/>',link:'<rect x="2" y="8" width="12" height="8" rx="4"/><rect x="10" y="8" width="12" height="8" rx="4"/>',body:'<circle cx="12" cy="4.8" r="2.5" fill="currentColor" stroke="none"/><path d="M12 8.6v6m-7-4.4h14m-7 4.4L8.2 21m3.8-6.4 3.8 6.4"/>',kettlebell:'<path d="M7.2 8.2a4.8 4.8 0 0 1 9.6 0l-.4 2.3H7.6Z"/><circle cx="12" cy="15.4" r="6.6" fill="currentColor" stroke="none"/>',clock:'<circle cx="12" cy="13.5" r="8"/><path d="M10 3h4m-2 0v2.5m0 8V9m0 4.5 3 1.5"/>',barbell:'<path d="M1 12h22M5 5v14M19 5v14M8 8v8M16 8v8"/>',go:'<path d="m5 6 6 6-6 6m7-12 6 6-6 6"/>',plus:'<path d="M12 3.5v17M3.5 12h17"/>',check:'<path d="M2.6 12.6 5.6 9.6 9.6 13.6 18.4 4.8 21.4 7.8 9.6 19.6Z"/>',bow:'<path d="m3 7 8 4v2l-8 4zm18 0-8 4v2l8 4z"/>',dumbbell:'<path d="M6 12h12M6 6v12M18 6v12M3 9v6M21 9v6"/>',fullscreen:'<path d="M8 3H3v5m13-5h5v5M3 16v5h5m8 0h5v-5"/>',exit:'<path d="M3 8h5V3m8 0v5h5M8 21v-5H3m18 0h-5v5"/>'})[name]||''}</svg>`;
const equipmentGlyph=kit=>glyph(kit==='Barbell'?'barbell':kit==='Body weight'?'body':kit==='Other'?'kettlebell':'dumbbell');
const tool=(name,label,action,attrs='')=>button(glyph(name),action,`aria-label="${esc(label)}" data-help="${esc(label)}" ${attrs}`,'tool');
const fullscreenControl=()=>`${tool(document.fullscreenElement?'exit':'fullscreen',document.fullscreenElement?t('Exit fullscreen'):t('Fullscreen'),'fullscreen','id="fullscreen" aria-describedby="fullscreen-tip"')}<span id="fullscreen-tip" role="tooltip">${document.fullscreenElement?t('Exit fullscreen'):t('Fullscreen')}${t(' · Escape exits')}</span>`;
function menu(items,label=t('Options'),historyMenu=false){
  return `<details class="menu" ${historyMenu&&ui.historyMenu?'open':''}><summary ${historyMenu?'id="history-options"':''} aria-label="${esc(label)}" data-help="${esc(label)}">${plate}</summary><div class="menu-items">${items}</div></details>`;}
function moveButtons(kind,item,index,length,extra=''){return `<span class="moves">${button('↑','move',`data-kind="${kind}" data-id="${item.id}" data-delta="-1" aria-label="${sv?'Flytta':'Move'} ${esc((kind==='workout'?item.name:displayName(item))||'')} ${sv?'upp':'up'}" ${index===0?'disabled':''} ${extra}`)}${button('↓','move',`data-kind="${kind}" data-id="${item.id}" data-delta="1" aria-label="${sv?'Flytta':'Move'} ${esc((kind==='workout'?item.name:displayName(item))||'')} ${sv?'ned':'down'}" ${index===length-1?'disabled':''} ${extra}`)}</span>`;}
function showError(){const el=document.querySelector('#storage-error');if(el){el.hidden=!error;el.innerHTML=error?`<strong>${t('Your training needs attention')}</strong><p>${esc(error())}</p><div class="actions">${button(blocked?t('Reload saved training'):t('Retry saving'),'retry')} ${button(t('Download current JSON'),'backup')} ${unreadable?button(t('Download original file'),'raw'):''}</div>`:'';}}
function render(){
  rendering=true;
  document.documentElement.lang=sv?'sv':'en';
  document.title='Sir KG · '+t('Training');
  const active=book.sessions.find(s=>s.id===book.active),f=document.activeElement,focusId=f?.id,selection=typeof f?.selectionStart==='number'?[f.selectionStart,f.selectionEnd]:null;
  if(ui.page && !getObject() && ui.page.type!=='exercise' && ui.page.type!=='data')ui.page=null;
  app.innerHTML=`<div class="fullscreen-corner">${fullscreenControl()}</div><div id="fullscreen-help" class="screen-help" role="status" hidden></div>
  <main><div id="storage-error" class="error" role="alert" hidden></div>${ui.help?help():''}${undo?`<aside class="undo" role="status">${esc(undo.message)} ${button(t('Undo'),'undo')}</aside>`:''}${page()}</main>
  ${!ui.page?`<footer class="navigation">${active?button(`<span>${t('Continue')} <strong>${esc(active.name||t('Workout'))}</strong></span><span class="mono" data-session-time="${active.started}">${elapsed(Date.now()-active.started)}</span>${glyph('go')}`,'continue',`data-id="${active.id}"`,'continue'):''}<nav aria-label="${t('Training')}">${['workouts','exercises','history'].map(tab=>`<a href="#${tab}" data-tab="${tab}" ${ui.tab===tab?'aria-current="page"':''}>${glyph('bow')}<span>${t(tab[0].toUpperCase()+tab.slice(1))}</span></a>`).join('')}</nav></footer>`:''}`;
  showError();updateFullscreen();
  if(focusId){const el=document.getElementById(focusId);if(el){el.focus({preventScroll:true});if(selection)try{el.setSelectionRange(...selection);}catch{}}}
  if(undo&&!undo.timer){const message=undo;undo.timer=setTimeout(()=>{if(undo===message){undo=null;document.querySelector('.undo')?.remove();}},10000);}
  rendering=false;saveUI();syncRoute();
}
function help(){return `<aside class="help"><div class="section-line"><strong>Fast set entry</strong>${button('Close','help')}</div><p>Tap a weight or rep value to type. The number is selected so your first digit replaces it. Use ↑ / ↓, the nearby numbers or drag the tape; weights step by 0.5 kg up to 30, then 1 kg. Enter closes the tape. Decimal comma or period works for kg.</p><p>Edits flow into untouched sets below. Editing either value protects the row; checked sets are protected too. Tap a last-time value to reuse both numbers. Body weight uses added load in kg.</p><p>Fullscreen: tap the top button or focus it and press Enter. Press Esc or tap Exit fullscreen to leave. Some phone browsers do not support it; your workout stays usable in the normal browser.</p></aside>`;}
function page(){if(ui.picker)return catalogue(true);if(ui.page?.type==='workout'||ui.page?.type==='session')return workoutPage();if(ui.page?.type==='exercise')return exercisePage();if(ui.page?.type==='data')return dataPage();return ui.tab==='exercises'?catalogue():ui.tab==='history'?history():workouts();}
function title(name,actions=''){return `<div class="page-title"><h1>${name}</h1><div class="actions">${actions}</div></div>`;}
function workouts(){return `${title(t('Workouts'),tool('plus',t('New workout'),'new-workout'))}${book.workouts.length?`<div class="workout-list">${book.workouts.map((w,i)=>{const last=book.sessions.filter(s=>s.template===w.id).sort((a,b)=>b.started-a.started)[0];return `<article class="workout-summary" data-reorder="workout" data-id="${w.id}"><button class="workout-open" data-action="start" data-id="${w.id}" aria-label="${sv?'Starta':'Start'} ${esc(w.name||t('Untitled workout'))}"><h2>${esc(w.name||t('Untitled workout'))}</h2><p>${esc(names(w.exercises)||t('No exercises yet'))}</p><div class="meta">${last?(sv?'Senast ':'Last ')+shortDate(last.started):t('Not trained yet')}<span>${w.exercises.reduce((n,o)=>n+o.sets.length,0)} ${sv?'set':'sets'}</span>${glyph('go')}</div></button>${tool('pen',(sv?'Redigera ':'Edit ')+(w.name||t('Workout')),'edit-workout',`data-id="${w.id}"`)}<div class="reorder-access">${moveButtons('workout',w,i,book.workouts.length)}</div></article>`;}).join('')}</div>`:`<p class="empty">${t('Prepare a workout with exercises and sets, then tap it here to start.')}</p>`}`;}
function names(rows){const g=M.groups(rows);return rows.map((o,i)=>(i>0&&g(o)&&rows[i-1].group===o.group?' + ':i>0?' · ':'')+displayName(o)).join('');}
function catalogue(isPicker=false){
  const w=getObject(),query=(isPicker?ui.pickQuery:ui.query)||'',sort=ui.sort;
  const replace=isPicker&&ui.picker?.replace,target=replace?w.exercises.find(o=>o.id===replace):null;
  const rows=book.exercises.filter(e=>displayName(e).toLocaleLowerCase(locale).includes(query.toLocaleLowerCase(locale))&&(!replace||e.id===target?.exercise||!w.exercises.some(o=>o.exercise===e.id)));
  if(sort==='name')rows.sort((a,b)=>displayName(a).localeCompare(displayName(b),locale));if(sort==='part')rows.sort((a,b)=>M.parts.indexOf(a.part)-M.parts.indexOf(b.part)||displayName(a).localeCompare(displayName(b),locale));
  return `<section class="catalogue ${isPicker?'picker':''}" ${isPicker?'id="picker"':''}>${isPicker?`<div class="chooser-title">${tool('back',t('Back'),'close-picker')}<h1>${replace?(sv?'Byt ut ':'Replace ')+esc(displayName(target)):t('Add exercise')}</h1>${!replace?button(t('Done'),'close-picker','','text-button'):''}</div>`:title(t('Exercises'),tool('plus',t('New exercise'),'new-exercise'))}<div class="search-line"><input id="${isPicker?'pick-query':'query'}" type="search" value="${esc(query)}" placeholder="${isPicker?t('Find or create an exercise'):t('Find an exercise')}" aria-label="${t('Search exercises')}" autocomplete="off"></div><div class="sort-pills" role="group" aria-label="${t('Exercise order')}">${[['name',t('A–Z')],['part',t('Body part')],['manual',t('Manual')]].map(([value,label])=>button(label,'sort',`data-sort="${value}" aria-pressed="${sort===value}"`)).join('')}</div><div class="catalogue-list">${rows.map((e,i)=>{const selected=isPicker&&w.exercises.some(o=>o.exercise===e.id);return `${sort==='part'&&(i===0||rows[i-1].part!==e.part)?`<div class="part-heading">${esc(category(e.part))} <span>${rows.filter(x=>x.part===e.part).length}</span></div>`:''}<div class="catalogue-row" ${!isPicker&&sort==='manual'?`data-reorder="exercise" data-id="${e.id}"`:''}>${button(`${equipmentGlyph(e.equipment)}<span><strong>${esc(displayName(e)||t('New exercise'))}</strong><small>${esc(category(e.equipment))}${sort==='part'?'':', '+esc(category(e.part).toLocaleLowerCase(locale))}</small></span>${isPicker?`<span aria-hidden="true">${replace&&selected?t('Current'):selected?glyph('check'):''}</span>`:''}`,isPicker?'choose':'exercise',`data-id="${e.id}" ${isPicker?`aria-pressed="${!!selected}"`:''}`,'catalogue-item')}${sort==='manual'&&!isPicker?`<div class="reorder-access">${moveButtons('exercise',e,book.exercises.indexOf(e),book.exercises.length)}</div>`:''}</div>`;}).join('')||`<p class="empty">${t('No exercise matches. Use the plus to create it.')}</p>`}</div>${isPicker?button(glyph('plus')+t('Custom exercise'),'custom-exercise','','add-native'):''}</section>`;
}
function customForm(){return `<details class="custom" ${ui.custom?'open':''}><summary>Create a custom exercise</summary><div class="custom-fields"><input id="custom-name" data-draft="customName" value="${esc(ui.customName||'')}" aria-label="New exercise name" placeholder="Exercise name" maxlength="160"><select id="custom-equipment" data-draft="customEquipment" aria-label="New exercise equipment">${option(M.equipment,ui.customEquipment||'Dumbbell')}</select><select id="custom-part" data-draft="customPart" aria-label="New exercise body part">${option(M.parts,ui.customPart||'Other')}</select>${button(ui.picker?.replace?'Create & replace':'Create & add','create-custom','','primary')}</div></details>`;}
function workoutPage(){
  const w=getObject(),plan=ui.page.type==='workout',live=!plan&&book.active===w.id,g=M.groups(w.exercises);
  const compact=live&&focusSet?.session===w.id;
  const pending=w.exercises.filter(o=>o.sets.some(r=>!r.done));
  const current=compact&&(pending.find(o=>o.id===focusSet.occ)||pending[0]);
  const sets=w.exercises.flatMap(o=>o.sets),done=sets.filter(r=>r.done&&M.valid(r)).length;
  return `<div class="editor-title">${tool('back',t('Back'),'back')}<input id="workout-name" data-field="name" value="${esc(w.name)}" placeholder="${t('Workout name')}" aria-label="${t('Workout name')}" maxlength="160">${live&&book.rest&&w.last?`<span class="rest" aria-label="${t('Rest timer')}">${glyph('clock')}<b class="mono" data-rest="${w.last}">${elapsed(Date.now()-w.last)}</b></span>`:''}${menu(`${button(t('Print-friendly PDF'),'print-object')}${live?`${button(compact?(sv?'Alla set':'All sets'):(sv?'Ett set i taget':'One set at a time'),'compact')}<label class="menu-label">${t('Rest timer')}<input id="rest-toggle" type="checkbox" role="switch" ${book.rest?'checked':''}></label>${button(t('Cancel session'),'delete-object','','danger')}`:button(plan?t('Delete workout'):t('Delete session'),'delete-object','','danger')}`,t('Workout options'))}</div>
  ${!plan?`<div class="session-progress">${live?`<div class="lights" aria-label="${done} ${sv?'av':'of'} ${sets.length} ${sv?'set klara':'sets done'}">${w.exercises.map(o=>`<span>${o.sets.map(r=>`<i class="${r.done&&M.valid(r)?'done':''}"></i>`).join('')}</span>`).join('')}</div><span class="mono">${done}/${sets.length}</span>`:`<span>${t(M.status(book,w))}</span>`}<span class="session-date mono">${nativeDate(w.started)}</span></div>`:'<div class="hud-rule"></div>'}
  ${ui.link?`<aside class="linking"><span>${sv?'Välj övningar för ett superset med':'Tap exercises to superset with'} <strong>${esc(displayName(w.exercises.find(o=>o.id===ui.link)??{})||t('Exercise'))}</strong></span>${button(t('Done'),'end-link','','text-button')}</aside>`:''}
  ${compact?`<div class="one-controls">${focusSet.checked?button(t('Undo'),'undo-check'):''}${current&&pending.length>1?button(sv?'Förra':'Previous','step-previous'):''}${button(sv?'Alla set':'All sets','compact')}${current&&pending.length>1?button(sv?'Nästa':'Next','step-next'):''}</div>`:''}
  <div class="exercise-grid${current?' one-set':''}">${w.exercises.map((o,i)=>!current||o===current?exerciseCard(w,o,i,plan,g(o),!!current):'').join('')}</div>
  ${!w.exercises.length?`<p class="empty">${t('Add exercises to build this workout.')}</p>`:''}
  <div class="add-exercise">${button(glyph('dumbbell')+t('Add exercise'),'open-picker','','add-native')}</div>
  <div class="finish-bar">${plan?button(t('Start workout'),'start',`data-id="${w.id}" ${!w.name.trim()||!w.exercises.length?'disabled aria-describedby="start-requirement"':''}`,'primary'):live?button(M.complete(w)?t('Finish workout'):t('End & keep partial'),'finish','','primary'):button(t('Train again'),'again',`data-id="${w.id}"`,'primary')}${plan&&(!w.name.trim()||!w.exercises.length)?`<p id="start-requirement">${t('A name and an exercise are needed to start.')}</p>`:''}${live?button(t('Cancel session'),'delete-object','','text-button danger'):''}</div>`;
}
function exerciseCard(w,o,index,plan,group,compact=false){
  const next=o.sets.findIndex(r=>!r.done);
  const lastNote=plan?'':M.lastComment(book,o.exercise,M.ordinal(w.exercises,o),w.started,w.id);
  const comment=sv?'Kommentar':'Comment';
  const before=plan?Infinity:w.started,ord=M.ordinal(w.exercises,o),best=M.records(book,o.exercise),recordIds=new Set([best.heaviest,best.volume,best.estimate].filter(Boolean).map(x=>x.r.id));
  const previous=o.sets.map((r,j)=>M.lastSet(book,o.exercise,ord,j,before,plan?null:w.id)),hasHistory=true;
  const linked=ui.link&&ui.link!==o.id,source=w.exercises.find(x=>x.id===ui.link),selected=source?.group&&source.group===o.group;
  const sourceGroup=source?M.groups(w.exercises)(source):null,groupCount=new Set(w.exercises.filter(x=>M.groups(w.exercises)(x)).map(x=>x.group)).size,linkColor=`hsl(${(38+(sourceGroup?.index??groupCount)*137.508)%360} 72% 68%)`;
  const finished=!plan&&o.sets.length>0&&o.sets.every(r=>r.done&&M.valid(r));
  const trailing=linked?button(glyph('link'),'link',`data-occ="${o.id}" aria-pressed="${!!selected}" aria-label="${selected?(sv?'Koppla loss':'Unlink'):'Superset'} ${esc(displayName(o)||t('Exercise'))} ${selected?(sv?'från':'from'):(sv?'med':'with')} ${esc(displayName(source))}"`):ui.link===o.id?tool('link',(sv?'Slutför kopplingen för ':'Finish linking ')+displayName(o),'end-link'):menu(`${moveButtons('occurrence',o,index,w.exercises.length)}${w.exercises.length>1?button(group?t('Superset: add or remove…'):t('Superset with…'),'begin-link',`data-occ="${o.id}"`):''}${group?button(t('Leave superset'),'unlink',`data-occ="${o.id}"`):''}${button(t('Replace exercise'),'replace',`data-occ="${o.id}"`)}${button(t('Records & history'),'exercise',`data-id="${o.exercise}"`)}${button(t('Remove from workout'),'remove-occurrence',`data-occ="${o.id}"`,'danger')}`,(sv?'Inställningar för ':'Options for ')+displayName(o));
  return `<article class="exercise-card ${group?'superset':''} ${group&&w.exercises[index-1]?.group===o.group?'linked-above':''} ${group&&w.exercises[index+1]?.group===o.group?'linked-below':''}" style="--link-color:${linkColor};${group?`--group:${`hsl(${(38+group.index*137.508)%360} 72% 68%)`}`:''}" data-occ="${o.id}" data-reorder="occurrence" data-id="${o.id}"><div class="exercise-heading ${plan?'plan':''}"><div class="exercise-label">${group?`<span class="group-tag">${group.tag}</span>`:''}${finished?`<span class="sets-done" role="img" aria-label="${sv?'Alla set klara':'All sets done'}">${glyph('check')}</span>`:''}<h2>${button(`<span>${esc(displayName(o)||t('Exercise'))}</span>`,'exercise',`data-id="${o.exercise}"`,'text-button')}</h2><span class="column-unit">kg</span></div><div class="exercise-reps"><span class="column-unit">reps</span>${plan?trailing:''}</div>${!plan?trailing:''}</div>
  ${o.sets.map((r,j)=>{if(compact&&j!==next)return '';
    const last=previous[j];return `<div class="set-swipe" tabindex="0" role="group" aria-keyshortcuts="Delete" aria-label="${esc(displayName(o)||t('Exercise'))} set ${j+1}; ${sv?'svep i sidled eller tryck Delete för att ta bort':'swipe sideways or press Delete to remove'}" data-occ="${o.id}" data-set="${r.id}"><span class="swipe-delete" aria-hidden="true">${t('Delete')}</span><div class="set-row ${plan?'plan':''} ${hasHistory?'with-history':'no-history'} ${r.done&&M.valid(r)?'completed':''}" data-set="${r.id}">${hasHistory?(last?button(setFigure(last),'use-last',`data-occ="${o.id}" data-set="${r.id}" aria-label="${sv?'Återanvänd':'Reuse last time'} ${esc(decimal(M.label(last)))} ${sv?'för':'for'} ${esc(displayName(o)||t('Exercise'))}, set ${j+1}"`,'last mono'):'<span class="last empty-value">—</span>'):''}<div class="value-wrap">${recordIds.has(r.id)?`<span class="record-medal" aria-label="${t('Record-holding set')}">${medal}</span>`:''}<input class="set-value ${r.manualWeight?'manual':''}" id="weight-${r.id}" data-value="weight" data-occ="${o.id}" data-set="${r.id}" value="${esc(decimal(r.weight))}" inputmode="none" aria-label="${esc(displayName(o)||t('Exercise'))} set ${j+1} ${sv?'vikt i kg':'weight in kg'}" autocomplete="off" placeholder="—" maxlength="12"></div><input class="set-value ${r.manualReps?'manual':''}" id="reps-${r.id}" data-value="reps" data-occ="${o.id}" data-set="${r.id}" value="${esc(r.reps)}" inputmode="none" aria-label="${esc(displayName(o)||t('Exercise'))} set ${j+1} ${sv?'repetitioner':'reps'}" autocomplete="off" placeholder="—" maxlength="5">${!plan?button(glyph('check'),'check',`data-occ="${o.id}" data-set="${r.id}" aria-label="${r.done?t('Uncheck'):t('Complete')} ${esc(displayName(o)||t('Exercise'))} set ${j+1}" aria-pressed="${r.done}"`,'check'):''}<div class="tape-anchor" data-tape="${r.id}"></div></div></div>`;}).join('')}
    ${o.sets.filter(r=>copies.has(r.id)).map(r=>button((sv?'Ångra kopiering · set ':'Undo copy · set ')+(o.sets.indexOf(r)+1),'undo-copy',`data-occ="${o.id}" data-set="${r.id}"`,'text-button')).join('')}
    ${plan?'':`<div class="set-comment">${lastNote?`<div>${sv?'Senast':'Last time'} · ${esc(lastNote)}</div>`:''}<textarea maxlength="20000" rows="1" id="comment-${o.id}" data-comment="${o.id}" aria-label="${comment} · ${esc(displayName(o))}" placeholder="${comment}">${esc(o.comment||'')}</textarea></div>`}
  <div class="add-set">${button(glyph('plus')+'Set','add-set',`data-occ="${o.id}" aria-label="${sv?'Lägg till ett set i':'Add a set to'} ${esc(displayName(o)||t('Exercise'))}"`,'text-button')}</div></article>`;
}
function exercisePage(){
  const e=book.exercises.find(e=>e.id===ui.page.id),rec=M.records(book,ui.page.id),historic=book.sessions.toSorted((a,b)=>b.started-a.started).flatMap(s=>s.exercises).find(o=>o.exercise===ui.page.id)??book.workouts.flatMap(w=>w.exercises).find(o=>o.exercise===ui.page.id);
  if(!e&&!historic)return `<p>${t('This exercise is no longer available.')}</p>`+button(t('Back'),'back');
  return `<div class="editor-title">${tool('back',t('Back'),'back')}${e?`<input id="exercise-name" data-exercise-field="name" value="${esc(displayName(e))}" placeholder="${t('Exercise name')}" aria-label="${t('Exercise name')}" maxlength="160">`:`<h1>${esc(displayName(historic))}</h1>`}</div><div class="hud-rule"></div>${e?`<div class="exercise-properties">${[['equipment',M.equipment],['part',M.parts]].map(([field,values])=>`<div class="sort-pills" role="group" aria-label="${field==='part'?t('Body part'):t('Equipment')}">${values.map(value=>button(esc(category(value)),'exercise-property',`data-property="${field}" data-number="${esc(value)}" aria-pressed="${e[field]===value}"`)).join('')}</div>`).join('')}</div>`:''}
  <div class="records">${[[t('Heaviest'),rec.heaviest,x=>M.kg(x.r.weight)],[t('Set volume'),rec.volume,x=>M.kg(x.r.weight)*M.reps(x.r.reps)],[t('Est. 1RM'),rec.estimate,x=>M.estimate(x.r)]].map(([name,value,calc])=>`<div><span>${value?medal:''}${name}</span><strong class="mono">${value?decimal(M.num(calc(value))):'—'}${value?'<small>kg</small>':''}</strong>${value?`<small>${setFigure(value.r)}<br>${shortDate(value.s.started)}</small>`:''}</div>`).join('')}</div><p class="record-help">${t('Estimated 1RM uses Epley: kg × (1 + reps ÷ 30). A single rep counts its actual load.')}</p><h2 class="history-heading">${t('History')}</h2>
  ${book.sessions.some(s=>s.exercises.some(o=>o.exercise===ui.page.id&&o.comment?.trim()))||rec.rows.length?`<div class="exercise-history">${book.sessions.toSorted((a,b)=>b.started-a.started).filter(s=>rec.rows.some(x=>x.s.id===s.id)||s.exercises.some(o=>o.exercise===ui.page.id&&o.comment?.trim())).map(s=>`<article><button class="past-session" data-action="open-session" data-id="${s.id}"><div class="section-line"><span>${shortDate(s.started)}</span><span>${esc(s.name)}</span></div>${s.exercises.filter(o=>o.exercise===ui.page.id&&o.comment?.trim()).map(o=>`<div class="past-note">${esc(o.comment)}</div>`).join('')}${rec.rows.filter(x=>x.s.id===s.id).map(x=>`<div class="past-set"><span>Set ${x.o.sets.indexOf(x.r)+1}</span><strong class="mono">${setFigure(x.r)}</strong>${[rec.heaviest,rec.volume,rec.estimate].some(v=>v?.r.id===x.r.id)?medal:''}</div>`).join('')}</button></article>`).join('')}</div>`:`<p class="empty">${t('Completed sets appear here, one per row.')}</p>`}`;
}
function historySessions(){return book.sessions.filter(s=>!ui.week||M.week(s.started)===ui.week).sort((a,b)=>b.started-a.started);}
function languageSetting(){
  return `<details class="language" ${ui.languageOpen?'open':''}>
    <summary><span>${t('App language')}</span><span class="current-language">${sv?'Svenska':'English'}</span>${glyph('go')}</summary>
    <div role="radiogroup" aria-label="${t('App language')}">
      <label lang="en"><input type="radio" name="language" id="language-en" value="en" ${sv?'':'checked'}>English</label>
      <label lang="sv"><input type="radio" name="language" id="language-sv" value="sv" ${sv?'checked':''}>Svenska</label>
    </div>
  </details>`;
}

function historyCard(s,records){
  const active=book.active===s.id, duration=M.duration(book,s), name=s.name||t('Workout');
  return `<article class="history-card"><div class="section-line">
    <h2>${button(esc(name),'open-session',`data-id="${s.id}"`,'text-button')}</h2>
    <span class="${active?'running':M.complete(s)?'complete':''}">${t(M.status(book,s))}</span></div>
    <p class="meta">${nativeDate(s.started)}</p>
    ${s.exercises.map(o=>{
      if(!records.has(o.exercise))records.set(o.exercise,M.records(book,o.exercise));
      const {best,holder}=M.historyScore(o,records.get(o.exercise));
      return `<div class="score-row ${best?'':'no-score'}"><span>${esc(displayName(o)||t('Exercise'))}</span>
        <strong class="mono ${holder?'record-score':''}">${holder?medal:''}${best?setFigure(best):'–'}</strong></div>`;
    }).join('')}
    <div class="history-total"><span>${glyph('clock')}<span ${active?`data-duration="${s.started}"`:''}>${duration==null?'–':nativeMinutes(duration)}</span></span>
    <strong class="mono">${glyph('barbell')}${nativeKilos(M.volume(s))} ${sv?'lyft':'lifted'}</strong>
    ${button(t('Open session'),'open-session',`data-id="${s.id}" aria-label="${sv?'Öppna':'Open'} ${esc(name)}"`)}</div></article>`;
}
function history(){
  const records=new Map();
  const weeks=Array.from({length:6},(_,i)=>{const d=new Date();d.setDate(d.getDate()-(5-i)*7);const key=M.week(d);return {key,count:book.sessions.filter(s=>M.week(s.started)===key).length};}),sessions=historySessions(),top=Math.max(4,...weeks.map(w=>w.count));
  return `${title(t('History'),menu(`${sessions.length?`${button(t('Export as PDF'),'print-history')}${button(t('Export as CSV'),'csv')}`:''}${languageSetting()}${button(t('Data & backups'),'data')}`,t('History options'),true))}<div class="week-panel"><div class="section-line"><strong>${t('Last 6 weeks')}</strong><span>${weeks.reduce((n,w)=>n+w.count,0)} ${sv?'påbörjade pass':'starts'}</span></div><div class="week-chart" style="--top:${top}" aria-label="${t('Sessions in the last six weeks')}">${weeks.map(w=>button(`<span class="week-count ${w.count?'has-starts':''}">${w.count}</span><span class="week-bars">${'<i></i>'.repeat(w.count)}</span><span>${weekLabel(w.key)}</span>`,'week',`data-week="${w.key}" aria-pressed="${ui.week===w.key}" aria-label="${sv?'Veckan som börjar':'Week of'} ${w.key}, ${w.count} ${sv?'påbörjade pass':'sessions'}"`)).join('')}</div>${ui.week?`<div class="history-period"><span>${weekRange(ui.week)}</span>${button(t('All sessions'),'all-weeks')}</div>`:''}</div>
  ${sessions.length?sessions.map(s=>historyCard(s,records)).join(''):`<p class="empty">${ui.week?t('No sessions started this week.'):t('Your training sessions will appear here.')}</p>`}`;
}
function dataPage(){return `<div class="editor-title">${tool('back',t('Back'),'back')}<h1>${t('Data & backups')}</h1></div><section class="data-section"><h2>${t('Your training, in this browser')}</h2><p>${t('Workouts, history and drafts save locally on this device. There is no account or automatic sync with the Android app or another browser. Clearing site data removes these saves. Download a JSON backup to move or protect your training.')}</p><div class="actions">${button(t('Download JSON backup'),'backup','','primary')}<label class="file-button">${t('Import JSON')}<input id="import" type="file" accept=".json,application/json"></label></div>${pendingImport?`<div class="import-preview"><strong>${t('Ready to import')}</strong><p>${pendingImport.workouts.length} ${sv?'program':'workouts'} · ${pendingImport.exercises.length} ${sv?'övningar':'catalogue entries'} · ${pendingImport.sessions.length} ${sv?'pass':'sessions'}${pendingImport.active?t(' · includes a resumable session'):''}</p><p>${t('This replaces training in this browser. Download your current backup first if you need to keep it.')}</p><div class="actions">${button(t('Replace local training'),'apply-import','','primary')}${button(t('Cancel import'),'cancel-import')}</div></div>`:''}<p id="import-error" class="error" hidden></p></section><section class="data-section"><h2>${t('Spreadsheet and print exports')}</h2><p>${t('History’s options export CSV for all sessions or the selected week. Workout and session options print a clean copy; choose your browser’s Save as PDF destination. These documents are for reading and analysis. JSON is the restorable backup.')}</p><p>${sv?'JSON följer Android-appens version 1. Du kan importera en befintlig training.json här. Android-appen har ingen funktion för att importera eller exportera säkerhetskopior. CSV och PDF kan inte återställa ett pass.':'JSON uses the Android app’s version 1 data structure. An accessible training.json can be imported here. Android currently has no backup import/export interface. Android CSV and PDF exports cannot restore a workout.'}</p></section>`;}

function showTape(input){
  if(!input?.dataset.value||blocked)return;
  const w=getObject(),o=w?.exercises.find(o=>o.id===input.dataset.occ),index=o?.sets.findIndex(r=>r.id===input.dataset.set);if(!o||index<0)return;
  const r=o.sets[index],field=input.dataset.value;
  if(!editing||editing.set!==r.id||editing.field!==field){editing={set:r.id,occ:o.id,field,follow:M.followers(o,index,w.id===book.active?field:null),replacing:true};
    if(!r[field]){const last=M.lastSet(book,o.exercise,M.ordinal(w.exercises,o),index,ui.page.type==='workout'?Infinity:w.started,ui.page.type==='session'?w.id:null)??M.lastSet(book,o.exercise,M.ordinal(w.exercises,o),index,ui.page.type==='workout'?Infinity:w.started,ui.page.type==='session'?w.id:null,false);const fallback=last?.[field]||o.sets.slice(0,index).findLast(x=>x[field])?.[field]||(field==='reps'?'8':o.equipment==='Barbell'?'20':o.equipment==='Body weight'?'0':'10');change(()=>M.editValue(o,index,field,fallback,editing.follow,false),{redraw:false});syncValues(o);}
  }
  document.querySelectorAll('.tape-anchor').forEach(el=>{el.innerHTML='';});
  input.value=decimal(r[field]);
  const anchor=document.querySelector(`[data-tape="${r.id}"]`),bounds=input.getBoundingClientRect(),keypadLeft=bounds.left+bounds.width/2>innerWidth/2;
  const tapeWidth=Math.min(Math.max(bounds.width+12,104),innerWidth-184),popupWidth=tapeWidth+164;
  anchor.style.width=popupWidth+'px';anchor.style.setProperty('--tape-width',tapeWidth+'px');
  anchor.style.left=Math.max(10,Math.min(innerWidth-popupWidth-10,bounds.left+bounds.width/2-tapeWidth/2-(keypadLeft?164:0)))+'px';anchor.style.top=Math.max(10,Math.min(innerHeight-240,bounds.top+bounds.height/2-115))+'px';
  const other=field==='weight'?'reps':'weight';
  const mate=button(esc(decimal(r[other])||'—')+(other==='weight'?' kg':' reps'),'companion',`data-target="${other}-${r.id}"`);
  const check=ui.page.type==='session'?button(glyph('check'),'check',`data-occ="${o.id}" data-set="${r.id}" aria-label="${r.done?t('Uncheck'):t('Complete')} · ${sv?'set':'set'} ${index+1}" aria-pressed="${r.done}"`):'';
  anchor.style.top=Math.max(6,Math.min(innerHeight-286,bounds.top+bounds.height/2-115))+'px';
  anchor.innerHTML=`<div class="tape ${keypadLeft?'keypad-left':''}" aria-label="${sv?'Justera ':''}${field==='weight'?t('Weight'):t('Rep')}${sv?'':' adjustment'}"><div class="tape-companion">${mate}${check}</div><div class="number-pad" role="group" aria-label="${t('Number keypad')}">${['1','2','3','4','5','6','7','8','9',field==='weight'?',':'','0','⌫'].map(key=>key?button(key,'keypad',`data-key="${key}" aria-label="${key==='⌫'?t('Backspace'):key===','?t('Decimal comma'):t('Digit ')+key}"`,'mono'):'<span></span>').join('')}</div><div class="tape-grip" role="slider" tabindex="0" aria-label="${field==='weight'?t('Weight'):t('Repetitions')}; ${sv?'dra lodrätt eller använd piltangenterna':'drag vertically or use arrow keys'}" aria-valuemin="${field==='weight'?0:1}" aria-valuemax="10000" aria-valuenow="${Number(r[field].replace(',','.'))||0}"><div class="tape-numbers"></div></div></div>`;updateTape();
  input.select();
  // Keep the contextual controls above the navigation and any compact visual viewport edge.
}
function tapeScale(value,field){
  const w=getObject(),o=w?.exercises.find(o=>o.id===editing?.occ),row=o?.sets.find(r=>r.id===editing?.set),n=Number(String(value).replace(',','.'))||0;
  const last=o&&M.lastSet(book,o.exercise,M.ordinal(w.exercises,o),o.sets.indexOf(row),ui.page.type==='workout'?Infinity:w.started,ui.page.type==='session'?w.id:null);
  const records=o?M.records(book,o.exercise):null,best=field==='weight'?M.kg(records?.heaviest?.r.weight):Math.max(0,...(records?.rows||[]).filter(x=>M.kg(x.r.weight)===M.kg(row?.weight)).map(x=>M.reps(x.r.reps)||0));
  const lastValue=last?(field==='weight'?M.kg(last.weight):M.reps(last.reps)):null;
  const base=field==='reps'?Array.from({length:200},(_,i)=>i+1):[...Array.from({length:61},(_,i)=>i/2),...Array.from({length:470},(_,i)=>i+31)];
  if(editing)(editing.entered??=new Set()).add(n);
  const extra=[n,lastValue,best,...(editing?.entered||[])].filter(v=>v!==null&&Number.isFinite(v)&&v>=(field==='weight'?0:1)&&v<=10000);
  const values=[...new Set([...base,...extra])].sort((a,b)=>a-b),index=values.reduce((nearest,v,i)=>Math.abs(v-n)<Math.abs(values[nearest]-n)?i:nearest,0);
  return {values,index,last:lastValue,best};
}
const tapeNumber=value=>value.toLocaleString('en-US',{useGrouping:false,maximumFractionDigits:12});
function stepped(value,field,delta){const {values,index}=tapeScale(value,field);return tapeNumber(values[Math.max(0,Math.min(values.length-1,index+delta))]);}
function updateTape(){
  if(!editing)return;const o=getObject()?.exercises.find(o=>o.id===editing.occ),r=o?.sets.find(r=>r.id===editing.set);if(!r)return;
  const el=document.querySelector('.tape-numbers');if(!el)return;
  const {values,index,last,best}=tapeScale(r[editing.field],editing.field);
  el.innerHTML=[-2,-1,0,1,2].map(offset=>{
    const at=index+offset;
    if(at===-1)return button(t('Delete'),'remove-set',`data-occ="${o.id}" data-set="${r.id}" aria-label="${sv?'Ta bort':'Remove'} ${esc(displayName(o)||t('Exercise'))} set ${o.sets.indexOf(r)+1}"`,'delete-set danger');
    if(at<0||at>=values.length)return `<span class="tape-stop ${at===-2?'':'tape-blank'}"></span>`;
    const value=values[at],label=tapeNumber(value),level=value%5===0?2:value%1===0?1:0;
    return button(`<span class="tape-tick level-${level}" aria-hidden="true"></span><span class="tape-marks">${best===value?`<span class="tape-record" aria-label="${t('Personal best')}">${medal}</span>`:''}${last===value?`<span class="tape-last">${t('LAST')}</span>`:''}</span><span>${esc(decimal(offset===0?r[editing.field]||'–':label))}</span>`,offset===0?'close-tape':'tape-value',`data-number="${label}" aria-label="${offset===0?t('Keep'):sv?'Använd':'Set'} ${decimal(label)} ${editing.field==='weight'?'kg':'reps'}"`,'mono '+(offset===0?'selected':''));
  }).join('');document.querySelector('.tape-grip')?.setAttribute('aria-valuenow',String(Number(r[editing.field].replace(',','.'))||0));
}
function keypad(key){if(!editing)return;const input=document.getElementById(`${editing.field}-${editing.set}`),value=input.value;let next;if(key==='⌫')next=value.slice(0,-1);else if(key===','){if(editing.field!=='weight'||/[.,]/.test(value))return;next=(value||'0')+',';}else next=editing.replacing?key:value+key;editing.replacing=false;setEdited(next);input.focus({preventScroll:true});input.setSelectionRange(next.length,next.length);}
function syncValues(o){for(const r of o.sets)for(const field of ['weight','reps']){const el=document.getElementById(`${field}-${r.id}`);if(el){if(el!==document.activeElement)el.value=decimal(r[field]);el.classList.toggle('manual',r[field==='weight'?'manualWeight':'manualReps']);}}updateTape();}
function setEdited(value){if(!editing)return;const o=getObject()?.exercises.find(o=>o.id===editing.occ),i=o?.sets.findIndex(r=>r.id===editing.set);if(!o||i<0)return;copies.delete(editing.set);document.querySelector(`[data-action="undo-copy"][data-set="${editing.set}"]`)?.remove();change(()=>M.editValue(o,i,editing.field,value,editing.follow),{redraw:false});syncValues(o);const input=document.getElementById(`${editing.field}-${editing.set}`);if(input&&input.value!==decimal(value))input.value=decimal(value);}
function closeTape(){editing=null;document.querySelectorAll('.tape-anchor').forEach(el=>el.innerHTML='');}
function deleteSet(occurrenceId,setId){
  const o=getObject()?.exercises.find(o=>o.id===occurrenceId),at=o?.sets.findIndex(r=>r.id===setId);if(!o||at<0)return;
  const row=o.sets[at];closeTape();removeWithUndo(t('Set removed'),()=>o.sets.splice(at,1),()=>o.sets.splice(Math.min(at,o.sets.length),0,row));
}
function download(name,data,type){const url=URL.createObjectURL(new Blob([data],{type})),a=document.createElement('a');a.href=url;a.download=name;document.body.append(a);a.click();a.remove();setTimeout(()=>URL.revokeObjectURL(url),2000);}
function printObjects(objects,historyExport=false){
  const area=document.querySelector('#print');
  const heading=historyExport?t('Training history')+' · '+(ui.week?weekRange(ui.week):t('All sessions')):'Sir KG · '+t('Training');
  const captured=Date.now();
  area.innerHTML=`<h1>${heading}</h1>${objects.map(w=>{
    const session=w.started!=null, duration=session?M.duration(book,w,captured):null;
    const detail=session?[nativeDate(w.started),t(M.status(book,w)),duration==null?null:nativeMinutes(duration),
      decimal(M.num(M.volume(w)))+' kg '+(sv?'lyft':'lifted')].filter(Boolean).join(' · '):t('Workout plan');
    const group=M.groups(w.exercises);
    return `<section class="print-workout"><h2>${esc(w.name||t('Workout'))}</h2><p>${detail}</p>
      ${w.exercises.map(o=>`<table><thead>
        <tr><th colspan="4">${group(o)?.tag??''} ${esc(displayName(o)||t('Unnamed exercise'))} · ${esc(category(o.equipment))}</th></tr>
        <tr><th>Set</th><th>kg</th><th>${t('Reps')}</th><th>${t('Done / notes')}</th></tr></thead>
        <tbody>${o.sets.map((r,i)=>`<tr><td>${i+1}</td><td>${esc(decimal(M.kg(r.weight)??(r.weight||'—')))}</td>
          <td>${esc(M.reps(r.reps)??(r.reps||'—'))}</td><td>${session?(r.done?(M.valid(r)?t('Done'):t('Invalid')):'—'):''}</td></tr>`).join('')||
          `<tr><td colspan="4">${t('No sets.')}</td></tr>`}</tbody></table>`).join('')||t('No exercises.')}
      <p class="print-notes">${t('Notes')}</p></section>`;
  }).join('')}`;
  window.print();
}
function requestStart(w,again=false){
  try { M.requireReady(w); } catch(e) { toast(t(e.message)); return; }
  if(book.active){const current=book.sessions.find(s=>s.id===book.active);ui.startRequest={id:w.id,again};render();const bar=document.querySelector('.finish-bar')||document.querySelector('.page-title');bar.insertAdjacentHTML('afterend',`<aside class="start-choice" role="alert"><strong>${esc(current.name)} ${sv?'pågår fortfarande.':'is still running.'}</strong><div class="actions">${button(t('Continue current'),'continue',`data-id="${current.id}"`,'primary')}${button(t('Keep partial & start this'),'keep-start')}${button(t('Cancel'),'cancel-start')}</div></aside>`);return;}let s;if(change(()=>{s=M.start(book,w,Date.now(),again);}))navigate({type:'session',id:s.id},'workouts');}
function back(){if(ui.page?.type==='data'&&routeKeys.at(-2)==='history-options'){window.history.back();return;}if(ui.customOrigin&&ui.page?.type==='exercise'){const origin=ui.customOrigin,e=book.exercises.find(e=>e.id===ui.page.id),target=(origin.page.type==='workout'?book.workouts:book.sessions).find(w=>w.id===origin.page.id);delete ui.customOrigin;ui.trail?.pop();if(e&&target&&!target.exercises.some(o=>o.exercise===e.id)){const old=target.exercises.find(o=>o.id===origin.picker.replace),fresh=M.occurrence(book,e,target.exercises,origin.page.type==='session'?target.id:null);change(()=>{if(old){fresh.group=old.group;target.exercises[target.exercises.indexOf(old)]=fresh;}else target.exercises.push(fresh);});if(old)undo={message:`${displayName(old)} ${sv?'har bytts ut':'replaced'}`,restore:()=>{const i=target.exercises.findIndex(o=>o.id===fresh.id);if(i>=0)target.exercises[i]=old;}};}navigate(origin.page);window.scrollTo(0,origin.picker.beforeScroll||0);return;}if(ui.picker){document.querySelector('[data-action="close-picker"]')?.click();return;}if(ui.trail?.length){const previous=ui.trail.pop();navigate(previous.page,previous.tab);}else if(ui.returnTo){const p=ui.returnTo;delete ui.returnTo;navigate(p);}else navigate(null,ui.tab);}

function setHistoryMenu(open){
  const summary=document.getElementById('history-options');
  if(!summary)return;
  ui.historyMenu=open;
  summary.parentElement.open=open;
  if(!open){
    ui.languageOpen=false;
    document.querySelector('.language').open=false;
    summary.focus({preventScroll:true});
  }
  syncRoute();
}
document.addEventListener('click',async event=>{
  const options=event.target.closest('#history-options');
  if(options){event.preventDefault();setHistoryMenu(!ui.historyMenu);return;}
  if(event.target.closest('.language summary')){
    event.preventDefault();
    document.querySelector('.language').open=ui.languageOpen=!ui.languageOpen;
    syncRoute();return;
  }
  for(const menu of document.querySelectorAll('details.menu[open]')){
    if(menu.contains(event.target))continue;
    if(menu.querySelector('#history-options'))setHistoryMenu(false);
    else menu.open=false;
  }
  const tab=event.target.closest('[data-tab]');if(tab){event.preventDefault();ui.trail=[];delete ui.returnTo;navigate(null,tab.dataset.tab);return;}
  const brand=event.target.closest('.brand');if(brand){event.preventDefault();ui.trail=[];delete ui.returnTo;navigate(null,'workouts');return;}
  const b=event.target.closest('[data-action]');if(!b)return;
  const a=b.dataset.action,w=getObject(),o=w?.exercises.find(o=>o.id===b.dataset.occ),r=o?.sets.find(r=>r.id===b.dataset.set);
  if(!['companion','tape-value','keypad','close-tape','fullscreen'].includes(a))closeTape();
  switch(a){
    case 'new-workout':{const w={id:M.id(),name:'',exercises:[]};if(change(()=>book.workouts.push(w))){navigate({type:'workout',id:w.id},'workouts');document.querySelector('#workout-name').focus();}break;}
    case 'edit-workout':navigate({type:'workout',id:b.dataset.id},'workouts');break;
    case 'open-session':delete ui.startRequest;openDetail({type:'session',id:b.dataset.id},'history');break;
    case 'continue':delete ui.startRequest;openDetail({type:'session',id:b.dataset.id},'workouts');break;
    case 'start':requestStart(book.workouts.find(w=>w.id===b.dataset.id));break;
    case 'again':requestStart(book.sessions.find(s=>s.id===b.dataset.id),true);break;
    case 'keep-start':{const req=ui.startRequest,target=(req.again?book.sessions:book.workouts).find(x=>x.id===req.id);change(()=>{book.sessions.find(s=>s.id===book.active).ended=Date.now();book.active=null;});delete ui.startRequest;requestStart(target,req.again);break;}
    case 'cancel-start':delete ui.startRequest;render();break;
    case 'finish':change(()=>{w.ended=Date.now();book.active=null;});ui.trail=[];navigate(null,'history');break;
    case 'back':back();break;
    case 'data':openDetail({type:'data'});break;
    case 'help':ui.help=!ui.help;render();break;
    case 'new-exercise':{const e={id:M.id(),name:'',equipment:'Dumbbell',part:'Other'};if(change(()=>book.exercises.push(e))){navigate({type:'exercise',id:e.id},'exercises');document.querySelector('#exercise-name').focus();}break;}
    case 'custom-exercise':{const e={id:M.id(),name:ui.pickQuery||'',equipment:'Dumbbell',part:'Other'};if(change(()=>book.exercises.push(e))){ui.customOrigin={page:{...ui.page},picker:ui.picker};routeReplace=true;ui.picker=null;openDetail({type:'exercise',id:e.id});document.querySelector('#exercise-name').focus();}break;}
    case 'sort':ui.sort=b.dataset.sort;render();break;
    case 'exercise-property':change(()=>book.exercises.find(e=>e.id===ui.page.id)[b.dataset.property]=b.dataset.number);break;
    case 'exercise':{openDetail({type:'exercise',id:b.dataset.id});break;}
    case 'open-picker':case 'replace':rememberScroll();ui.picker={replace:a==='replace'?o.id:null,removed:{},beforeScroll:window.scrollY};ui.pickQuery='';render();document.querySelector('#pick-query')?.focus();document.querySelector('#picker')?.scrollIntoView({block:'nearest'});break;
    case 'close-picker':{const y=ui.picker?.beforeScroll||0;ui.picker=null;render();window.scrollTo(0,y);break;}
    case 'choose':{const e=book.exercises.find(e=>e.id===b.dataset.id),index=w.exercises.findIndex(o=>o.exercise===e.id);if(ui.picker.replace){const target=w.exercises.find(o=>o.id===ui.picker.replace),y=ui.picker.beforeScroll||0;if(target.exercise===e.id){ui.picker=null;render();window.scrollTo(0,y);break;}if(index>=0){toast(t('That exercise is already in this workout.'));break;}const old=M.clone(target),fresh=M.occurrence(book,e,w.exercises.slice(0,w.exercises.indexOf(target)),ui.page.type==='session'?w.id:null,ui.page.type==='session'?w.started:Infinity);fresh.group=old.group;removeWithUndo(`${displayName(old)} ${sv?'har bytts ut':'replaced'}`,()=>{w.exercises[w.exercises.indexOf(target)]=fresh;},()=>{const at=w.exercises.findIndex(o=>o.id===fresh.id);if(at>=0)w.exercises[at]=old;});ui.picker=null;render();window.scrollTo(0,y);}else change(()=>{if(index>=0){ui.picker.removed[e.id]={o:w.exercises[index],at:index};w.exercises.splice(index,1);}else {const prev=ui.picker.removed[e.id];if(prev)w.exercises.splice(Math.min(prev.at,w.exercises.length),0,prev.o);else w.exercises.push(M.occurrence(book,e,w.exercises,ui.page.type==='session'?w.id:null,ui.page.type==='session'?w.started:Infinity));}});break;}
    case 'create-custom':{const name=(ui.customName||'').trim();if(!name){document.querySelector('#custom-name').focus();toast('Enter the exercise name.');break;}const e={id:M.id(),name,equipment:ui.customEquipment||'Dumbbell',part:ui.customPart||'Other'},target=w.exercises.find(o=>o.id===ui.picker.replace),old=target?M.clone(target):null,y=ui.picker.beforeScroll||0;let fresh;change(()=>{book.exercises.push(e);fresh=M.occurrence(book,e,w.exercises,ui.page.type==='session'?w.id:null,ui.page.type==='session'?w.started:Infinity);if(target){fresh.group=target.group;w.exercises[w.exercises.indexOf(target)]=fresh;ui.picker=null;}else w.exercises.push(fresh);ui.customName='';ui.custom=true;});if(old){undo={message:`${displayName(old)} ${sv?'har bytts ut':'replaced'}`,restore:()=>{const at=w.exercises.findIndex(o=>o.id===fresh.id);if(at>=0)w.exercises[at]=old;}};render();window.scrollTo(0,y);}else document.querySelector('#custom-name')?.focus();break;}
    case 'move':{const list=b.dataset.kind==='workout'?book.workouts:b.dataset.kind==='exercise'?book.exercises:w.exercises,menuLabel=b.closest('details')?.querySelector('summary')?.getAttribute('aria-label'),y=window.scrollY;change(()=>M.move(list,list.findIndex(x=>x.id===b.dataset.id),Number(b.dataset.delta)));const moved=[...document.querySelectorAll('[data-action="move"]')].find(x=>x.dataset.id===b.dataset.id&&x.dataset.delta===b.dataset.delta&&x.dataset.kind===b.dataset.kind);if(menuLabel&&moved?.closest('details'))moved.closest('details').open=true;moved?.focus({preventScroll:true});window.scrollTo(0,y);break;}
    case 'begin-link':focusSet=null;ui.link=o.id;render();break;
    case 'end-link':ui.link=null;render();break;
    case 'link':change(()=>M.link(w.exercises,ui.link,o.id));break;
    case 'unlink':change(()=>{o.group=null;M.normalizeGroups(w.exercises);});break;
    case 'add-set':{focusSet=null;let row;change(()=>{const last=o.sets.at(-1);row=M.setRow(last?.weight??'',last?.reps??'');o.sets.push(row);});const input=document.getElementById(`weight-${row.id}`);input.focus();break;}
    case 'remove-set':deleteSet(o.id,r.id);break;
    case 'remove-occurrence':{const at=w.exercises.indexOf(o),group=o.group,members=w.exercises.filter(x=>group&&x.group===group).map(x=>x.id);removeWithUndo(`${displayName(o)} ${sv?'har tagits bort':'removed'}`,()=>{w.exercises.splice(at,1);M.normalizeGroups(w.exercises);},()=>{w.exercises.splice(Math.min(at,w.exercises.length),0,o);if(group)w.exercises.forEach(x=>{if(members.includes(x.id))x.group=group;});});break;}
    case 'compact':focusSet=focusSet?.session===w.id?null:{session:w.id};render();break;
    case 'step-previous':case 'step-next':{
      const pending=w.exercises.filter(o=>o.sets.some(r=>!r.done));
      const i=Math.max(0,pending.findIndex(x=>x.id===focusSet.occ));
      focusSet.occ=pending[(i+(a==='step-next'?1:-1)+pending.length)%pending.length].id;
      render();break;
    }
    case 'companion':document.getElementById(b.dataset.target).focus({preventScroll:true});break;
    case 'use-last':{
      const i=o.sets.indexOf(r),last=M.lastSet(book,o.exercise,M.ordinal(w.exercises,o),i,ui.page.type==='workout'?Infinity:w.started,ui.page.type==='session'?w.id:null);
      if(last)change(()=>{const patch=M.copyPrevious(o,i,last,w.id===book.active);if(patch?.length)copies.set(r.id,patch);});
      break;
    }
    case 'undo-copy':change(()=>{M.undoCopy(o,copies.get(r.id)||[]);copies.delete(r.id);});break;
    case 'undo-check':if(focusSet?.checked?.row?.done)change(()=>{
      const previous=focusSet.checked;previous.row.done=false;w.last=previous.last;focusSet.occ=previous.occ;delete focusSet.checked;
    });break;
    case 'check':if(!r.done&&!M.valid(r)){const field=M.kg(r.weight)===null?'weight':'reps';document.getElementById(`${field}-${r.id}`).focus();}else change(()=>{
      copies.delete(r.id);r.done=!r.done;
      if(r.done&&book.active===w.id){
        if(focusSet?.session===w.id){
          const group=o.group?w.exercises.filter(x=>x.group===o.group):[o];
          const next=group.filter(x=>x.sets.some(r=>!r.done)).sort((a,b)=>a.sets.findIndex(r=>!r.done)-b.sets.findIndex(r=>!r.done))[0];
          focusSet={session:w.id,occ:next?.id,checked:{row:r,occ:o.id,last:w.last}};
        }
        w.last=Date.now();
      }
    });break;
    case 'delete-object':{const plan=ui.page.type==='workout',list=plan?book.workouts:book.sessions,index=list.indexOf(w),wasActive=book.active===w.id;removeWithUndo(`${w.name||t('Workout')} ${wasActive?(sv?'har avbrutits':'cancelled'):(sv?'har tagits bort':'deleted')}`,()=>{list.splice(index,1);if(wasActive)book.active=null;},()=>{list.splice(Math.min(index,list.length),0,w);if(wasActive&&!book.active)book.active=w.id;});navigate(null,plan?'workouts':'history');break;}
    case 'delete-exercise':{const e=book.exercises.find(x=>x.id===b.dataset.id),at=book.exercises.indexOf(e);removeWithUndo(`${e.name||t('Exercise')} removed from catalogue; workout snapshots kept`,()=>book.exercises.splice(at,1),()=>book.exercises.splice(at,0,e));navigate(null,'exercises');break;}
    case 'undo':if(undo){const action=undo.restore;undo=null;change(action);}break;
    case 'dismiss-undo':undo=null;render();break;
    case 'week':ui.week=b.dataset.week;render();break;
    case 'all-weeks':ui.week=null;render();break;
    case 'backup':download(`sir-kg-backup-${new Date().toISOString().slice(0,10)}.json`,M.encode(book,2),'application/json');break;
    case 'raw':download('sir-kg-original.json',lastRaw??'','application/json');break;
    case 'csv':download(`training-history-${ui.week||'all'}.csv`,M.csv(book,historySessions()),'text/csv;charset=utf-8');break;
    case 'print-object':printObjects([M.clone(w)]);break;
    case 'print-history':printObjects(M.clone(historySessions()),true);break;
    case 'cancel-import':pendingImport=null;render();break;
    case 'apply-import':if(pendingImport&&!blocked){book=pendingImport;pendingImport=null;undo=null;ui.page=null;ui.picker=null;ui.historyMenu=ui.languageOpen=false;ui.trail=[];ui.scrolls={};delete ui.returnTo;ui.tab='workouts';save();render();toast(t('Training imported.'));}break;
    case 'retry':if(blocked){try{const raw=localStorage.getItem(KEY);book=raw?M.decode(raw):M.freshBook();lastRaw=raw;blocked=false;unreadable=false;conflict=false;error='';undo=null;render();}catch(e){error=()=>`${t('Training still cannot be opened.')} ${e.message}`;showError();}}else {save();showError();}break;
    case 'tape-value':setEdited(b.dataset.number);editing.replacing=true;document.getElementById(`${editing.field}-${editing.set}`)?.focus({preventScroll:true});break;
    case 'keypad':keypad(b.dataset.key);break;
    case 'close-tape':document.activeElement?.blur();closeTape();break;
    case 'fullscreen':try{if(document.fullscreenElement)await document.exitFullscreen();else if(document.fullscreenEnabled&&document.documentElement.requestFullscreen)await document.documentElement.requestFullscreen();else {const el=document.querySelector('#fullscreen-help');el.hidden=false;el.textContent=t('Fullscreen is unavailable in this browser. Your training works in this window. On supported browsers, tap Fullscreen or press Enter on the button; Esc exits.');}}catch(e){const el=document.querySelector('#fullscreen-help');el.hidden=false;el.textContent=`${t('Fullscreen could not open')}: ${e.message}. ${t('Your training stays available here.')}`;}break;
  }
});
document.addEventListener('beforeinput',event=>{
  const el=event.target;if(!el.dataset.value||!editing||!editing.replacing)return;
  if(event.inputType==='deleteContentBackward'&&el.selectionStart===0&&el.selectionEnd===el.value.length)el.setSelectionRange(el.value.length,el.value.length);
  if(editing.field==='weight'&&['.',','].includes(event.data)){
    event.preventDefault();if(!/[.,]/.test(el.value))setEdited((el.value||'0')+event.data);el.setSelectionRange(el.value.length,el.value.length);
  }
  editing.replacing=false;
});
document.addEventListener('input',event=>{
  const el=event.target;
  if(el.dataset.comment){
    const occurrence=getObject().exercises.find(o=>o.id===el.dataset.comment);
    change(()=>occurrence.comment=el.value,{redraw:false});return;
  }
  if(el.dataset.value){if(!editing||editing.set!==el.dataset.set||editing.field!==el.dataset.value)showTape(el);setEdited(el.value);return;}
  if(el.id==='query'||el.id==='pick-query'){ui[el.id==='query'?'query':'pickQuery']=el.value;render();return;}
  if(el.dataset.draft){ui[el.dataset.draft]=el.value;saveUI();return;}
  if(el.dataset.field==='name'){change(()=>getObject().name=el.value,{redraw:false});const start=document.querySelector('.finish-bar [data-action="start"]');if(start){start.disabled=!el.value.trim()||!getObject().exercises.length;const hint=document.querySelector('#start-requirement');if(hint)hint.hidden=!start.disabled;}return;}
  if(el.dataset.exerciseField==='name'){change(()=>book.exercises.find(x=>x.id===ui.page.id).name=el.value,{redraw:false});}
});
document.addEventListener('change',async event=>{const el=event.target;
  if(el.name==='language'){
    setLanguage(el.value);
    try { localStorage.setItem(LANGUAGE,el.value); }
    catch(e){toast((sv?'Språket gäller bara tills sidan laddas om. ':'Language applies until reload. ')+e.message);}
    render();
    document.getElementById(el.id).focus({preventScroll:true});
    return;
  }
  if(el.id==='sort'){ui.sort=el.value;render();}
  if(el.id==='rest-toggle'){
    change(()=>book.rest=el.checked);
    const toggle=document.querySelector('#rest-toggle');
    toggle.closest('details').open=true;
    toggle.focus({preventScroll:true});
  }
  if(el.dataset.exerciseField&&el.dataset.exerciseField!=='name')change(()=>book.exercises.find(x=>x.id===ui.page.id)[el.dataset.exerciseField]=el.value);
  if(el.dataset.draft){ui[el.dataset.draft]=el.value;saveUI();}
  if(el.id==='import'&&el.files[0]){try{if(el.files[0].size>20*1024*1024)throw Error(t('Backup exceeds the 20 MB import limit.'));pendingImport=M.decode(await el.files[0].text());render();}catch(e){const errorEl=document.querySelector('#import-error');errorEl.hidden=false;errorEl.textContent=`${t('Backup was not imported.')} ${e.message}`;el.value='';}}
});
document.addEventListener('focusin',event=>{if(rendering)return;if(event.target.dataset.value)showTape(event.target);else if(!event.target.closest('.tape')&&!event.target.closest('.fullscreen-corner'))closeTape();});
document.addEventListener('pointerdown',event=>{const grip=event.target.closest('.tape-grip');if(grip&&editing){drag={y:event.clientY,value:document.getElementById(`${editing.field}-${editing.set}`).value,grip,pointerId:event.pointerId,active:false};}else if(!event.target.closest('.tape')&&!event.target.closest('.fullscreen-corner')&&!event.target.dataset.value)closeTape();});
document.addEventListener('pointermove',event=>{if(!drag||!editing)return;if(Math.abs(drag.y-event.clientY)<8&&!drag.active)return;event.preventDefault();if(!drag.active){drag.active=true;drag.grip.setPointerCapture(event.pointerId);}const delta=Math.trunc((drag.y-event.clientY)/46);let v=drag.value;for(let i=0;i<Math.min(500,Math.abs(delta));i++)v=stepped(v,editing.field,Math.sign(delta));setEdited(v);});
document.addEventListener('pointerup',()=>{if(drag?.active&&editing){editing.replacing=true;document.getElementById(`${editing.field}-${editing.set}`)?.select();}drag=null;});
document.addEventListener('pointercancel',()=>drag=null);
document.addEventListener('keydown',event=>{if(event.key==='Enter'&&['workout-name','exercise-name','query','pick-query'].includes(event.target.id)){event.preventDefault();event.target.blur();return;}if(event.key==='Escape'){const opened=document.querySelector('details.menu[open]');if(opened){if(ui.historyMenu)setHistoryMenu(false);else opened.open=false;opened.querySelector('summary')?.focus();event.preventDefault();return;}}if(event.target.id==='custom-name'&&event.key==='Enter'){event.preventDefault();document.querySelector('[data-action="create-custom"]')?.click();return;}if((event.target.dataset.value||event.target.closest('.tape'))&&editing){if(['ArrowUp','ArrowDown'].includes(event.key)){event.preventDefault();const o=getObject().exercises.find(o=>o.id===editing.occ),r=o.sets.find(r=>r.id===editing.set);setEdited(stepped(r[editing.field],editing.field,event.key==='ArrowUp'?-1:1));editing.replacing=true;if(event.target.dataset.value)event.target.select();}if(['Enter','Escape'].includes(event.key)){event.preventDefault();event.target.blur();closeTape();}}else if(event.key==='Escape'){if(ui.link){ui.link=null;render();}else if(ui.picker){back();}else if(ui.page){back();}}});
document.addEventListener('toggle',event=>{if(event.target.classList?.contains('custom')){ui.custom=event.target.open;saveUI();}},true);
function updateFullscreen(){const el=document.querySelector('#fullscreen');if(!el)return;const label=document.fullscreenElement?t('Exit fullscreen'):t('Fullscreen');el.innerHTML=glyph(document.fullscreenElement?'exit':'fullscreen');el.setAttribute('aria-pressed',String(!!document.fullscreenElement));el.setAttribute('aria-label',label);el.dataset.help=label;const tip=document.querySelector('#fullscreen-tip');if(tip)tip.textContent=label+t(' · Escape exits');}
document.addEventListener('fullscreenchange',()=>{updateFullscreen();if(editing){const input=document.getElementById(`${editing.field}-${editing.set}`);if(input){const selection=[input.selectionStart,input.selectionEnd];showTape(input);input.setSelectionRange(...selection);}}});
let helpTimer=null,helpConsumed=false;
document.addEventListener('pointerdown',event=>{const target=event.target.closest('[data-help]');if(!target)return;helpConsumed=false;helpTimer=setTimeout(()=>{helpConsumed=true;target.classList.add('show-help');target.closest('.fullscreen-corner')?.classList.add('show-help');setTimeout(()=>{target.classList.remove('show-help');target.closest('.fullscreen-corner')?.classList.remove('show-help');},2200);},550);});
document.addEventListener('pointerup',()=>clearTimeout(helpTimer));
document.addEventListener('pointercancel',()=>clearTimeout(helpTimer));
document.addEventListener('click',event=>{if(helpConsumed&&event.target.closest('[data-help]')){event.preventDefault();event.stopImmediatePropagation();helpConsumed=false;}},true);
// Reorder.kt: hold the actual card and move it in the list. A vertical scroll before
// the hold cancels pickup. SetLine's horizontal gesture remains separate.
let objectGesture=null,gestureClickUntil=0,objectFrame=null;
function gestureList(kind){return kind==='workout'?book.workouts:kind==='exercise'?book.exercises:getObject()?.exercises;}
function updateHeldCard(x,y){
  const g=objectGesture;if(!g?.held)return;g.x=x;g.y=y;
  const list=gestureList(g.kind),cards=[...document.querySelectorAll(`[data-reorder="${g.kind}"]`)];
  const target=cards.find(el=>el!==g.element&&(()=>{const b=el.getBoundingClientRect();return x>=b.left&&x<=b.right&&y>=b.top&&y<=b.bottom;})());
  if(target&&list){const from=list.findIndex(o=>o.id===g.id),to=list.findIndex(o=>o.id===target.dataset.id);if(from>=0&&to>=0&&from!==to){M.move(list,from,to-from);save();target.parentNode.insertBefore(g.element,from<to?target.nextSibling:target);}}
  g.element.style.transform='none';const box=g.element.getBoundingClientRect();
  g.element.style.transform=`translate(${x-g.offsetX-box.left}px,${y-g.offsetY-box.top}px)`;
}
function scrollHeldCard(){
  const g=objectGesture;if(!g?.held)return;
  const edge=72,step=g.y<edge?-Math.min(18,(edge-g.y)/5):g.y>innerHeight-edge?Math.min(18,(g.y-innerHeight+edge)/5):0;
  if(step){window.scrollBy(0,step);updateHeldCard(g.x,g.y);}objectFrame=requestAnimationFrame(scrollHeldCard);
}
function finishObjectGesture(cancel=false){
  const g=objectGesture;if(!g)return;clearTimeout(g.timer);cancelAnimationFrame(objectFrame);objectGesture=null;
  if(g.held){g.element.classList.remove('is-held');g.element.style.transform='';document.body.classList.remove('holding-card');gestureClickUntil=Date.now()+450;const y=scrollY;render();window.scrollTo(0,y);}
  if(g.swiping){gestureClickUntil=Date.now()+450;const remove=!cancel&&Math.abs(g.dx)>g.width*.4;g.row.style.transform='';g.element.classList.remove('is-swiping','past-delete');if(remove)deleteSet(g.occ,g.set);}
}
document.addEventListener('pointerdown',event=>{
  gestureClickUntil=0;
  if(event.button!==0||blocked||event.target.closest('.tape,.menu,.fullscreen-corner,.moves'))return;
  finishObjectGesture(true);
  const swipe=event.target.closest('.set-swipe');
  if(swipe){objectGesture={pointer:event.pointerId,element:swipe,row:swipe.querySelector('.set-row'),occ:swipe.dataset.occ,set:swipe.dataset.set,startX:event.clientX,startY:event.clientY,dx:0,width:swipe.clientWidth};return;}
  const element=event.target.closest('[data-reorder]');if(!element||editing||ui.link||ui.picker||event.target.closest('.tool,.add-set,input,textarea,select'))return;
  const box=element.getBoundingClientRect(),g=objectGesture={pointer:event.pointerId,element,kind:element.dataset.reorder,id:element.dataset.id,startX:event.clientX,startY:event.clientY,x:event.clientX,y:event.clientY,offsetX:event.clientX-box.left,offsetY:event.clientY-box.top};
  g.timer=setTimeout(()=>{if(objectGesture!==g)return;g.held=true;g.element.classList.add('is-held');document.body.classList.add('holding-card');g.element.setPointerCapture(g.pointer);gestureClickUntil=Date.now()+450;objectFrame=requestAnimationFrame(scrollHeldCard);},500);
});
document.addEventListener('pointermove',event=>{
  const g=objectGesture;if(!g||event.pointerId!==g.pointer)return;
  if(g.held){event.preventDefault();updateHeldCard(event.clientX,event.clientY);return;}
  const dx=event.clientX-g.startX,dy=event.clientY-g.startY;
  if(g.row){
    if(!g.swiping&&Math.abs(dy)>12&&Math.abs(dy)>Math.abs(dx)){finishObjectGesture(true);return;}
    if(!g.swiping&&Math.abs(dx)>14&&Math.abs(dx)>Math.abs(dy)*1.3){closeTape();g.swiping=true;g.element.setPointerCapture(g.pointer);g.element.classList.add('is-swiping');}
    if(g.swiping){event.preventDefault();g.dx=dx;g.row.style.transform=`translateX(${dx}px)`;g.element.classList.toggle('past-delete',Math.abs(dx)>g.width*.4);g.element.style.setProperty('--swipe-side',dx<0?'flex-end':'flex-start');}
  }else if(Math.hypot(dx,dy)>10)finishObjectGesture(true);
},{passive:false});
document.addEventListener('pointerup',()=>finishObjectGesture());
document.addEventListener('pointercancel',()=>finishObjectGesture(true));
document.addEventListener('touchmove',event=>{if(objectGesture?.held||objectGesture?.swiping)event.preventDefault();},{passive:false});
document.addEventListener('contextmenu',event=>{if(!event.target.matches('input,textarea')&&event.target.closest('[data-reorder],.set-swipe'))event.preventDefault();});
document.addEventListener('click',event=>{if(Date.now()<gestureClickUntil){event.preventDefault();event.stopImmediatePropagation();}},true);
document.addEventListener('keydown',event=>{if(event.key==='Escape'&&objectGesture){finishObjectGesture(true);event.preventDefault();event.stopImmediatePropagation();}if(event.key===t('Delete')&&event.target.classList.contains('set-swipe')){event.preventDefault();deleteSet(event.target.dataset.occ,event.target.dataset.set);}},true);
window.addEventListener('storage',e=>{if(e.key===KEY&&e.newValue!==lastRaw){blocked=true;conflict=true;error=()=>t('Training changed in another tab. Reload saved training before editing here. Your current copy can still be downloaded as JSON.');render();}});
window.addEventListener('resize',()=>{if(editing){const input=document.getElementById(`${editing.field}-${editing.set}`);if(input){const selection=[input.selectionStart,input.selectionEnd];showTape(input);input.setSelectionRange(...selection);}}});
window.addEventListener('pagehide',()=>{rememberScroll();saveUI();});
window.addEventListener('beforeunload',event=>{if(error&&!blocked){event.preventDefault();event.returnValue='';}});
window.addEventListener('hashchange',()=>{const tab=location.hash.slice(1);if(['workouts','exercises','history'].includes(tab)&&ui.tab!==tab)navigate(null,tab);});
setInterval(()=>{const now=Date.now();document.querySelectorAll('[data-duration]').forEach(el=>el.textContent=nativeMinutes(now-Number(el.dataset.duration)));document.querySelectorAll('[data-rest]').forEach(el=>el.textContent=elapsed(now-Number(el.dataset.rest)));document.querySelectorAll('[data-session-time]').forEach(el=>el.textContent=elapsed(now-Number(el.dataset.sessionTime)));},1000);
render();
window.scrollTo(0,ui.scrolls?.[viewKey()]||0);
