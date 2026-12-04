import {fileURLToPath} from 'node:url';
import {chromium,expect} from '@playwright/test';
import {mkdir,readFile,writeFile} from 'node:fs/promises';
const base=process.env.SIR_KG_URL||'http://127.0.0.1:4173/Sir-KG/';
await mkdir(new URL('../test-results/',import.meta.url),{recursive:true});
const browser=await chromium.launch({headless:true});
const context=await browser.newContext({viewport:{width:1280,height:900},acceptDownloads:true});
const page=await context.newPage(),errors=[];page.on('pageerror',e=>errors.push(e.message));
const click=a=>page.locator(`[data-action="${a}"]`).first().click();
const book=()=>page.evaluate(()=>JSON.parse(localStorage.getItem('sir-kg.web.book.v1')));
try{
  await page.goto(base);await expect(page.getByText('No workouts yet.',{exact:true})).toBeVisible();
  await click('new-workout');await page.getByLabel('Workout name',{exact:true}).fill('Upper A');
  await click('open-picker');await page.getByRole('button',{name:/Bench press Chest/}).click();await page.getByRole('button',{name:/Row Back/}).click();await click('close-picker');
  const cards=page.locator('.exercise-card');await expect(cards).toHaveCount(2);
  await cards.nth(0).locator('summary').click();await click('begin-link');await page.locator('[data-action="link"]').click();await click('end-link');await expect(page.locator('.group-tag').first()).toHaveText('A1');
  await page.getByLabel('Bench press set 1 weight in kg',{exact:true}).fill('40');await page.getByLabel('Bench press set 1 reps',{exact:true}).fill('8');
  await expect(page.getByLabel('Bench press set 3 weight in kg',{exact:true})).toHaveValue('40');await expect(page.getByLabel('Bench press set 3 reps',{exact:true})).toHaveValue('8');
  await page.getByLabel('Bench press set 2 reps',{exact:true}).fill('6');await page.getByLabel('Bench press set 1 weight in kg',{exact:true}).fill('42.5');await expect(page.getByLabel('Bench press set 2 weight in kg',{exact:true})).toHaveValue('40');
  await click('close-tape');await click('start');await expect(page.getByText('In progress',{exact:true}).first()).toBeVisible();
  await page.getByLabel('Complete Bench press set 1',{exact:true}).click();await expect(page.locator('[data-rest]')).toBeVisible();
  const saved=await book();await page.reload();await expect(page.getByLabel('Uncheck Bench press set 1',{exact:true})).toBeVisible();if((await book()).active!==saved.active)throw Error('Session did not resume');
  await page.getByRole('link',{name:'Exercises',exact:true}).click();await expect(page.locator('.continue')).toContainText('Upper A');await click('continue');
  await page.setViewportSize({width:360,height:800});await expect(page.getByLabel('Bench press set 1 weight in kg',{exact:true})).toHaveValue('42.5');if(await page.evaluate(()=>document.documentElement.scrollWidth>innerWidth))throw Error('Compact horizontal overflow');
  await page.screenshot({path:fileURLToPath(new URL('../test-results/session-mobile.png',import.meta.url)),fullPage:true});
  await page.setViewportSize({width:900,height:550});await page.getByLabel('Row set 1 weight in kg',{exact:true}).fill('18.5');await page.getByLabel('Row set 1 reps',{exact:true}).fill('10');await click('close-tape');
  await page.setViewportSize({width:1280,height:900});await expect(page.getByLabel('Row set 1 weight in kg',{exact:true})).toHaveValue('18.5');
  await page.locator('#fullscreen').click();await expect(page.locator('#fullscreen')).toHaveText('Exit fullscreen');await page.locator('#fullscreen').click();await expect(page.locator('#fullscreen')).toHaveText('Fullscreen');
  await page.getByLabel('Complete Row set 1',{exact:true}).click();await click('finish');await expect(page.getByText('Partial',{exact:false}).first()).toBeVisible();
  await page.getByRole('link',{name:'History',exact:true}).click();await expect(page.locator('.history-total')).toContainText('525.0'.replace('.0','')); // 42.5×8 + 18.5×10
  const csvDownload=page.waitForEvent('download');await page.getByLabel('History exports').click();await click('csv');const csv=await (await csvDownload).path();const content=await readFile(csv,'utf8');if(!content.includes('"Upper A"')||!content.includes('"42.5"'))throw Error('CSV missing training values');
  await click('open-session');await click('again');await expect(page.getByLabel('Complete Bench press set 1',{exact:true})).toBeVisible();await expect(page.getByLabel('Bench press set 1 weight in kg',{exact:true})).toHaveValue('42.5');
  await page.screenshot({path:fileURLToPath(new URL('../test-results/session-desktop.png',import.meta.url)),fullPage:true});
  await page.locator('.header-actions summary').click();await click('data');
  const jsonDownload=page.waitForEvent('download');await click('backup');const backupPath=await (await jsonDownload).path();const backup=JSON.parse(await readFile(backupPath,'utf8'));if(backup.sessions.length!==2)throw Error('Backup missing sessions');
  await page.locator('#import').setInputFiles({name:'invalid.json',mimeType:'application/json',buffer:Buffer.from('{bad')});await expect(page.locator('#import-error')).toContainText('not imported');if((await book()).sessions.length!==2)throw Error('Bad import changed book');
  await page.locator('#import').setInputFiles({name:'backup.json',mimeType:'application/json',buffer:Buffer.from(JSON.stringify(backup))});await expect(page.locator('.import-preview')).toBeVisible();await click('apply-import');await click('continue');
  // Native entry, arrows and a touch-like tape drag use the same follower contract.
  const input=page.getByLabel('Bench press set 2 weight in kg',{exact:true});await input.click();await input.press('ArrowUp');await expect(input).toHaveValue('41');await input.press('Enter');
  await page.getByRole('button',{name:'Bench press',exact:true}).first().click();await expect(page.locator('.records')).toContainText('42.5');
  // Browser print layout is generated by the actual command, with the print dialog stubbed only.
  await click('back');await page.evaluate(()=>window.print=()=>{});await page.getByLabel('Workout options').click();await click('print-object');await expect(page.locator('#print')).toContainText('Upper A');
  await page.emulateMedia({media:'print'});await page.pdf({path:fileURLToPath(new URL('../test-results/workout.pdf',import.meta.url)),format:'A4'});await page.emulateMedia({media:'screen'});
  // A concurrent tab must not silently overwrite training.
  const other=await context.newPage();await other.goto(base);await other.evaluate(()=>{const key='sir-kg.web.book.v1',b=JSON.parse(localStorage.getItem(key));b.rest=!b.rest;localStorage.setItem(key,JSON.stringify(b));});await expect(page.locator('#storage-error')).toContainText('another tab');await click('retry');await expect(page.locator('#storage-error')).toBeHidden();await other.close();
  if(errors.length)throw Error(errors.join('\n'));
  await writeFile(new URL('../test-results/result.json',import.meta.url),JSON.stringify({url:base,passed:true,checks:['create and order superset','direct decimal entry','follower protection','active set and timer','reload resume','continue navigation','360px and landscape reflow','fullscreen enter/exit','partial history and records','train again','CSV download','JSON backup, rejected malformed import and restore','keyboard tape entry','print/PDF content','multi-tab conflict recovery'],pageErrors:errors},null,2));
  console.log('Browser workflow passed:',base);
}catch(error){await page.screenshot({path:fileURLToPath(new URL('../test-results/failure.png',import.meta.url)),fullPage:true});console.error(await page.locator('body').innerText());throw error;}finally{await browser.close();}


