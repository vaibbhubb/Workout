import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';
import test from 'node:test';
import { handle, validateRecord } from '../src/worker.mjs';

const secret='test-only-token-which-is-long-enough-xyz';
const base='https://workout.example.test';
const current = '2026-12-16T12:00:00.123Z';
const older = '2026-12-16T11:00:00.123Z';
const food = {id:'food_abc123',kind:'food',updatedAt:current,data:{date:'2026-12-16',dish:'Paneer momos',portion:'6 small',calories_kcal:432,protein_g:19,note:'Mayo'}};
const lift = {id:'workout_abc123',kind:'workout',updatedAt:current,data:{date:'2026-12-16',name:'Row',sets:3,reps:10,weightKg:20,note:''}};
const sleep = {id:'sleep_2026-12-16',kind:'sleep',updatedAt:current,data:{date:'2026-12-16',hours:7.5,note:''}};

function open(overrides={}) {
  const db=new DatabaseSync(':memory:'); db.exec(readFileSync(new URL('../migrations/0001_logs.sql',import.meta.url),'utf8'));
  function prepare(sql) {
    const stmt=db.prepare(sql);
    return { bind(...params){return {run:()=>stmt.run(...params)};},async all(){return {results:stmt.all()};} };
  }
  const env={DB:{prepare, async batch(stmts) {
    db.exec('BEGIN TRANSACTION');
    try{const out=stmts.map(s=>s.run());db.exec('COMMIT');return out;}
    catch(err){db.exec('ROLLBACK');throw err;}
  }}, WORKOUT_ACCESS_TOKEN:secret, ASSETS:{fetch:async()=>new Response('<h1>Workout</h1>')},...overrides};
  const raw=(path,{method='GET',headers={},payload}={})=>handle(new Request(base+path,{
    method, headers:{...(payload===undefined?{}:{'Content-Type':'application/json'}),...headers},
    body:payload===undefined?undefined:JSON.stringify(payload),
  }),env);
  const bearer={Authorization:'Bearer '+secret};
  return {db,raw,send:records=>raw('/api/logs',{method:'POST',headers:bearer,payload:{records}}),get:()=>raw('/api/logs',{headers:bearer})};
}
test('nobody without the private token can retrieve or modify records',async()=>{
  const {send,raw}=open(); assert.equal((await send([food])).status,200);
  const guest=await raw('/api/logs');
  assert.equal(guest.status,401);
  assert.ok(!(await guest.text()).includes(food.data.dish));
  assert.equal((await raw('/api/logs',{headers:{Authorization:'Bearer invalid'}})).status,401);
  assert.equal((await raw('/api/logs',{method:'POST',payload:{records:[lift]}})).status,401);
  const staticPage=await raw('/');
  assert.match(staticPage.headers.get('content-security-policy'),/frame-ancestors 'none'/);
});
test('browser login uses a host-only session cookie; authenticated writes require same origin',async()=>{
  const {raw}=open();
  assert.equal((await raw('/api/login',{method:'POST',headers:{Origin:'https://external.test'},payload:{token:secret}})).status,403);
  assert.equal((await raw('/api/login',{method:'POST',headers:{Origin:base},payload:{token:'wrong'}})).status,401);
  const out=await raw('/api/login',{method:'POST',headers:{Origin:base},payload:{token:secret}});
  assert.equal(out.status,200);
  const sc=out.headers.get('set-cookie');
  assert.match(sc,/^__Host-workout_session=[^;]+; Path=\/; Secure; HttpOnly; SameSite=Strict/);
  assert.ok(!sc.toLowerCase().includes('domain='));
  const cookies={Cookie:sc.split(';')[0]};
  assert.equal((await raw('/api/logs',{headers:cookies})).status,200);
  assert.equal((await raw('/api/logs',{method:'POST',headers:cookies,payload:{records:[food]}})).status,403);
  assert.equal((await raw('/api/logs',{method:'POST',headers:{...cookies,Origin:base},payload:{records:[food]}})).status,200);
  const tampered=cookies.Cookie.replace(/.$/,(x)=>x==='a'?'b':'a');
  assert.equal((await raw('/api/logs',{headers:{Cookie:tampered}})).status,401);
  assert.match((await raw('/api/logout',{method:'POST',headers:{Origin:base,...cookies},payload:{}})).headers.get('set-cookie'),/Max-Age=0/);
});
test('only the configured front-door origin is accepted when proxying', async()=>{
  const {raw}=open({FRONT_DOOR_ORIGIN:'https://workout.example.com'});
  const login=(origin,more={})=>raw('/api/login',{method:'POST',headers:{Origin:origin,...more},payload:{token:secret}});
  assert.equal((await login(base)).status,403);
  assert.equal((await login('https://evil.test',{'X-Forwarded-Host':'workout.example.com'})).status,403);
  assert.equal((await login('https://workout.example.com')).status,200);
});
test('independent Android and web entries merge, not overwrite', async()=>{
  const {send,get}=open();
  await send([food]); const res=await send([lift,sleep]); assert.equal(res.status,200);
  const entries=(await (await get()).json()).records;
  assert.equal(entries.length,3);
  assert.deepEqual(new Set(entries.map(x=>x.kind)),new Set(['food','workout','sleep']));
  assert.equal(entries.find(r=>r.kind==='sleep').data.hours,7.5);
});
test('real SQL preserves newer edits and tombstones against retries',async()=>{
  const {send,get}=open();
  await send([food]); await send([{...food,data:{...food.data,dish:'Older'},updatedAt:older}]);
  assert.equal((await (await get()).json()).records[0].data.dish,'Paneer momos');
  await send([{...food,deleted:true,updatedAt:'2026-12-16T12:01:00Z'}]);
  await send([food]);
  const entry=(await (await get()).json()).records[0];
  assert.equal(entry.deleted,true);
  assert.deepEqual(entry.data,{});
  assert.equal(entry.updatedAt,'2026-12-16T12:01:00.000Z');
});
test('records with photos are stripped to the strict log shape; bad rows do not partially save', async()=>{
  const {send,get}=open();
  const bad={...food,id:'food_wrong',updatedAt:current,data:{...food.data,date:'2026-02-30'}};
  assert.equal((await send([lift,bad])).status,400);
  assert.deepEqual((await (await get()).json()).records,[]);
  await send([{...food,image_base64:'test',data:{...food.data,image_base64:'test'}}]);
  const records=(await (await get()).json()).records;
  assert.equal(records[0].image_base64,undefined);
  assert.equal(records[0].data.image_base64,undefined);
  assert.equal(validateRecord({...food,updatedAt:'2000-01-01T00:00:00Z'}).updatedAt,'2000-01-01T00:00:00.000Z');
  assert.throws(()=>validateRecord({...food,updatedAt:'2099-01-01T00:00:00Z'}),/timestamp/);
});

