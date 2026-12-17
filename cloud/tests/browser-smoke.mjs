// Run only against the local synthetic fixture, not the live site.
import assert from 'node:assert/strict';
import { mkdir } from 'node:fs/promises';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE||'playwright-core');
const url='http://localhost:'+(process.env.PORT||4135);
const token='synthetic-local-workout-token-not-production';
const chrome=await chromium.launch({
  headless:true,
  ...(process.env.CHROMIUM_EXECUTABLE?{executablePath:process.env.CHROMIUM_EXECUTABLE}:{}),
  args:['--no-sandbox'],
});
const h={'content-type':'application/json',authorization:'Bearer '+token};
const date=new Date();date.setUTCDate(date.getUTCDate()-1);
const yesterday=date.toISOString().slice(0,10);
const send=records=>fetch(url+'/api/logs',{method:'POST',headers:h,body:JSON.stringify({records})});
const pull=async()=>(await (await fetch(url+'/api/logs',{headers:h})).json()).records;
try{
  const context=await chrome.newContext({viewport:{width:375,height:775},timezoneId:'UTC'});
  const page=await context.newPage();
  const errors=[];page.on('pageerror',e=>errors.push(e.message));
  await page.goto(url);
  assert.equal(await page.locator('#dashboard').isVisible(),false);
  await page.getByLabel('Personal access token').fill(token);
  await page.getByRole('button',{name:'Sign in',exact:true}).click();
  await page.getByRole('heading',{name:'Training overview'}).waitFor();
  await page.getByLabel('Dish').fill('Test meal');
  await page.locator('input[name=date]').fill(yesterday);
  await page.getByLabel('Calories (kcal)').fill('410');
  await page.getByRole('button',{name:'Save entry'}).click();
  await page.getByText('Entry saved.',{exact:true}).waitFor();
  assert.equal(await page.getByRole('heading',{name:'Test meal'}).isVisible(),true);
  await page.getByLabel('History date range').selectOption('yesterday');
  assert.equal(await page.getByRole('heading',{name:'Test meal'}).isVisible(),true);
  await page.getByLabel('Entry type').selectOption('sleep');
  await page.locator('input[name=date]').fill(yesterday);
  await page.getByLabel('Hours slept').fill('7.5');
  await page.getByRole('button',{name:'Save entry'}).click();
  await page.getByRole('heading',{name:'Sleep',exact:true}).waitFor();
  assert.equal(await page.getByText('7.5 h',{exact:true}).isVisible(),true);
  assert.equal((await pull()).find(r=>r.kind==='sleep').id,'sleep_'+yesterday);
  assert.equal((await pull()).find(r=>r.kind==='food').data.calories_kcal,410);
  const androidRecord={id:'android_session_123',kind:'workout',updatedAt:new Date().toISOString(),data:{date:yesterday,name:'Android row',sets:3,reps:12,weightKg:20,note:''}};
  assert.equal((await send([androidRecord])).status,200);
  await page.getByRole('button',{name:'Refresh log'}).click();
  await page.getByRole('heading',{name:'Android row'}).waitFor();
  await page.getByRole('heading',{name:'Test meal'}).locator('..').getByRole('button',{name:'Edit'}).click();
  await page.getByLabel('Dish').fill('Updated meal');
  await page.getByRole('button',{name:'Save entry'}).click();
  await page.getByRole('heading',{name:'Updated meal'}).waitFor();
  page.once('dialog',d=>d.accept());
  await page.getByRole('heading',{name:'Updated meal'}).locator('..').getByRole('button',{name:'Delete'}).click();
  await page.getByText('Entry deleted.',{exact:true}).waitFor();
  assert.equal((await pull()).find(r=>r.kind==='food').deleted,true);
  await page.getByLabel('Entry type').selectOption('workout');
  await page.getByLabel('Exercise or workout').fill('Set check');
  await page.locator('[name=reps]').fill('10');
  await page.getByText('+ Add set',{exact:true}).click();
  await page.locator('.lift').nth(1).locator('input').first().fill('12');
  await page.getByRole('button',{name:'Save entry'}).click();
  await page.getByText('Entry saved.',{exact:true}).waitFor();
  assert.deepEqual((await pull()).filter(r=>r.data.name==='Set check').map(r=>r.data.reps).sort(),[10,12]);
  await page.getByLabel('Entry type').selectOption('workout');
  await page.getByLabel('Workout type').selectOption('cardio');
  await page.getByLabel('Cardio activity').fill('Easy walk');
  await page.getByLabel('Duration (minutes)').fill('0');
  await page.locator('input[name=date]').fill(yesterday);
  await page.getByRole('button',{name:'Save entry'}).click();
  await page.getByRole('heading',{name:'Easy walk'}).waitFor();
  assert.equal((await pull()).find(r=>r.data.name==='Easy walk').data.cardioMinutes,0);
  await page.getByLabel('Chart metric').selectOption('cardio');
  await page.getByLabel('Chart date range').selectOption('7');
  assert.equal(await page.getByRole('img',{name:'Cardio · 1 of 7 days logged'}).isVisible(),true);
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth===innerWidth),true);
  if(process.env.SCREENSHOT_DIR){
    // A completely synthetic week, visible only in the disposable local fixture.
    const sample=[];
    for(let i=0;i<7;i++){
      const dt=new Date();dt.setUTCDate(dt.getUTCDate()-i);
      const d=dt.toISOString().slice(0,10), stamp=new Date().toISOString();
      if(i!==4)sample.push({id:'fixture_sleep_'+i,kind:'sleep',updatedAt:stamp,data:{date:d,hours:[8.2,7.3,7.5,8.5,0,7.2,6.5][i]}});
      if(i!==2 && i!==4)sample.push({id:'fixture_train_'+i,kind:'workout',updatedAt:stamp,data:{date:d,name:'Sample strength',sets:[10,9,0,4,0,7,6][i],reps:8,weightKg:22}});
      if(i!==2 && i!==4)sample.push({id:'fixture_cardio_'+i,kind:'workout',updatedAt:stamp,data:{date:d,name:'Sample walk',activityType:'cardio',cardioMinutes:[24,20,0,16,0,22,12][i],intensity:'easy'}});
    }
    assert.equal((await send(sample)).status,200);
    await page.getByRole('button',{name:'Refresh log'}).click();
    await page.getByText('Log refreshed.',{exact:true}).waitFor();
    await page.getByLabel('Chart metric').selectOption('score');
    await page.getByText('Daily values and changes',{exact:true}).click();
    assert.ok((await page.locator('#trend-values').innerText()).includes('Not logged'));
    await mkdir(process.env.SCREENSHOT_DIR,{recursive:true});
    await page.locator('.trends').screenshot({path:process.env.SCREENSHOT_DIR+'/workout-week-mobile.png'});
  }
  await page.setViewportSize({width:1440,height:900});
  assert.equal(await page.evaluate(()=>document.documentElement.scrollWidth===innerWidth),true);
  if(process.env.SCREENSHOT_DIR)await page.locator('.trends').screenshot({path:process.env.SCREENSHOT_DIR+'/workout-week-desktop.png'});
  await page.getByRole('button',{name:'Sign out'}).click();
  await page.getByRole('heading',{name:'Workout log'}).waitFor();
  assert.equal(await page.locator('#dashboard').isVisible(),false);
  assert.deepEqual(errors,[]);
  console.log('Chromium mobile/desktop: login, food, sleep, Android/API sync, filters, edit, delete and logout passed.');
}finally{await chrome.close();}
