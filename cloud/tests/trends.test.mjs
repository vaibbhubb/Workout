import { test } from 'node:test';
import assert from 'node:assert/strict';
import { adjacentDelta, daySummary, defaultTargets } from '../public/trends.mjs';
const dates=['2026-12-10','2026-12-11','2026-12-12','2026-12-13','2026-12-14','2026-12-15','2026-12-16'];
const r=(kind,index,data,stamp='2026-12-16T12:00:00.000Z')=>({kind,updatedAt:stamp,data:{date:dates[index],...data}});
const data=[
  r('workout',0,{sets:12}), r('workout',0,{activityType:'cardio',cardioMinutes:30}), r('sleep',0,{hours:4}),
  r('workout',1,{sets:8}),r('workout',1,{activityType:'cardio',cardioMinutes:0}),r('sleep',1,{hours:8}),
  r('sleep',2,{hours:7}),r('food',2,{calories_kcal:450}),r('food',2,{calories_kcal:null}),
  r('sleep',3,{hours:8}),r('training',3,{sets:10}),
  r('workout',5,{sets:4}),r('workout',5,{activityType:'cardio',cardioMinutes:25}),r('sleep',5,{hours:8}),
  r('sleep',5,{hours:7},'2026-12-16T11:00:00.000Z'),
];
test('seven-day sample scores capped goals, preserves explicit zero, marks partial and rest',()=>{
  const s=daySummary(data,dates);
  assert.deepEqual(s.map(d=>d.score),[83,67,null,null,null,83,null]);
  assert.equal(s[1].cardio,0);assert.equal(s[2].cardio,null);
  assert.equal(s[2].logged,1);assert.equal(s[2].enabled,3);
  assert.equal(s[3].rest,true);assert.equal(s[3].sleep,8);
  assert.equal(s[2].food,450);
});
test('changes only compare adjacent observations, with no missing-to-zero substitution',()=>{
  const s=daySummary(data,dates);
  assert.equal(adjacentDelta(s[1],s[0],'cardio'),-30);
  assert.equal(adjacentDelta(s[2],s[1],'cardio'),null);
  assert.equal(adjacentDelta(s[5],s[1],'cardio'),null);
  assert.equal(adjacentDelta(s[2],s[1],'sleep'),-1);
});
test('setting cardio target to zero excludes it rather than counting it as missed',()=>{
  const s=daySummary(data,dates,{...defaultTargets,cardio:0});
  assert.equal(s[0].score,75);assert.equal(s[1].score,100);assert.equal(s[2].score,null);
});
