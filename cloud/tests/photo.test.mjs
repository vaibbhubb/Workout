import test from 'node:test';
import assert from 'node:assert/strict';
import {handle} from '../src/worker.mjs';

const token='offline-only-synthetic-test-password-abc';
const jpeg=btoa('\xff\xd8'+'synthetic-marker-only'+'\xff\xd9');
const sample={image_base64:jpeg,dish:'rice',portion:'1 cup'};
const meal={dish:'Rice',portion:'1 cup',calories_kcal:203.3,protein_g:4.2,note:'Assumes plain rice'};
const run=async(fn,data=sample,auth=true,type='application/json')=>{
  let dbCalls=0;
  const env={WORKOUT_ACCESS_TOKEN:token,AI:{run:fn},DB:{prepare(){dbCalls++;throw Error('Unexpected access');},batch(){dbCalls++;throw Error('Unexpected access');}}};
  const result=await handle(new Request('https://fixture.invalid/estimate',{method:'POST',headers:{
    'Content-Type':type,...(auth?{Authorization:'Bearer '+token}:{})},body:JSON.stringify(data)}),env);
  assert.equal(dbCalls,0);
  assert.match(result.headers.get('cache-control'),/no-store/);
  return [result.status,await result.json()];
};
test('Only authenticated bounded JPEG input can invoke the vision binding',async()=>{
  let calls=0;
  const ai=()=>{calls++};
  assert.equal((await run(ai,sample,false))[0],401);
  assert.equal((await run(ai,sample,true,'text/plain'))[0],415);
  assert.equal((await run(ai,{image_base64:'not-a-jpeg'}))[0],400);
  assert.equal((await run(ai,{image_base64:btoa('\xff\xd8'+'a'.repeat(1048573)+'\xff\xd9')}))[0],400);
  assert.equal((await run(ai,{dish:'x'.repeat(2097153)}))[0],413);
  assert.equal(calls,0);
});
test('Bounded input, editable result and no credential leakage',async()=>{
  let request;
  const result=await run(async(model,args)=>{
    request={model,args};
    return {choices:[{finish_reason:'stop',message:{content:JSON.stringify(meal)}}]};
  });
  assert.equal(request.model,'@cf/google/gemma-4-26b-a4b-it');
  assert.equal(request.args.messages[1].content[1].image_url.url,'data:image/jpeg;base64,'+jpeg);
  assert.ok(!JSON.stringify(request).includes(token));
  assert.deepEqual(result,[200,{...meal,calories_kcal:205,protein_g:4}]);
});
test('One question and a private follow-up, no automatic retries',async()=>{
  const ask=()=>({response:{question:'How much?',dish:'ignore'}});
  assert.deepEqual(await run(ask),[200,{question:'How much? Include the dish name and the amount you ate.'}]);
  const follow={...sample,answer:'One cup'};
  assert.deepEqual(await run(ask,follow),[200,{question:'How much?'}]);
  assert.equal((await run((_,args)=>({response:args.messages[1].content[0].text.includes('One cup')?JSON.stringify(meal):''}),follow))[0],200);
});
test('Manual fallback on quota, incomplete output, no food or unsafe values',async()=>{
  for(const fn of [()=>{throw Error('private input');},()=>({response:'bad'}),()=>({response:{...meal,protein_g:501}}),()=>({response:{...meal,calories_kcal:-1}}),()=>({choices:[{finish_reason:'length',message:{content:JSON.stringify(meal)}}]})]){
    const [status,body]=await run(fn);
    assert.equal(status,502);assert.doesNotMatch(body.error,/private input/);
  }
  assert.match((await run(()=>({response:{no_meal:true}})))[1].question,/What dish/);
});
test('Fenced JSON is validated just like plain JSON, with no reliance on JSON mode', async()=>{
  const reply=await run((_,opts)=>({response:opts.response_format?'invalid':'```json\n'+JSON.stringify(meal)+'\n```'}));
  assert.equal(reply[1].calories_kcal,205);
});
test('Meal estimation disables slow reasoning and handles text parts', async()=>{
  const result=await run((_,opts)=>{
    assert.equal(opts.chat_template_kwargs.enable_thinking,false);
    return {choices:[{finish_reason:'stop',message:{content:[{type:'text',text:JSON.stringify(meal)}]}}]};
  });
  assert.equal(result[0],200);
  assert.equal(result[1].calories_kcal,205);
});
test('Timeout gives a specific status and manual fallback',async()=>{
  const [status,body]=await run(()=>{throw Error('Timeout');});
  assert.equal(status,504);
  assert.match(body.error,/too long/);
});

test('Unclear image asks for confirmation and clarified meal estimates from text',async()=>{
  const first=await run(()=>({response:{no_meal:true}}));
  assert.equal(first[0],200);
  assert.match(first[1].question,/how much/);
  const follow=await run((_,opts)=>{
    assert.equal(opts.messages[1].content.length,1);
    assert.match(opts.messages[1].content[0].text,/one cup of rice/i);
    return {response:meal};
  },{...sample,answer:'One cup of rice'});
  assert.equal(follow[0],200);
  assert.equal(follow[1].calories_kcal,205);
});