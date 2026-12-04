import {chromium,expect} from '@playwright/test';
import {fileURLToPath} from 'node:url';
import assert from 'node:assert/strict';
import {mkdir} from 'node:fs/promises';
import {fixture} from './parity-fixture.mjs';
const browser=await chromium.launch({headless:true});
const context=await browser.newContext({viewport:{width:360,height:800},hasTouch:true});
const page=await context.newPage(),errors=[];page.on('pageerror',e=>errors.push(e.message));
const action=a=>page.locator(`[data-action="${a}"]:visible`).first().click();
const book=fixture(),longName='Alternating incline dumbbell chest press';
book.workouts[0].exercises[0].name=longName;
await page.addInitScript(book=>{if(!localStorage.getItem('sir-kg.web.book.v1'))localStorage.setItem('sir-kg.web.book.v1',JSON.stringify(book));},book);
try{
  await page.goto(process.env.SIR_KG_URL||'http://127.0.0.1:47132/Sir-KG/');
  await action('edit-workout');
  const first=page.locator('.exercise-card').first(),name=first.locator('h2'),unit=first.locator('.exercise-label .column-unit');
  assert.ok((await name.boundingBox()).x+(await name.boundingBox()).width<=(await unit.boundingBox()).x,'Long exercise names must leave room for their kg unit');
  await mkdir(new URL('../test-results/',import.meta.url),{recursive:true});await page.screenshot({path:fileURLToPath(new URL('../test-results/cleanup-headings.png',import.meta.url))});
  const weight=page.getByLabel(`${longName} set 1 weight in kg`,{exact:true}),next=page.getByLabel(`${longName} set 2 weight in kg`,{exact:true}),nextY=(await next.boundingBox()).y;
  await weight.tap();await expect(page.locator('.tape-last')).toBeVisible();await expect(page.locator('.tape-record')).toBeVisible();
  await page.screenshot({path:fileURLToPath(new URL('../test-results/cleanup-tape-marks.png',import.meta.url))});
  assert.equal((await next.boundingBox()).y,nextY,'Opening the keypad must not move the next set');
  await weight.fill('42.25');await weight.press('ArrowUp');await expect(weight).toHaveValue('42');await weight.press('ArrowDown');await expect(weight).toHaveValue('42.25');
  await weight.fill('0.5');await expect(page.locator('.tape [data-number="0"]')).toBeVisible();await expect(page.getByRole('button',{name:`Remove ${longName} set 1`,exact:true})).toBeVisible();
  await page.locator('.tape [data-number="0"]').tap();await expect(weight).toHaveValue('0');
  await page.getByRole('button',{name:`Remove ${longName} set 1`,exact:true}).tap();await expect(first.locator('.set-row')).toHaveCount(2);await expect(page.locator('.tape')).toHaveCount(0);
  await action('undo');await expect(first.locator('.set-row')).toHaveCount(3);await expect(weight).toHaveValue('0');
  const reps=page.getByLabel(`${longName} set 1 reps`,{exact:true});await reps.tap();await reps.fill('1');await expect(page.locator('.tape [data-number="2"]')).toBeVisible();await expect(page.getByRole('button',{name:`Remove ${longName} set 1`,exact:true})).toBeVisible();await reps.press('Escape');
  // Contextual creation uses the ordinary editor, then returns directly to the workout.
  for(const customName of ['Cable fly','Chest press']){
    await action('open-picker');await page.locator('#pick-query').fill(customName);await action('custom-exercise');await expect(page.locator('#exercise-name')).toBeFocused();await expect(page.locator('#exercise-name')).toHaveValue(customName);
    await action('back');await expect(page.locator('.picker')).toHaveCount(0);await expect(page.getByRole('button',{name:customName,exact:true})).toBeVisible();
  }
  await expect(page.locator('.exercise-card')).toHaveCount(4);
  await page.setViewportSize({width:1000,height:700});await expect(weight).toHaveValue('0');await expect(reps).toHaveValue('1');
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth),false);
  await page.setViewportSize({width:360,height:800});await weight.scrollIntoViewIfNeeded();await weight.tap();
  await mkdir(new URL('../test-results/',import.meta.url),{recursive:true});
  await page.screenshot({path:fileURLToPath(new URL('../test-results/cleanup-after.png',import.meta.url)),fullPage:true});
  await weight.press('Escape');await page.reload();await expect(weight).toHaveValue('0');await expect(reps).toHaveValue('1');
  assert.deepEqual(errors,[]);
  console.log('Cleanup passed: long native-column headings; LAST/PB tape marks; off-step value retention; zero/rep lower end; local Delete and Undo; consecutive contextual custom creation; compact/wide state and reload.');
}finally{await browser.close();}