test('meal endpoint is always private and safely disabled with no provider credentials',async()=>{
  const {raw}=open();
  assert.equal((await raw('/estimate',{method:'POST',payload:{}})).status,401);
  const result=await raw('/estimate',{method:'POST',headers:{Authorization:'Bearer '+secret},payload:{}});
  assert.equal(result.status,503);
  assert.match((await result.json()).error,/log manually/);
});

test('same workout collection accepts explicit cardio zero, validates intensity, and keeps legacy strength',async()=>{
  const {send,get}=open();
  const walk={id:'cardio_walk123',kind:'workout',updatedAt:current,data:{date:'2026-12-16',activityType:'cardio',name:'Walk',cardioMinutes:0,intensity:'easy',note:''}};
  assert.equal((await send([walk,lift])).status,200);
  const rows=(await (await get()).json()).records;
  assert.equal(rows.find(r=>r.id===walk.id).data.cardioMinutes,0);
  assert.equal(rows.find(r=>r.id===walk.id).data.sets,undefined);
  assert.equal(rows.find(r=>r.id===lift.id).data.sets,3);
  assert.equal((await send([{...walk,data:{...walk.data,intensity:'very hard'}}])).status,400);
  assert.equal((await send([{...walk,data:{...walk.data,cardioMinutes:601}}])).status,400);
});

