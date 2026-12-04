import {chromium,expect} from '@playwright/test';
import assert from 'node:assert/strict';
import {fixture} from './parity-fixture.mjs';
const browser=await chromium.launch({headless:true}),page=await browser.newPage({viewport:{width:412,height:915}}),base=process.env.SIR_KG_URL||'http://127.0.0.1:47132/Sir-KG/';
try{
  await page.goto(base);await page.evaluate(b=>localStorage.setItem('sir-kg.web.book.v1',JSON.stringify(b)),fixture());await page.reload();await page.locator('[data-action="edit-workout"]').first().click();await page.getByLabel('Bench press set 1 weight in kg',{exact:true}).click();
  for(const width of [412,360,1100]){await page.setViewportSize({width,height:800});await page.evaluate(()=>new Promise(r=>requestAnimationFrame(()=>requestAnimationFrame(r))));const pad=await page.getByRole('group',{name:'Number keypad'}).boundingBox();assert(pad.x>=8&&pad.x+pad.width<=width-8,'Number keypad must fit the viewport with its native edge inset');}
  await page.keyboard.press('Escape');await page.locator('[data-action="start"]').click();await expect(page.locator('.check svg').first()).toBeVisible();console.log('Keypad viewport fit and visible completion control passed');
}finally{await browser.close();}
