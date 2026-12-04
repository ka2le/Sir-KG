import {chromium,expect} from '@playwright/test';
import assert from 'node:assert/strict';
import * as M from '../model.js';
const b=M.freshBook(),w={id:M.id(),name:'Alignment fixture',exercises:b.exercises.slice(0,3).map(e=>M.occurrence(b,e))};b.workouts.push(w);
M.link(w.exercises,w.exercises[0].id,w.exercises[1].id);
const session=M.start(b,w,1000);session.exercises[0].sets[0]={...M.setRow('24','8'),done:true};session.ended=2000;b.active=null;
for(let i=0;i<30;i++)b.exercises.push({id:M.id(),name:`Z custom ${String(i).padStart(2,'0')}`,equipment:'Dumbbell',part:'Other'});
const browser=await chromium.launch({headless:true}),context=await browser.newContext({viewport:{width:360,height:800}}),page=await context.newPage();
const errors=[];page.on('pageerror',e=>errors.push(e.message));
await page.addInitScript(({book,workout})=>{if(!localStorage.getItem('sir-kg.web.book.v1')){localStorage.setItem('sir-kg.web.book.v1',book);localStorage.setItem('sir-kg.web.view.v1',JSON.stringify({tab:'workouts',page:{type:'workout',id:workout}}));}},{book:M.encode(b),workout:w.id});
const action=(a)=>page.locator(`[data-action="${a}"]`).first().click();
const snapshot=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('sir-kg.web.book.v1')));
try{
  await page.goto(process.env.SIR_KG_URL||'http://127.0.0.1:4173/Sir-KG/');
  const first=page.locator('.exercise-card').first();await first.locator('summary').click();await action('remove-occurrence');await action('undo');await expect(page.locator('.group-tag')).toHaveCount(2);
  await first.locator('summary').click();await action('replace');await expect(page.locator('.picker [data-id="classic-1"]')).toHaveCount(0);await page.locator('.picker [data-id="classic-0"]').click();await expect(page.locator('.picker')).toHaveCount(0);
  await first.locator('summary').click();await action('replace');await page.locator('.picker [data-id="classic-4"]').click();await expect(first).toContainText('Row');
  await first.locator('summary').click();await page.getByLabel('Move Row down',{exact:true}).click();await action('undo');
  let state=await snapshot();assert.equal(state.workouts[0].exercises[1].exercise,'classic-0');assert.equal(state.workouts[0].exercises[0].exercise,'classic-1');
  const weight=page.getByLabel('Bench press set 1 weight in kg',{exact:true});await weight.fill('24');await weight.press('Enter');await weight.click();await weight.press('Backspace');await expect(weight).toHaveValue('2');await weight.press('8');await expect(weight).toHaveValue('28');
  await weight.fill('24');await weight.press('Enter');await weight.click();await weight.press(',');await weight.press('5');await expect(weight).toHaveValue('24,5');
  await weight.fill('32.5');await weight.press('ArrowUp');await expect(weight).toHaveValue('33');await weight.press('Enter');
  await page.getByRole('link',{name:'Exercises',exact:true}).click();await page.locator('[data-action="exercise"]').last().scrollIntoViewIfNeeded();const y=await page.evaluate(()=>scrollY);assert.ok(y>500);await page.locator('[data-action="exercise"]').last().click();await action('back');await expect.poll(()=>page.evaluate(()=>scrollY)).toBe(y);
  await page.getByRole('link',{name:'Workouts',exact:true}).click();await action('edit-workout');await page.getByRole('button',{name:'Bench press',exact:true}).click();await page.getByLabel('Exercise options',{exact:true}).click();await action('delete-exercise');await page.getByRole('link',{name:'History',exact:true}).click();await action('open-session');await page.getByRole('button',{name:'Bench press',exact:true}).click();await expect(page.locator('.records')).toContainText('24');await expect(page.getByRole('heading',{name:'Bench press',exact:true})).toBeVisible();
  await page.addInitScript(()=>localStorage.setItem('sir-kg.web.view.v1','{broken'));await page.reload();await expect(page.locator('#storage-error')).toBeHidden();await expect(page.getByRole('heading',{name:'Workouts',exact:true})).toBeVisible();
  assert.deepEqual(errors,[]);console.log('Alignment interactions passed: Undo groups and reordered replacements, eligible chooser, Backspace/comma/scale, scroll restoration, historical catalogue fallback, malformed view recovery.');
}finally{await browser.close();}