if(process.env.WORKOUT_TEST_CLASSES){
  test('Android session → Worker → web edit → Android merge',async()=>{
    const {execFileSync}=await import('node:child_process');
    const java=['-cp',process.env.WORKOUT_TEST_CLASSES,'in.vaibbhubb.workout.SetRoundTrip'];
    const before=JSON.parse(execFileSync('java',java,{encoding:'utf8'}));
    const {send,raw,get}=open();
    assert.equal((await send(before)).status,200);
    const login=await raw('/api/login',{method:'POST',headers:{Origin:base},payload:{token:secret}});
    assert.equal(login.status,200);
    const headers={Cookie:login.headers.get('set-cookie').split(';')[0],Origin:base};
    const {records}=await (await raw('/api/logs',{headers})).json();
    assert.equal(records.length,8);
    assert.equal(new Set(records.map(r=>r.data.name)).size,4);
    const row=records.find(r=>r.data.name==='Row'&&r.data.reps===12);
    row.data.reps=14;
    row.updatedAt=new Date(Date.parse(row.updatedAt)+1000).toISOString();
    assert.equal((await raw('/api/logs',{method:'POST',headers,payload:{records:[row]}})).status,200);
    assert.equal((await send(before)).status,200);
    const after=(await (await get()).json()).records;
    execFileSync('java',[...java,'verify'],{input:JSON.stringify({before,after,changed:row.id})});
  });
}

test('aggregate workout sync does not invent per-set reps or break older clients', async()=>{
  const {raw,send,get}=open();
  const aggregate={...lift,id:'aggregate_fixture',data:{...lift.data,sets:3,totalReps:37}};
  delete aggregate.data.reps;
  const h={Authorization:'Bearer '+secret,'X-Workout-Record-Format':'aggregate-v1'};
  assert.equal((await send([lift])).status,200);
  const result=await raw('/api/logs',{method:'POST',headers:h,payload:{records:[aggregate]}});
  assert.equal(result.status,200);
  const newer=(await result.json()).records.find(x=>x.id===aggregate.id);
  assert.equal(newer.data.totalReps,37);
  assert.equal(newer.data.reps,undefined);
  assert.equal((await (await get()).json()).records.length,1);
  const cookie=(await raw('/api/login',{method:'POST',headers:{Origin:base},payload:{token:secret}})).headers.get('Set-Cookie').split(';')[0];
  const web=(await (await raw('/api/logs',{headers:{Cookie:cookie}})).json()).records;
  assert.equal(web.length,2);
  assert.equal(web.find(x=>x.id===aggregate.id).data.totalReps,37);
  assert.throws(()=>validateRecord({...aggregate,data:{...aggregate.data,reps:12}}),/not both/);
});

test('timed sets preserve seconds with no invented reps or kg on each supported client',async()=>{
  const {raw}=open();
  const bearer={Authorization:'Bearer '+secret};
  const newClient={...bearer,'X-Workout-Record-Format':'timed-v1'};
  const aggClient={...bearer,'X-Workout-Record-Format':'aggregate-v1'};
  const timed={...lift,id:'plank_timed',data:{date:'2026-12-16',name:'Plank',sets:3,totalSeconds:105}};
  const aggregate={...lift,id:'lift_aggregate',data:{date:'2026-12-16',name:'Row total',sets:3,totalReps:37,weightKg:20}};
  const post=await raw('/api/logs',{method:'POST',headers:newClient,payload:{records:[lift,aggregate,timed]}});
  assert.equal(post.status,200);
  const row=(await post.json()).records.find(x=>x.id===timed.id).data;
  assert.equal(row.totalSeconds,105);
  for(const absent of ['reps','totalReps','weightKg'])assert.equal(Object.hasOwn(row,absent),false);
  assert.equal((await (await raw('/api/logs',{headers:aggClient})).json()).records.length,2);
  assert.equal((await (await raw('/api/logs',{headers:bearer})).json()).records.length,1);
  assert.throws(()=>validateRecord({...timed,data:{...timed.data,weightKg:5}}),/seconds only/);
  assert.throws(()=>validateRecord({...timed,data:{...timed.data,totalSeconds:3601}}));
});
