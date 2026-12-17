export const defaultTargets = Object.freeze({strength:8,cardio:25,sleep:8,restDays:[0]});
const finite = v => typeof v==='number' && Number.isFinite(v);
export const metricSpecs = {
  training:{label:'Training sets',unit:'sets'}, cardio:{label:'Cardio',unit:'min'},
  sleep:{label:'Sleep',unit:'h'}, food:{label:'Logged calories',unit:'kcal'},
  score:{label:'Habit score',unit:'/ 100'},
};
export function daySummary(records,dates,targets=defaultTargets) {
  const days=new Map(dates.map(date=>[date,{date,training:null,cardio:null,sleep:null,food:null}]));
  // Android logs one sleep record per day; imported legacy duplicates use latest.
  const sleepTimes=new Map();
  for(const r of records) {
    if(r.deleted || !r.data)continue;
    const d=r.data, row=days.get(d.date);
    if(!row)continue;
    if(r.kind==='workout' && d.activityType==='cardio' && finite(d.cardioMinutes))row.cardio=(row.cardio??0)+d.cardioMinutes;
    else if(r.kind==='workout' && finite(d.sets))row.training=(row.training??0)+d.sets;
    else if(r.kind==='food' && finite(d.calories_kcal))row.food=(row.food??0)+d.calories_kcal;
    else if(r.kind==='sleep' && finite(d.hours) && (!sleepTimes.has(d.date)||r.updatedAt>=sleepTimes.get(d.date))) {
      row.sleep=d.hours;sleepTimes.set(d.date,r.updatedAt);
    }
  }
  return [...days.values()].map(row=>{
    const rest=(targets.restDays||[]).includes(new Date(row.date+'T12:00:00Z').getUTCDay());
    const fields=[['training','strength'],['cardio','cardio'],['sleep','sleep']].filter(([,t])=>targets[t]>0);
    const logged=fields.filter(([m])=>row[m]!==null);
    const complete=fields.length>0&&logged.length===fields.length;
    const score=!rest&&complete?Math.round(100*fields.reduce((n,[m,t])=>n+Math.min(row[m]/targets[t],1),0)/fields.length):null;
    return {...row,rest,score,logged:logged.length,enabled:fields.length};
  });
}
export function adjacentDelta(current,previous,key) {
  if(!current || !previous || current[key]===null || previous[key]===null)return null;
  if(Date.parse(current.date)-Date.parse(previous.date)!==86_400_000)return null;
  const val=current[key]-previous[key];
  return Math.round(val*100)/100;
}
