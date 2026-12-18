import { adjacentDelta, daySummary, defaultTargets, metricSpecs } from './trends.mjs';
const $ = id => document.getElementById(id);
const login = $('login-form'), entry = $('entry-form');
let records = [], editing = null;
const habits=$('habit-form'), dayNames=['Sun','Mon','Tue','Wed','Thu','Fri','Sat'];
let targets=defaultTargets;
try {
  const candidate=JSON.parse(localStorage.getItem('workout-web-habits')||'null');
  if(candidate && [candidate.strength,candidate.cardio,candidate.sleep].every(x=>Number.isFinite(x)&&x>=0) &&
      Array.isArray(candidate.restDays) && candidate.restDays.every(x=>Number.isInteger(x)&&x>=0&&x<=6)) targets=candidate;
} catch { /* optional device preferences */ }
const config = {
  food:[['dish','Dish','text',120,true],['portion','Portion','text',180,false],['calories_kcal','Calories (kcal)','number',5000,false,0,'any'],['protein_g','Protein (g)','number',500,false,0,'any']],
  workout:[['name','Exercise or workout','text',160,true],['sets','Sets','number',100,true,1,'1'],['reps','Reps per set','number',1000,true,1,'1'],['weightKg','Weight (kg)','number',1500,false,0,'any']],
  cardio:[['name','Cardio activity','text',160,true],['cardioMinutes','Duration (minutes)','number',600,true,0,'1'],['intensity','Intensity','select',['easy','moderate','hard'],true]],
  sleep:[['hours','Hours slept','number',24,true,0,'any']],
};
const format = new Intl.NumberFormat('en-IN',{maximumFractionDigits:1});
const flt = (value)=>typeof value === 'number' && Number.isFinite(value);
function day(offset=0) {
  const d = new Date(); d.setHours(12,0,0,0); d.setDate(d.getDate()+offset);
  return [d.getFullYear(),d.getMonth()+1,d.getDate()].map((x,i)=>String(x).padStart(i?2:4,'0')).join('-');
}
function say(message,isError=false) {
  $('status').textContent = message;
  $('status').dataset.error = String(isError);
}
function entryFields(kind=entry.elements.kind.value) {
  return config[kind==='workout'&&entry.elements.activityType.value==='cardio'?'cardio':kind];
}
function renderFields(data={}) {
  const kind=entry.elements.kind.value;
  $('activity-type-field').hidden=kind!=='workout';
  $('fields').replaceChildren(...entryFields(kind).map(([key,label,type,max,required,min,step])=>{
    const wrapper=document.createElement('label'); wrapper.textContent=label;
    const input=document.createElement(type==='select'?'select':'input');
    Object.assign(input,{name:key,required});
    if(type==='select') {
      for(const item of max) input.add(new Option(item[0].toUpperCase()+item.slice(1),item));
      input.value='moderate';
    } else {
      input.type=type;
      if(type==='number')Object.assign(input,{min,max,step,inputMode:'decimal'});
      else input.maxLength=max;
    }
    if(data[key]!==null && data[key]!==undefined) input.value=String(data[key]);
    wrapper.append(input); return wrapper;
  }));
  if(entryFields(kind)!==config.workout)return;
  const fields=$('fields'), sets=entry.elements.sets;
  const line=document.createElement('div'), group=document.createElement('div');
  line.className='lift';group.className='group';
  sets.value ||= '1';
  const count=sets.closest('label');
  count.hidden=true;
  const reps=entry.elements.reps.closest('label'),kg=entry.elements.weightKg.closest('label');
  reps.firstChild.textContent='Reps';kg.firstChild.textContent='Kg (optional)';
  entry.elements.weightKg.max=1000;
  const timed=flt(data.totalSeconds),aggregate=flt(data.totalReps);
  const tag=document.createElement('strong');tag.textContent=aggregate||timed?'All sets':data.sets>1?data.sets+' sets':'Set 1';
  line.append(tag,reps,kg);group.append(line);
  fields.append(group);
  if(aggregate||timed){
    count.hidden=false;sets.max=4;
    reps.firstChild.textContent=timed?'Total hold seconds':'Total reps across all sets';
    entry.elements.reps.max=timed?3600:4000;entry.elements.reps.value=timed?data.totalSeconds:data.totalReps;
    if(timed)kg.hidden=true;
    return;
  }
  if(data.sets>1){
    count.hidden=false;reps.firstChild.textContent='Reps each';return;
  }
  const actions=document.createElement('div');actions.className='set-actions';
  const plus=document.createElement('button'),minus=document.createElement('button');
  plus.type=minus.type='button';plus.textContent='+ Add set';minus.textContent='Undo last';
  minus.className='flat';minus.disabled=true;
  plus.onclick=()=>{
    const row=line.cloneNode(true);
    row.querySelector('strong').textContent='Set '+(group.children.length+1);
    for(const input of row.querySelectorAll('input')){input.removeAttribute('name');input.value='';}
    group.append(row);minus.disabled=false;plus.disabled=group.children.length>=50;
    row.querySelector('input').focus();
  };
  minus.onclick=()=>{if(group.children.length>1)group.lastChild.remove();minus.disabled=group.children.length===1;plus.disabled=false;};
  actions.append(plus,minus);fields.append(actions);
}
function mode(isSignedIn) {
  $('logout').hidden=!isSignedIn;
  $('dashboard').hidden=!isSignedIn;
  $('login-panel').hidden=isSignedIn;
  if(!isSignedIn){records=[];editing=null;$('history').replaceChildren();$('progress').replaceChildren();$('trend').replaceChildren();$('trend-values').replaceChildren();resetForm();}
}
async function api(path,method='GET',payload) {
  const options={method,headers:{Accept:'application/json'},credentials:'same-origin',cache:'no-store'};
  if(payload!==undefined) {
    options.headers['Content-Type']='application/json';
    options.body=JSON.stringify(payload);
  }
  const res=await fetch('/api/'+path,options);
  const out=await res.json();
  if(!res.ok) throw Object.assign(new Error(out.error || 'Request failed.'),{status:res.status});
  return out;
}
async function load(silent=false) {
  try {
    records=(await api('logs')).records;
    mode(true); render();
    say(silent?'':'Log refreshed.');
  } catch(error) {
    if(error.status===401){mode(false); if(!silent)say('Sign in again to continue.',true);}
    else say(error.message || 'Cloud connection unavailable.',true);
  }
}
function metric(label,value) {
  const result=document.createElement('article'); result.className='metric';
  const strong=document.createElement('strong'); strong.textContent=value;
  const sub=document.createElement('p'); sub.textContent=label;
  result.append(strong,sub); return result;
}
function visibleRecords(range) {
  const end=range==='yesterday'?day(-1):day();
  const start=range==='50'?day(-49):end;
  return records.filter(r=>!r.deleted && r.data.date>=start && r.data.date<=end);
}
function render() {
  const recent=visibleRecords('50');
  const live=records.filter(r=>!r.deleted);
  const lifts=live.filter(r=>r.kind==='workout'&&r.data.date===day()&&r.data.activityType!=='cardio');
  $('snapshot').textContent='Cloud log • '+live.length+' records   /   Today • '+new Set(lifts.map(r=>r.data.name)).size+' exercises • '+lifts.reduce((sum,r)=>sum+r.data.sets,0)+' sets';
  const training=recent.filter(r=>r.kind==='workout');
  const food=recent.filter(r=>r.kind==='food');
  const sleep=recent.filter(r=>r.kind==='sleep');
  const withCalories=food.filter(r=>flt(r.data.calories_kcal));
  const withWeight=training.filter(r=>r.data.activityType!=='cardio' && flt(r.data.weightKg));
  const totalVolume=withWeight.reduce((n,r)=>n+r.data.weightKg*(r.data.totalReps??r.data.sets*r.data.reps),0);
  const sleepDays=[...new Map(sleep.map(r=>[r.data.date,r.data.hours])).values()];
  const avgSleep=sleepDays.length?sleepDays.reduce((n,h)=>n+h,0)/sleepDays.length:null;
  $('progress').replaceChildren(
    metric('training days',new Set(training.map(r=>r.data.date)).size),
    metric('logged load × reps',withWeight.length?format.format(totalVolume)+' kg':'—'),
    metric('logged calories, yesterday',withCalories.some(r=>r.data.date===day(-1))?format.format(withCalories.filter(r=>r.data.date===day(-1)).reduce((n,r)=>n+r.data.calories_kcal,0))+' kcal':'—'),
    metric('avg. logged sleep',avgSleep===null?'—':format.format(avgSleep)+' h'),
  );
  trends();
  const selected=visibleRecords($('range').value).sort((a,b)=>b.data.date.localeCompare(a.data.date)||b.updatedAt.localeCompare(a.updatedAt));
  if(!selected.length) {
    const p=document.createElement('p');p.textContent='No entries in this date range.';$('history').replaceChildren(p);return;
  }
  $('history').replaceChildren(...selected.map(row));
}
function row(record) {
  const d=record.data, card=document.createElement('article'); card.className='history-row';
  const h=document.createElement('h3'), p=document.createElement('p'), footer=document.createElement('footer');
  h.textContent=record.kind==='food'?d.dish:record.kind==='workout'?d.name:'Sleep';
  const pieces=[d.date];
  if(record.kind==='food') pieces.push(d.portion,flt(d.calories_kcal)?format.format(d.calories_kcal)+' kcal':'',flt(d.protein_g)?format.format(d.protein_g)+' g protein':'');
  if(record.kind==='workout'&&d.activityType==='cardio')pieces.push(format.format(d.cardioMinutes)+' min',d.intensity);
  else if(record.kind==='workout') pieces.push(flt(d.totalSeconds)?d.sets+(d.sets===1?' set · ':' sets · ')+d.totalSeconds+' sec total hold':flt(d.totalReps)?d.sets+(d.sets===1?' set · ':' sets · ')+d.totalReps+' total reps':d.sets+(d.sets===1?' set × ':' sets × ')+d.reps+' reps',flt(d.weightKg)?format.format(d.weightKg)+' kg':'');
  if(record.kind==='sleep') pieces.push(format.format(d.hours)+' h');
  p.textContent=pieces.filter(Boolean).join(' · ');
  card.append(h,p);
  if(d.note){const n=document.createElement('p');n.textContent=d.note;card.append(n);}
  footer.append(action('Edit',()=>beginEdit(record)),action('Delete',()=>removeEntry(record)));
  card.append(footer);return card;
}
function action(label,fn){const b=document.createElement('button');b.type='button';b.className='flat';b.textContent=label;b.addEventListener('click',fn);return b;}
function beginEdit(record) {
  editing=record;
  $('log-heading').textContent='Edit entry';
  $('cancel-edit').hidden=false;
  Object.assign(entry.elements.kind,{value:record.kind,disabled:true});
  entry.elements.date.value=record.data.date;
  entry.elements.activityType.value=record.data.activityType||'strength';
  entry.elements.note.value=record.data.note||'';
  renderFields(record.data);
  entry.elements.date.focus();
}
function resetForm(){
  editing=null; entry.reset();entry.elements.kind.disabled=false;entry.elements.date.value=day();
  $('log-heading').textContent='Add entry';$('cancel-edit').hidden=true;renderFields();
}
function freshStamp(previous) {
  return new Date(Math.max(Date.now(),previous?Date.parse(previous)+1:0)).toISOString();
}
async function saveRecord(record,batch=[record]) {
  const out = await api('logs','POST',{records:batch});
  records=out.records;render();
  for(const part of batch){const saved=records.find(x=>x.id===part.id);
  if(!saved || saved.updatedAt!==part.updatedAt) throw new Error('Another device has a newer edit. Review the refreshed entry before retrying.');}
}
async function removeEntry(record) {
  const title=record.data.name||record.data.dish||'sleep entry';
  if(!window.confirm('Delete '+title+' from the synced log?'))return;
  try{await saveRecord({...record,deleted:true,data:{},updatedAt:freshStamp(record.updatedAt)});if(editing?.id===record.id)resetForm();say('Entry deleted.');}
  catch(e){if(e.status===401)mode(false);say(e.message,true);}
}
entry.addEventListener('submit',async e=>{
  e.preventDefault();
  const btn=entry.querySelector('button[type=submit]');
  btn.disabled=true;
  const kind=entry.elements.kind.value, data={date:entry.elements.date.value,note:entry.elements.note.value};
  if(kind==='workout')data.activityType=entry.elements.activityType.value;
  for(const [key,,type] of entryFields(kind)){
    const f=entry.elements[key];data[key]=type==='number'?(f.value===''?null:f.valueAsNumber):f.value;
  }
  try{
    const sleepId=kind==='sleep'?'sleep_'+data.date:null;
    const sameDaySleep=sleepId&&!editing?records.findLast(r=>r.id===sleepId||(!r.deleted&&r.kind==='sleep'&&r.data.date===data.date)):null;
    const prior=editing||sameDaySleep;
    if(kind==='workout' && data.activityType!=='cardio'){
      if(flt(editing?.data.totalSeconds)){data.totalSeconds=data.reps;delete data.reps;delete data.weightKg;}
      else if(flt(editing?.data.totalReps)){data.totalReps=data.reps;delete data.reps;}
    }
    const first={id:prior?.id||sleepId||crypto.randomUUID(),kind,data,updatedAt:freshStamp(prior?.updatedAt)};
    const lines=[...entry.querySelectorAll('.lift')];
    if(lines.length>1){
      const batch=lines.map((row,i)=>{
        const [reps,kg]=row.querySelectorAll('input');
        const note='Set '+(i+1)+' of '+lines.length+'  '+data.note;
        if(note.length>500)throw new Error('Shorten the note to leave room for set numbers.');
        return {...first,id:i?crypto.randomUUID():first.id,data:{...data,sets:1,reps:reps.valueAsNumber,weightKg:kg.value?kg.valueAsNumber:null,note}};
      });
      await saveRecord(first,batch);
    }else await saveRecord(first);
    resetForm();say('Entry saved.');
  } catch(e){if(e.status===401)mode(false);say(e.message,true);}
  finally{btn.disabled=false;}
});
login.addEventListener('submit',async e=>{
  e.preventDefault();const btn=login.querySelector('button');btn.disabled=true;
  try{await api('login','POST',{token:login.elements.token.value.trim()});login.reset();await load(true);}
  catch(error){say(error.message,true);}
  finally{btn.disabled=false;}
});
$('logout').addEventListener('click',async()=>{
  try{await api('logout','POST',{});mode(false);say('Signed out.');}
  catch(e){say(e.message,true);}
});
$('refresh').addEventListener('click',()=>load());
$('cancel-edit').addEventListener('click',resetForm);
$('range').addEventListener('change',render);
entry.elements.kind.addEventListener('change',()=>renderFields());
entry.elements.activityType.addEventListener('change',()=>renderFields());
$('metric-select').addEventListener('change',trends);
$('chart-range').addEventListener('change',trends);
function drawTargets(){
  for(const key of ['strength','cardio','sleep'])habits.elements[key].value=targets[key];
  $('rest-options').replaceChildren(...dayNames.map((name,i)=>{
    const label=document.createElement('label'), box=document.createElement('input');
    Object.assign(box,{type:'checkbox',name:'rest',value:i,checked:targets.restDays.includes(i)});
    label.append(box,document.createTextNode(name));return label;
  }));
}
habits.addEventListener('submit',e=>{
  e.preventDefault();
  targets=Object.fromEntries(['strength','cardio','sleep'].map(k=>[k,habits.elements[k].valueAsNumber]));
  targets.restDays=[...habits.querySelectorAll('input[name=rest]:checked')].map(x=>Number(x.value));
  try{localStorage.setItem('workout-web-habits',JSON.stringify(targets));}catch{}
  trends();say('Habit targets saved on this browser.');
});
function trends() {
  const key=$('metric-select').value,spec=metricSpecs[key];
  const num=Number($('chart-range').value);
  const days=daySummary(records,Array.from({length:num},(_,i)=>day(i-num+1)),targets);
  const observed=days.filter(r=>r[key]!==null);
  const top=Math.max(1,key==='score'?100:0,...observed.map(r=>r[key]));
  const NS='http://www.w3.org/2000/svg';
  const svg=(tag,attrs)=>{const x=document.createElementNS(NS,tag);for(const [k,v] of Object.entries(attrs))x.setAttribute(k,v);return x;};
  const plot=svg('svg',{viewBox:'0 0 600 170',class:'trend-chart',role:'img','aria-label':spec.label+' · '+observed.length+' of '+num+' days logged'});
  const x=i=>22+i*556/(num-1), y=n=>145-n/top*125;
  for(const level of [0,.5,1])plot.append(svg('line',{x1:22,x2:578,y1:y(top*level),y2:y(top*level),class:'grid'}));
  days.forEach((d,i)=>{
    if(d[key]===null)return;
    if(i&&days[i-1][key]!==null)plot.append(svg('line',{x1:x(i-1),x2:x(i),y1:y(days[i-1][key]),y2:y(d[key]),class:'series'}));
    const point=svg('circle',{cx:x(i),cy:y(d[key]),r:3,class:'point'});
    const title=svg('title',{});title.textContent=d.date+': '+format.format(d[key])+' '+spec.unit;
    point.append(title);plot.append(point);
  });
  const axis=document.createElement('div');axis.className='trend-axis';
  for(const d of [days[0],days[Math.floor((num-1)/2)],days[num-1]]){const label=document.createElement('span');label.textContent=d.date;axis.append(label);}
  if(observed.length)$('trend').replaceChildren(plot,axis);
  else{
    const empty=document.createElement('p');empty.className='empty-metric';
    empty.textContent='No '+spec.label.toLowerCase()+' logged in this period. On Android, save checked sets and open History → Sync now.';
    $('trend').replaceChildren(empty);
  }
  $('trend-note').textContent=key==='score'?'Score reflects your logged habits, not fitness or health. Missing goals leave it unscored; planned rest days show Rest.':'Gaps are unlogged days. Lines and changes only connect adjacent logged days.';
  const ul=document.createElement('ul');ul.className='trend-values';
  [...days].reverse().forEach((d,i)=>{
    const li=document.createElement('li'),value=document.createElement('span'),diff=document.createElement('span');
    const delta=adjacentDelta(d,days[num-2-i],key);
    li.append(document.createTextNode(d.date));
    value.textContent=d[key]!==null?format.format(d[key])+' '+spec.unit:
        key==='score'&&d.rest?'Rest':key==='score'&&d.enabled&&d.logged?d.logged+'/'+d.enabled+' logged':'Not logged';
    diff.textContent=delta===null?'—':(delta>0?'+':'')+format.format(delta);
    li.append(value,diff);ul.append(li);
  });
  $('trend-values').replaceChildren(ul);
}
drawTargets();resetForm();load(true);
