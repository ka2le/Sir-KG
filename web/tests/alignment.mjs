import {chromium,expect} from '@playwright/test';
import assert from 'node:assert/strict';
import * as M from '../model.js';
import {mkdir} from 'node:fs/promises';
import {fileURLToPath} from 'node:url';
const b=M.freshBook(),w={id:M.id(),name:'Alignment fixture',exercises:b.exercises.slice(0,3).map(e=>M.occurrence(b,e))};b.workouts.push(w);
M.link(w.exercises,w.exercises[0].id,w.exercises[1].id);
for(let i=0;i<30;i++)b.exercises.push({id:M.id(),name:`Z custom ${String(i).padStart(2,'0')}`,equipment:'Dumbbell',part:'Other'});
const browser=await chromium.launch({headless:true}),context=await browser.newContext({viewport:{width:360,height:800},hasTouch:true}),page=await context.newPage();
const errors=[];page.on('pageerror',e=>errors.push(e.message));
await page.addInitScript(({book,workout})=>{if(!localStorage.getItem('sir-kg.web.book.v1')){localStorage.setItem('sir-kg.web.book.v1',book);localStorage.setItem('sir-kg.web.view.v1',JSON.stringify({tab:'workouts',page:{type:'workout',id:workout}}));}},{book:M.encode(b),workout:w.id});
const action=a=>page.locator(`[data-action="${a}"]:visible`).first().click();
const snapshot=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('sir-kg.web.book.v1')));
const touch=await context.newCDPSession(page);
async function swipe(x,y,to){await touch.send('Input.dispatchTouchEvent',{type:'touchStart',touchPoints:[{x,y,id:1}]});for(let i=1;i<=8;i++){await touch.send('Input.dispatchTouchEvent',{type:'touchMove',touchPoints:[{x:x+(to-x)*i/8,y,id:1}]});await new Promise(r=>setTimeout(r,16));}}
const endSwipe=()=>touch.send('Input.dispatchTouchEvent',{type:'touchEnd',touchPoints:[]});
try{
  await page.goto(process.env.SIR_KG_URL||'http://127.0.0.1:47132/Sir-KG/');
  await page.locator('.exercise-card').first().locator('summary').click();await action('remove-occurrence');await action('undo');await expect(page.locator('.group-tag')).toHaveCount(2);
  await page.locator('.exercise-card').first().locator('summary').click();await action('replace');await expect(page.locator('.picker [data-id="classic-1"]')).toHaveCount(0);await page.locator('.picker [data-id="classic-0"]').click();await expect(page.locator('.picker')).toHaveCount(0);
  let box=await page.locator('.set-swipe').first().boundingBox();const before=(await snapshot()).workouts[0].exercises[0].sets.map(s=>s.id);
  await swipe(box.x+box.width-20,box.y+24,box.x+box.width-70);await expect(page.locator('.is-swiping .swipe-delete')).toBeVisible();await endSwipe();assert.deepEqual((await snapshot()).workouts[0].exercises[0].sets.map(s=>s.id),before);
  await swipe(box.x+box.width-20,box.y+24,box.x+20);await endSwipe();await expect(page.locator('.exercise-card').first().locator('.set-swipe')).toHaveCount(2);await action('undo');assert.deepEqual((await snapshot()).workouts[0].exercises[0].sets.map(s=>s.id),before);
  const cards=page.locator('.exercise-card'),source=await cards.nth(0).boundingBox(),target=await cards.nth(1).boundingBox();
  await page.mouse.move(source.x+12,source.y+24);await page.mouse.down();await new Promise(r=>setTimeout(r,500));await expect(page.locator('.is-held')).toBeVisible();await page.mouse.move(target.x+12,target.y+100,{steps:8});await page.mouse.up();assert.equal((await snapshot()).workouts[0].exercises[1].exercise,'classic-0');await expect(page.locator('#workout-name')).toBeVisible();
  const row=page.locator('.exercise-card').first().locator('.set-swipe').first();await row.focus();await page.keyboard.press('Delete');await expect(page.locator('.exercise-card').first().locator('.set-swipe')).toHaveCount(2);await action('undo');
  await page.locator('.exercise-card').nth(1).locator('summary').click();await action('begin-link');const partner=page.locator('[data-action="link"]').first();await expect(partner).toHaveAttribute('aria-pressed','true');await partner.click();await expect(page.locator('[data-action="link"]').first()).toHaveAttribute('aria-pressed','false');await page.locator('[data-action="link"]').first().click();await action('end-link');
  await page.locator('[data-action="open-picker"]').scrollIntoViewIfNeeded();const y=await page.evaluate(()=>scrollY);assert.ok(y>100);await action('open-picker');await page.locator('#pick-query').fill('Z custom');await action('custom-exercise');await expect(page.locator('#exercise-name')).toHaveValue('Z custom');await page.locator('#exercise-name').fill('Contextual custom');await action('back');await expect.poll(()=>page.evaluate(()=>scrollY)).toBe(y);await expect(page.locator('.exercise-card')).toHaveCount(4);
  await action('back');await page.getByRole('link',{name:'Exercises',exact:true}).click();await page.locator('[data-action="exercise"]').last().scrollIntoViewIfNeeded();const listY=await page.evaluate(()=>scrollY);await page.locator('[data-action="exercise"]').last().click();await action('back');await expect.poll(()=>page.evaluate(()=>scrollY)).toBe(listY);
  await mkdir(new URL('../test-results/',import.meta.url),{recursive:true});await page.screenshot({path:fileURLToPath(new URL('../test-results/alignment-current.png',import.meta.url))});assert.deepEqual(errors,[]);
  console.log('Alignment passed: source/partner toggles, short/full swipe and Undo, held-card reorder, keyboard deletion, contextual creation and independent chooser/editor scroll.');
}finally{await browser.close();}
