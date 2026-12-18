import {createHash} from 'node:crypto';
import {createCallStore} from './call-store.mjs';

// Count reservations, including provider timeouts. Never retain prompts, audio or identifiers.
// Estimates are operator-defined micro-euro per dispatch, not provider invoices.
const kinds=['audio','vision','review','image'];
const fail=status=>{throw Object.assign(new Error('AI usage control'),{status});};
export function createUsage({env=process.env,now=Date.now,store=env.FIRESTORE_MAIL_PROJECT?createCallStore({env,now}).usage:null}={}){
 const memory=new Map();
 function integer(s){
  if(!/^(0|[1-9][0-9]{0,8})$/.test(String(s)))fail(503);
  return Number(s);
 }
 async function use(owner,kind){
  if(!/^[a-f0-9]{64}$/.test(owner)||(kind&&!kinds.includes(kind)))fail(403);
  const month=new Date(now()).toISOString().slice(0,7);
  const key=createHash('sha256').update('usage/'+owner+'/'+month).digest('hex');
  const limit=integer(env.AI_MONTHLY_REQUESTS??20000);
  const cap=env.AI_MONTHLY_MICRO_EUR==null?null:integer(env.AI_MONTHLY_MICRO_EUR);
  if(!store&&(env.AI_MONTHLY_REQUESTS!=null||cap!=null))fail(503);
  for(let retry=0;retry<6;retry++){
   const prev=store?await store.get(key):memory.get(key);
   const v=prev?{...prev.record}:{audio:0,vision:0,review:0,image:0,micro:0,unpriced:0};
   for(const k of [...kinds,'micro','unpriced'])if(!Number.isSafeInteger(v[k])||v[k]<0)fail(503);
   const count=kinds.reduce((s,k)=>s+v[k],0);
   if(!kind)return {...v,count,month,limit,cap,durable:!!store};
   const rate=env['AI_'+kind.toUpperCase()+'_MICRO_EUR'];
   const price=rate==null?null:integer(rate);
   if(count>=limit||(cap!==null&&(v.unpriced||price===null||v.micro+price>cap)))fail(429);
   v[kind]++;
   if(price===null)v.unpriced++;else v.micro+=price;
   try{
    if(store)await store.put(key,v,prev?.revision);
    else memory.set(key,{record:v});
    return;
   }catch(e){if(e.status!==409)throw e;}
  }
  fail(503);
 }
 return {reserve:use,read:owner=>use(owner,null)};
}
