import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createDelivery} from './delivery.mjs';
const memory=()=>{const records=new Map(),blobs=new Map();return {records,blobs,
 async get(k){return records.has(k)?structuredClone(records.get(k)):null;},async put(k,v,newOnly=false){if(newOnly&&records.has(k))return false;records.set(k,structuredClone(v));return true;},
 async blob(k,v){blobs.set(k,v);},async remove(k){blobs.delete(k);},async link(k){assert(blobs.has(k));return 'https://private.invalid/'+k+'?test=expires900';}};};
const env={RESEND_API_KEY:'SIMULATED-ONLY',REPORT_FROM:'test@example.invalid'};
const report={id:'boot-test',patient:'patient-a',kind:'test',createdAt:100000,to:['test@example.invalid'],text:'Synthetic technical test, no patient data'};
test('delivery unconfigured: no fabricated success or provider request',async()=>{
 let called=false;const handle=createDelivery({env:{},fetcher:async()=>{called=true;}});
 assert.deepEqual((await handle('/v1/delivery/status','POST',{},'owner')).data,{protocol:1,mail:false,localizedMail:1,reportLanguages:['sl','uk'],privateStorage:false,retentionDays:7,linkSeconds:900});
 await assert.rejects(handle('/v1/delivery/report','POST',report,'owner'),e=>e.status===503);assert.equal(called,false);
});
test('durable email receipt deduplicates concurrent retries AND backend restart',async()=>{
 const storage=memory();let count=0;
 const fetcher=async(url,options)=>{count++;assert.equal(url,'https://api.resend.com/emails');assert.equal(JSON.parse(options.body).to[0],'test@example.invalid');assert(options.headers['Idempotency-Key']);return {ok:true,json:async()=>({id:'simulated-provider-receipt'})};};
 const config={env,storage,fetcher,now:()=>100000};let handle=createDelivery(config);
 const results=await Promise.all([handle('/v1/delivery/report','POST',report,'owner'),handle('/v1/delivery/report','POST',report,'owner')]);
 assert.equal(count,1);assert(results.every(r=>r.data.state==='accepted'));
 handle=createDelivery(config);assert.equal((await handle('/v1/delivery/report','POST',report,'owner')).data.duplicate,true);assert.equal(count,1);
 await assert.rejects(handle('/v1/delivery/report','POST',{...report,text:'different'},'owner'),e=>e.status===409);
 await handle('/v1/delivery/report','POST',report,'other-device');assert.equal(count,2);
});
test('uncertain provider response keeps stable idempotency key and bounded retry window',async()=>{
 const storage=memory();let fail=true,time=100000;const keys=[];
 const handle=createDelivery({env,storage,now:()=>time,fetcher:async(_,opts)=>{keys.push(opts.headers['Idempotency-Key']);return {ok:!fail,json:async()=>({id:'receipt'})};}});
 await assert.rejects(handle('/v1/delivery/report','POST',report,'owner'),e=>e.status===502);
 fail=false;await handle('/v1/delivery/report','POST',report,'owner');assert.equal(keys[0],keys[1]);
 time+=24*3600000;await assert.rejects(handle('/v1/delivery/report','POST',{...report,id:'expired'},'owner'),e=>e.status===410);
});
test('private event bundle: separate consent, patient isolation, expiry, revocation wins',async()=>{
 const storage=memory();let time=100000;const handle=createDelivery({env,storage,now:()=>time});
 const body={id:'clip-a',patient:'patient-a',createdAt:time,zip:Buffer.from([0x50,0x4b,3,4,0,0]).toString('base64'),sharingConsent:true};
 await assert.rejects(handle('/v1/delivery/clip','POST',{...body,sharingConsent:false},'owner'),e=>e.status===403);
 const result=await handle('/v1/delivery/clip','POST',body,'owner');assert.equal(result.data.expires,time+7*86400000);assert.match(result.data.format,/manifest/);
 assert.equal((await handle('/v1/delivery/clip-link','POST',body,'owner')).data.expiresIn,900);
 await assert.rejects(handle('/v1/delivery/clip-link','POST',{...body,patient:'patient-b'},'owner'),e=>e.status===410);
 await handle('/v1/delivery/clip-delete','POST',body,'owner');assert.equal(storage.blobs.size,0);
 await assert.rejects(handle('/v1/delivery/clip','POST',body,'owner'),e=>e.status===410);
 await assert.rejects(handle('/v1/delivery/clip-link','POST',body,'owner'),e=>e.status===410);
 time+=7*86400000;await assert.rejects(handle('/v1/delivery/clip','POST',{...body,id:'old'},'owner'),e=>e.status===410);
});

test('presigned access never extends beyond capture-age deadline',async()=>{
 const storage=memory();let time=100000,ttl=0;
 storage.link=async(k,seconds)=>{ttl=seconds;return 'https://private.invalid/test';};
 const handle=createDelivery({env,storage,now:()=>time});
 const body={id:'deadline',patient:'patient-a',createdAt:time,zip:Buffer.from([0x50,0x4b,3,4]).toString('base64'),sharingConsent:true};
 await handle('/v1/delivery/clip','POST',body,'owner');time+=7*86400000-5000;
 assert.equal((await handle('/v1/delivery/clip-link','POST',body,'owner')).data.expiresIn,5);assert.equal(ttl,5);
 time+=4500;await assert.rejects(handle('/v1/delivery/clip-link','POST',body,'owner'),e=>e.status===410);
});
test('delete during upload cannot resurrect a downloadable clip',async()=>{
 const storage=memory();const original=storage.blob;let handle;
 const body={id:'race',patient:'patient-a',createdAt:100000,zip:Buffer.from([0x50,0x4b,3,4]).toString('base64'),sharingConsent:true};
 storage.blob=async(k,v)=>{await handle('/v1/delivery/clip-delete','POST',body,'owner');await original(k,v);};
 handle=createDelivery({env,storage,now:()=>100000});
 await assert.rejects(handle('/v1/delivery/clip','POST',body,'owner'),e=>e.status===410);assert.equal(storage.blobs.size,0);
});
