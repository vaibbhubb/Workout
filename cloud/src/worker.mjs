import { estimateMeal } from './estimate-worker.mjs';
const encoder = new TextEncoder();
const COOKIE = '__Host-workout_session';
const MAX_BODY = 256_000;
const TTL = 60 * 60 * 12;
const KINDS = new Set(['food', 'workout', 'sleep']);
const UPSERT = `
  INSERT INTO logs (id, kind, updated_at, deleted, data) VALUES (?, ?, ?, ?, ?)
  ON CONFLICT(id) DO UPDATE SET
    updated_at = excluded.updated_at, deleted = excluded.deleted, data = excluded.data
    WHERE excluded.updated_at > logs.updated_at AND excluded.kind = logs.kind
`;

const headers = {
  'Cache-Control': 'private, no-store',
  'X-Content-Type-Options': 'nosniff',
  'Referrer-Policy': 'no-referrer',
  'X-Frame-Options': 'DENY',
  'Content-Security-Policy': "default-src 'none'; script-src 'self'; style-src 'self'; img-src 'self'; connect-src 'self'; base-uri 'none'; frame-ancestors 'none'; form-action 'self'",
};
function json(data, status = 200, extra = {}) {
  return Response.json(data, {status, headers: {...headers, ...extra}});
}

const toHex = (value) => Array.from(new Uint8Array(value), b => b.toString(16).padStart(2,'0')).join('');
async function digest(value) {return toHex(await crypto.subtle.digest('SHA-256', encoder.encode(value)));}
function sameHex(a, b) {
  // a and b are same-format digests/signatures, never plaintext passwords.
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}
async function verifyToken(token, expected) {
  if (typeof token !== 'string' || token.length > 256) return false;
  return sameHex(await digest('workout-access:'+token), await digest('workout-access:'+expected));
}
async function sign(payload, secret) {
  const key = await crypto.subtle.importKey('raw', encoder.encode(secret), { name:'HMAC', hash:'SHA-256' }, false, ['sign']);
  return toHex(await crypto.subtle.sign('HMAC', key, encoder.encode('workout-session:v1:'+payload)));
}
async function makeSession(secret) {
  const payload = Math.floor(Date.now()/1000 + TTL) + '.' + crypto.randomUUID();
  return payload + '.' + await sign(payload, secret);
}
async function validSession(request, secret) {
  const raw = request.headers.get('Cookie')?.split(';').map(x => x.trim()).find(x => x.startsWith(COOKIE+'='))?.slice(COOKIE.length+1);
  if (!raw || !/^\d{10}\.[a-f\d-]{36}\.[a-f\d]{64}$/.test(raw)) return false;
  const [exp, nonce, sig] = raw.split('.');
  const now = Date.now()/1000;
  if (Number(exp) <= now || Number(exp) > now + TTL + 10) return false;
  return sameHex(sig, await sign(exp+'.'+nonce, secret));
}
function cookie(value, age) {return COOKIE+'='+value+'; Path=/; Secure; HttpOnly; SameSite=Strict; Max-Age='+age;}

