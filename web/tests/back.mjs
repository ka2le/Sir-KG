import {chromium,expect} from '@playwright/test';
const browser=await chromium.launch({headless:true}),page=await browser.newPage({viewport:{width:412,height:915}}),base=process.env.SIR_KG_URL||'http://127.0.0.1:47132/Sir-KG/';
page.on('pageerror',e=>console.error('Page error:',e.message));
const action=a=>page.locator(`[data-action="${a}"]`).first().click();
try{
  await page.goto(base);await action('new-workout');await page.locator('#workout-name').fill('Back flow');await page.goBack();await expect(page.getByRole('heading',{name:'Workouts',exact:true})).toBeVisible();await action('edit-workout');await expect(page.locator('#workout-name')).toHaveValue('Back flow');
  await action('open-picker');await page.goBack();await expect(page.locator('#workout-name')).toBeVisible();
  await action('open-picker');await page.locator('#pick-query').fill('Cable press');await action('custom-exercise');await expect(page.locator('#exercise-name')).toHaveValue('Cable press');await page.goBack();await expect(page.locator('.exercise-card')).toContainText('Cable press');
  await page.getByLabel('Cable press set 1 weight in kg',{exact:true}).click();await page.goBack();await expect(page.getByRole('group',{name:'Number keypad'})).toHaveCount(0);await expect(page.locator('#workout-name')).toBeVisible();
  await page.goBack();await expect(page.getByRole('heading',{name:'Workouts',exact:true})).toBeVisible();await action('edit-workout');await page.reload();await action('back');await expect(page.getByRole('heading',{name:'Workouts',exact:true})).toBeVisible();
  console.log('Browser/toolbar Back passed: draft retention, chooser, contextual creation, editor dismissal and reload');
}catch(e){console.error((await page.locator('body').innerText()).slice(0,2000));throw e;}finally{await browser.close();}
