import test from 'node:test';
import assert from 'node:assert/strict';
import {createCalls} from './call-test-fixture.mjs';
import {createHash} from 'node:crypto';
const hash=s=>createHash('sha256').update(s).digest('hex');
async function fixture(){
 let time=100000,records=new Map();
 const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))};
 let api=createCalls({store,now:()=>time});const owner='history-device';
 const patient=(a,b={})=>api(a,b,owner,true);
 async function pair(contact,letter){
  await patient('configure',{contact,incoming:true,outgoing:true});
  const {invite}=await patient('invite',{contact});const secret=letter.repeat(64),token=hash(owner)+'.'+secret;
  const peer=(a,b={})=>api(a,b,token,false);await peer('claim',{invite,secret});return peer;
 }
 const peer=await pair('profile_friend','a');
 return {patient,peer,pair,records,advance:n=>time+=n,restart:()=>api=createCalls({store,now:()=>time})};
}
test('missed ringing survives restart and repeated history reads do not duplicate records',async()=>{
 const f=await fixture();const call=await f.peer('start');f.advance(45001);f.restart();
 const a=await f.patient('history',{profile:'profile'}),b=await f.patient('history',{profile:'profile'});
 assert.deepEqual(a,b);assert.equal(a.history.length,1);assert.equal(a.history[0].id,call.id);assert.equal(a.history[0].outcome,'missed');assert.equal(a.history[0].peerHash,undefined);
});
test('decline and accepted call are distinct from missed; return call has a later time',async()=>{
 const f=await fixture();let call=await f.peer('start');await f.patient('end',{contact:'profile_friend',id:call.id});
 f.advance(1000);call=await f.peer('start');await f.patient('accept',{contact:'profile_friend',id:call.id});
 f.advance(5000);await f.peer('end',{id:call.id});
 f.advance(1000);call=await f.peer('start');await f.peer('end',{id:call.id});
 f.advance(1000);await f.patient('start',{contact:'profile_friend'});
 const rows=(await f.patient('history',{profile:'profile'})).history;
 assert.deepEqual(rows.map(x=>x.outcome),['declined','ended','missed','ringing']);
 assert.equal(rows[1].endedAt-rows[1].acceptedAt,5000);assert.ok(rows[3].startedAt>rows[2].startedAt);assert.equal(rows[3].caller,'patient');
});
test('history is scoped to profile and current peer pairing; old peer cannot fetch it',async()=>{
 const f=await fixture();const call=await f.peer('start');await f.peer('end',{id:call.id});
 assert.equal((await f.patient('history',{profile:'other'})).history.length,0);
 const other=await f.pair('other_friend','b');assert.equal((await other('history')).history.length,0);
 await f.patient('revoke',{contact:'profile_friend',confirmation:(await f.peer('status')).confirmation});
 const replacement=await f.pair('profile_friend','c');await assert.rejects(f.peer('history'),{status:401});
 assert.equal((await replacement('history')).history.length,0);
 await assert.rejects(f.patient('history'),{status:400});
});
test('history excludes records older than thirty days',async()=>{
 const f=await fixture();await f.peer('start');f.advance(31*86400000);f.restart();
 assert.equal((await f.patient('history',{profile:'profile'})).history.length,0);
});

test('Firestore adapter preserves history and reads legacy documents without history',async()=>{
 const {createCallStore}=await import('./call-store.mjs');
 const {generateKeyPairSync}=await import('node:crypto');
 const privateKey=generateKeyPairSync('rsa',{modulusLength:2048}).privateKey.export({type:'pkcs8',format:'pem'});
 let fields={record:{stringValue:'{"profile_friend":{"approved":true}}'}};
 const store=createCallStore({env:{FIRESTORE_MAIL_PROJECT:'synthetic',FIRESTORE_MAIL_CLIENT_EMAIL:'fixture@example.invalid',FIRESTORE_MAIL_PRIVATE_KEY_B64:Buffer.from(privateKey).toString('base64')},
  fetcher:async(url,options)=>{
   if(url.includes('oauth2'))return {ok:true,json:async()=>({access_token:'synthetic-access'})};
   if(options.method==='PATCH')fields=JSON.parse(options.body).fields;
   return {ok:true,status:200,json:async()=>({fields,updateTime:'synthetic-revision'})};
  }});
 const owner='a'.repeat(64),legacy=await store.get(owner);assert.deepEqual(legacy.history,[]);
 legacy.history=[{id:'call-fixture',caller:'peer',outcome:'missed'}];await store.put(owner,legacy);
 const restored=await store.get(owner);assert.deepEqual(restored.history,legacy.history);assert.deepEqual(restored.contacts,legacy.contacts);
});

test('final report has timing even with transcription disabled and no AI request',async()=>{
 const f=await fixture();await f.patient('configure',{contact:'profile_friend',incoming:true,outgoing:true,patientName:'Testni pacient'});
 assert.equal((await f.peer('status')).patientName,'Testni pacient');
 const call=await f.peer('start');f.advance(1000);await f.patient('accept',{id:call.id,contact:'profile_friend'});
 f.advance(3000);await f.peer('end',{id:call.id});
 const report=await f.patient('finishReview',{id:call.id,contact:'profile_friend',catalog:[]});
 assert.equal(report.call.endedAt-report.call.acceptedAt,3000);assert.equal(report.call.transcription,false);assert.deepEqual(report.rows,[]);assert.deepEqual(report.proposals,[]);
 await assert.rejects(f.peer('configure',{patientName:'spoof'}),{status:403});
});

test('history projects only authorized timing and contact fields on both roles',async()=>{
 const f=await fixture(); const {id}=await f.peer('start');
 await f.patient('accept',{contact:'profile_friend',id});f.advance(3000);
 await f.peer('end',{id});
 const row=[...f.records.values()].find(x=>x.history?.length).history[0];
 Object.assign(row,{futurePrivateField:'synthetic only',transcript:'test',reportDelivered:true,missedMailOwner:false});
 f.restart();
 for(const device of [true,false]){
  const {history}=device?await f.patient('history',{profile:'profile'}):await f.peer('history');
  assert.equal(history.length,1);const h=history[0];
  const fields=['id','caller','contact','startedAt','acceptedAt','endedAt','outcome','ringUntil'];
  if(device)fields.push('handledHere');
  assert.deepEqual(Object.keys(h).sort(),fields.sort());
  assert.equal(h.endedAt-h.acceptedAt,3000);
 }
});