function problem(status, message){return Object.assign(new Error(message), {status});}
async function body(request) {
  if (!/^application\/json(?:\s*;|$)/i.test(request.headers.get('Content-Type') || '')) throw problem(415, 'Send JSON.');
  if (Number(request.headers.get('Content-Length')) > MAX_BODY) throw problem(413,'Request is too large.');
  const reader = request.body?.getReader();
  const decoder = new TextDecoder('utf-8',{fatal:true});
  if (!reader) throw problem(400,'Missing request body.');
  let length = 0, output = '';
  try {
    for (;;) {
      const {done, value} = await reader.read();
      if (done) break;
      length += value.byteLength;
      if (length > MAX_BODY) {
        await reader.cancel();
        throw problem(413,'Request is too large.');
      }
      output += decoder.decode(value,{stream:true});
    }
    return JSON.parse(output + decoder.decode());
  } catch(e){throw e.status ? e : problem(400,'Invalid JSON.');}
}
function asText(value,max,required=false) {
  if (value == null && !required) return '';
  if (typeof value !== 'string' || value.trim().length>max || (required && !value.trim())) throw problem(400, 'Invalid text field.');
  return value.trim();
}
function asNumber(value,min,max,integer=false,optional=false) {
  if(value == null && optional) return null;
  if(!Number.isFinite(value) || value<min || value>max || (integer && !Number.isInteger(value))) throw problem(400,'Invalid numeric field.');
  return value;
}
function calendarDate(value) {
  if(typeof value !== 'string' || !/^\d{4}-\d\d-\d\d$/.test(value)) throw problem(400,'Invalid log date.');
  const parsed = new Date(value+'T00:00:00Z');
  if(!Number.isFinite(parsed.valueOf()) || parsed.toISOString().slice(0,10)!==value) throw problem(400,'Invalid log date.');
  return value;
}
export function validateRecord(record, now=Date.now()) {
  if(!record || typeof record.id !== 'string' || !/^[a-zA-Z0-9_-]{8,128}$/.test(record.id) || !KINDS.has(record.kind) ||
     (record.deleted !== undefined && typeof record.deleted !== 'boolean') ||
     typeof record.updatedAt !== 'string' || !/^\d{4}-\d\d-\d\dT\d\d:\d\d:\d\d(?:\.\d{1,3})?Z$/.test(record.updatedAt)) throw problem(400,'Invalid log record.');
  calendarDate(record.updatedAt.slice(0,10));
  const updated = new Date(record.updatedAt);
  if(!Number.isFinite(updated.valueOf()) || updated.toISOString().slice(0,19)!==record.updatedAt.slice(0,19) || updated.valueOf()>now+5*60_000)
    throw problem(400,'Invalid log timestamp. Check your device clock.');
  const clean = {id:record.id, kind:record.kind, updatedAt:updated.toISOString(), deleted:record.deleted===true, data:{}};
  if(clean.deleted) return clean;
  const d = record.data;
  if(!d || typeof d !== 'object' || Array.isArray(d)) throw problem(400,'Invalid log data.');
  const shared = {date:calendarDate(d.date), note:asText(d.note,500)};
  if(record.kind==='food') clean.data={
    ...shared, dish:asText(d.dish,120,true), portion:asText(d.portion,180),
    calories_kcal:asNumber(d.calories_kcal,0,5000,false,true), protein_g:asNumber(d.protein_g,0,500,false,true),
  };
  else if(record.kind==='workout') {
    if (d.activityType === 'cardio') {
      if (!['easy','moderate','hard'].includes(d.intensity)) throw problem(400,'Invalid cardio intensity.');
      clean.data={...shared, name:asText(d.name,160,true), activityType:'cardio',
        cardioMinutes:asNumber(d.cardioMinutes,0,600,true), intensity:d.intensity};
    } else {
      if(d.activityType !== undefined && d.activityType !== 'strength') throw problem(400,'Invalid workout type.');
      const timed=Object.hasOwn(d,'totalSeconds'),aggregated=Object.hasOwn(d,'totalReps');
      if(timed&&(aggregated||Object.hasOwn(d,'reps')||Object.hasOwn(d,'weightKg'))) throw problem(400,'Timed sets accept seconds only, without reps or weight.');
      if(aggregated && Object.hasOwn(d,'reps')) throw problem(400,'Enter total reps or reps per set, not both.');
      clean.data={
        ...shared, name:asText(d.name,160,true), sets:asNumber(d.sets,1,timed||aggregated?4:100,true),
        ...(timed?{totalSeconds:asNumber(d.totalSeconds,1,3600,true)}:{
          ...(aggregated?{totalReps:asNumber(d.totalReps,1,4000,true)}:{reps:asNumber(d.reps,1,1000,true)}),
          weightKg:asNumber(d.weightKg,0,aggregated?1000:1500,false,true),
        }),
        ...(d.activityType === 'strength' ? {activityType:'strength'} : {}),
      };
    }
  }
  else clean.data={...shared,hours:asNumber(d.hours,0,24)};
  return clean;
}
async function getLogs(db) {
  const {results} = await db.prepare('SELECT id, kind, updated_at, deleted, data FROM logs ORDER BY updated_at, id').all();
  return {records:results.map(r=>({id:r.id,kind:r.kind,updatedAt:r.updated_at,deleted:Boolean(r.deleted),data:JSON.parse(r.data)}))};
}

