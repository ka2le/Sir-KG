import {chromium,expect} from '@playwright/test';
import assert from 'node:assert/strict';
const browser=await chromium.launch({headless:true}),context=await browser.newContext({viewport:{width:360,height:800}}),page=await context.newPage();
const base=process.env.SIR_KG_URL||'http://127.0.0.1:47132/Sir-KG/';
try{
  await page.goto(base);
  await page.evaluate(()=>localStorage.setItem('sir-kg.web.book.v1','{unreadable'));
  await page.reload();await expect(page.locator('#storage-error')).toContainText('original is kept');
  await page.locator('[data-action="new-workout"]').click();
  assert.equal(await page.evaluate(()=>localStorage.getItem('sir-kg.web.book.v1')),'{unreadable');
  // Restore a valid file externally, then use the on-screen recovery action.
  await page.evaluate(async()=>{const M=await import('./model.js');localStorage.setItem('sir-kg.web.book.v1',M.encode(M.freshBook()));});
  await page.locator('[data-action="retry"]').click();await expect(page.locator('#storage-error')).toBeHidden();
  await page.locator('[data-action="new-workout"]').click();await page.locator('#workout-name').fill('Recovery check');
  await page.locator('[data-action="open-picker"]').click();await page.locator('[data-action="choose"][data-id="classic-0"]').click();await page.locator('[data-action="close-picker"]').first().click();
  const weight=page.getByLabel('Bench press set 1 weight in kg',{exact:true});await weight.click();await weight.fill('20');
  const grip=page.getByRole('slider'),box=await grip.boundingBox();await page.mouse.move(box.x+20,box.y+20);await page.mouse.down();await page.mouse.move(box.x+20,box.y-72);await page.mouse.up();await expect(weight).toHaveValue('21');
  await page.locator('[data-action="close-tape"]').click();
  // A failed local write keeps edits in memory and offers a truthful retry.
  await page.evaluate(()=>{window.originalStorageWrite=Storage.prototype.setItem;Storage.prototype.setItem=function(key,value){if(key==='sir-kg.web.book.v1')throw new DOMException('Fixture quota exceeded','QuotaExceededError');return window.originalStorageWrite.call(this,key,value);};});
  await page.locator('#workout-name').fill('Pending training');await expect(page.locator('#storage-error')).toContainText('could not be saved');
  await expect(page.locator('#workout-name')).toHaveValue('Pending training');
  await page.evaluate(()=>Storage.prototype.setItem=window.originalStorageWrite);await page.locator('[data-action="retry"]').click();
  await expect(page.locator('#storage-error')).toBeHidden();await page.reload();await expect(page.locator('#workout-name')).toHaveValue('Pending training');
  await page.locator('#fullscreen').click();await expect(page.locator('#fullscreen')).toHaveAttribute('aria-label','Exit fullscreen');
  await page.evaluate(()=>document.exitFullscreen());await expect(page.locator('#fullscreen')).toHaveAttribute('aria-label','Fullscreen');
  await page.evaluate(()=>Object.defineProperty(document,'fullscreenEnabled',{get:()=>false,configurable:true}));
  await page.locator('#fullscreen').click();await expect(page.locator('#fullscreen-help')).toContainText('unavailable in this browser');
  await expect(page.locator('#workout-name')).toHaveValue('Pending training');
  console.log('Recovery passed: unreadable book preserved, blocked edits, retry, tape drag, pending-write retry, external fullscreen exit and unsupported fallback.');
}finally{await browser.close();}
