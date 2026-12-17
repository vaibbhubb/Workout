import { readFileSync, writeFileSync } from 'node:fs';
import { runInNewContext } from 'node:vm';
const html=readFileSync(process.argv[2],'utf8');
const take=(from,to)=>{
 const start=html.indexOf(from),end=html.indexOf(to,start+from.length);
 if(start<0||end<start)throw Error('Cannot find approved routine data');
 return html.slice(start,end);
};
const data=runInNewContext(take('const EXERCISE_IMAGES','// Side view')+take('const WORKOUT_DAYS','// 3. STATE MANAGEMENT')+'\nWORKOUT_DAYS',Object.create(null),{timeout:1000});
for(const d of Object.values(data)) delete d.objective;
writeFileSync(process.argv[3],JSON.stringify(data));