export async function handle(request, env) {
  const url = new URL(request.url);
  const photo = url.pathname === '/estimate';
  if(!photo && !url.pathname.startsWith('/api/')) {
    const r = await env.ASSETS.fetch(request);
    const h = new Headers(r.headers);
    for (const [name,val] of Object.entries(headers)) h.set(name,val);
    return new Response(r.body,{status:r.status,headers:h});
  }
  const token = env.WORKOUT_ACCESS_TOKEN;
  if(typeof token!=='string' || token.length<32 || token.length>256 || !env.DB) return json({error:'Cloud logging has not been configured.'},503);
  const configuredOrigin = env.FRONT_DOOR_ORIGIN;
  if(configuredOrigin && (typeof configuredOrigin !== 'string' || !/^https:\/\/[a-zA-Z0-9.-]+(?::\d+)?$/.test(configuredOrigin))) return json({error:'Cloud front door is not configured correctly.'},503);
  const allowedOrigin = configuredOrigin || url.origin;
  const sameOrigin = request.headers.get('Origin') === allowedOrigin;
  try {
    if(url.pathname==='/api/login' && request.method==='POST') {
      if(!sameOrigin) return json({error:'Invalid origin.'},403);
      const input=await body(request);
      if(!(await verifyToken(input?.token,token))) return json({error:'That personal access token is not valid.'},401);
      return json({ok:true},200,{'Set-Cookie':cookie(await makeSession(token),TTL)});
    }
    if(url.pathname==='/api/logout' && request.method==='POST') {
      if(!sameOrigin) return json({error:'Invalid origin.'},403);
      return json({ok:true},200,{'Set-Cookie':cookie('',0)});
    }
    if((photo && request.method!=='POST') || (!photo && (url.pathname!=='/api/logs' || !['GET','POST'].includes(request.method)))) return json({error:'Not found.'},404);
    const auth=request.headers.get('Authorization');
    if(auth) {
      if(!auth.startsWith('Bearer ') || !(await verifyToken(auth.slice(7),token))) return json({error:'Unauthorized.'},401);
    } else {
      if(!(await validSession(request,token))) return json({error:'Sign in to view or sync your log.'},401);
      if(request.method==='POST' && !sameOrigin) return json({error:'Invalid origin.'},403);
    }
    if(photo) {
      const result = await estimateMeal(request, env);
      const safe = new Headers(result.headers);
      for (const [name, value] of Object.entries(headers)) safe.set(name,value);
      return new Response(result.body,{status:result.status,headers:safe});
    }
    if(request.method==='POST') {
      const input=await body(request);
      if(!Array.isArray(input?.records) || input.records.length>50) return json({error:'Send up to 50 records per sync request.'},400);
      const records=input.records.map(r=>validateRecord(r));
      if(records.length) await env.DB.batch(records.map(r=>env.DB.prepare(UPSERT).bind(r.id,r.kind,r.updatedAt,r.deleted?1:0,JSON.stringify(r.data))));
    }
    const result=await getLogs(env.DB);
    // Older Android decoders require reps per set and would reject an entire
    // response containing aggregate rows. Keep those devices working without
    // inventing values: the records remain visible on web and updated clients.
    const format=request.headers.get('X-Workout-Record-Format');
    const wantsTimed=!auth||format==='timed-v1';
    const wantsAggregates=wantsTimed||format==='aggregate-v1';
    if(!wantsTimed) result.records=result.records.filter(r=>!Object.hasOwn(r.data,'totalSeconds'));
    if(!wantsAggregates) result.records=result.records.filter(r=>!Object.hasOwn(r.data,'totalReps'));
    return json(result);
  } catch(e) {
    return json({error:e.status ? e.message : 'Cloud logging is temporarily unavailable. Keep your local copy and try again.'},e.status||503);
  }
}
export default {fetch:handle};
