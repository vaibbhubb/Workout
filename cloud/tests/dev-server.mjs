// Optional local fixture for the Android codec. Never use for real log data.
import { createServer } from 'node:http';
import { Readable } from 'node:stream';
import { readFileSync } from 'node:fs';
import { DatabaseSync } from 'node:sqlite';
import { handle } from '../src/worker.mjs';

const db = new DatabaseSync(':memory:');
db.exec(readFileSync(new URL('../migrations/0001_logs.sql',import.meta.url),'utf8'));
const env = {
  WORKOUT_ACCESS_TOKEN: 'synthetic-local-workout-token-not-production',
  DB: {
    prepare(sql) {
      const stmt=db.prepare(sql);
      return {bind(...params){return {run:()=>stmt.run(...params)};},async all(){return {results:stmt.all()};}};
    },
    async batch(stmts) {
      db.exec('BEGIN');
      try{const out=stmts.map(x=>x.run());db.exec('COMMIT');return out;}
      catch(e){db.exec('ROLLBACK');throw e;}
    },
  },
  ASSETS: { async fetch(req) {
    const path=new URL(req.url).pathname;
    const files={'/':['index.html','text/html'],'/workout.css':['workout.css','text/css'],'/workout.js':['workout.js','text/javascript'],'/trends.mjs':['trends.mjs','text/javascript']};
    if(!Object.hasOwn(files,path))return new Response('Not found',{status:404});
    const [file,mime]=files[path];
    return new Response(readFileSync(new URL('../public/'+file,import.meta.url)),{headers:{'Content-Type':mime+'; charset=utf-8'}});
  }},
};
const port=Number(process.env.PORT||4135);
createServer(async (incoming,outgoing)=>{
  try{
    const method=incoming.method||'GET', origin='http://localhost:'+port, url=new URL(incoming.url||'/',origin);
    if(url.origin!==origin){outgoing.writeHead(400);outgoing.end();return;}
    const body=['GET','HEAD'].includes(method)?undefined:Readable.toWeb(incoming);
    const r=await handle(new Request(url,{method,headers:incoming.headers,body,...(body?{duplex:'half'}:{})}),env);
    outgoing.writeHead(r.status,Object.fromEntries(r.headers));
    outgoing.end(Buffer.from(await r.arrayBuffer()));
  }catch{outgoing.writeHead(500);outgoing.end('Fixture error');}
}).listen(port,'localhost',()=>console.log('Synthetic cloud fixture on port '+port));
