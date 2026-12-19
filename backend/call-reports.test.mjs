import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls,memoryReports} from './call-test-fixture.mjs';
async function fixture(){
 const records=new Map(),reports=memoryReports();let time=100000,reviews=0;
 const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))};
 const options={store,reports,now:()=>time,review:async({rows})=>{reviews++;return [{labelSl:'SYNTHETIC'}]}};
 let api=createCalls(options);const token='synthetic-device-secret',owner=createHash('sha256').update(token).digest('hex'),secret='c'.repeat(64),peerToken=owner+'.'+secret;
 const contact='profile_friend';let id;
 const patient=(a,b={})=>api(a,{contact,id,...b},token,true),peer=(a,b={})=>api(a,{id,...b},peerToken,false);
 await patient('configure',{incoming:true,outgoing:true});const {invite}=await patient('invite');await peer('claim',{invite,secret});id=(await patient('start')).id;await peer('accept');
 return {patient,peer,reports,owner,otherWorker:()=>{
  const worker=createCalls(options);
  return (a,b={})=>worker(a,{contact,id,...b},token,true);
 },get id(){return id},get reviews(){return reviews},restart:()=>{api=createCalls(options)},advance:n=>time+=n,review:fn=>options.review=fn};
}
test('durable final transcript and prepared result survive independent server restarts, then acknowledge once',async()=>{
 const f=await fixture();await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});await f.patient('selection',{text:'Synthetic request'});await f.peer('end');f.restart();
 const a=await f.patient('finishReview',{catalog:[]});f.restart();const b=await f.patient('finishReview',{catalog:[]});assert.deepEqual(a,b);assert.equal(a.rows[0].text,'Synthetic request');assert.equal(f.reviews,1);
 await f.patient('ackReview');f.restart();await f.patient('ackReview');assert.equal((await f.patient('finishReview',{catalog:[]})).delivered,true);assert.equal(f.reviews,1);
 const saved=await f.reports.get(f.owner,f.id);assert.deepEqual(saved.rows,[]);assert.equal(saved.result,null);
});
test('restart during an active call preserves acknowledged text and marks end timing uncertain',async()=>{
 const f=await fixture();await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});await f.patient('selection',{text:'Survives restart'});f.advance(5000);f.restart();
 const r=await f.patient('finishReview',{catalog:[]});assert.equal(r.rows[0].text,'Survives restart');assert.equal(r.call.timingEstimated,true);
});
test('opt-out clears durable transcript; multiple accept cannot reset the original accepted time',async()=>{
 const f=await fixture();await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});await f.patient('selection',{text:'Must be removed'});f.advance(1000);await f.peer('accept');
 await f.peer('consent',{enabled:false});await f.peer('end');f.restart();const r=await f.patient('finishReview',{catalog:[]});assert.deepEqual(r.rows,[]);assert.equal(r.call.acceptedAt,100000);assert.equal(r.call.transcription,false);assert.equal(f.reviews,0);
});
test('storage failure keeps report retryable, and profile or peer cannot read another report',async()=>{
 const f=await fixture();await f.peer('end');const put=f.reports.put;f.reports.put=async()=>{throw Object.assign(Error('offline'),{status:503})};
 await assert.rejects(f.patient('finishReview',{catalog:[]}),{status:503});f.reports.put=put;f.restart();assert((await f.patient('finishReview',{catalog:[]})).call);
 await assert.rejects(f.patient('finishReview',{contact:'other_friend',catalog:[]}),{status:403});await assert.rejects(f.peer('finishReview',{catalog:[]}),{status:403});
});
test('processing lease recovers after a crash without concurrent duplicate review',async()=>{
 const f=await fixture();await f.peer('end');const saved=await f.reports.get(f.owner,f.id);await f.reports.put(f.owner,f.id,{...saved,state:'processing',leaseUntil:200000});f.restart();
 await assert.rejects(f.patient('finishReview',{catalog:[]}),{status:429});f.advance(180001);assert((await f.patient('finishReview',{catalog:[]})).call);
});
test('revoked pairing cannot retrieve a retained final report',async()=>{
 const f=await fixture();await f.peer('end');await f.patient('revoke');f.restart();await assert.rejects(f.patient('finishReview',{catalog:[]}),{status:403});
});

test('ready report, acknowledgment and peer history recheck authorization after revocation on a second worker',async()=>{
 const f=await fixture();await f.peer('end');
 await f.patient('finishReview',{catalog:[]});
 const other=f.otherWorker();await other('revoke');
 await assert.rejects(f.patient('finishReview',{catalog:[]}),{status:403});
 await assert.rejects(f.patient('ackReview'),{status:403});
 await assert.rejects(f.peer('history'),{status:401});
 assert.equal((await f.reports.get(f.owner,f.id)).state,'ready');
});
test('revoking a direction cancels the in-flight provider even if subsequently restored',async()=>{
 const f=await fixture();
 await f.patient('consent',{enabled:true});await f.peer('consent',{enabled:true});
 await f.patient('selection',{text:'Synthetic request'});await f.peer('end');
 let entered,release;
 const started=new Promise(resolve=>{entered=resolve});
 f.review(async({signal})=>{entered(signal);await new Promise(resolve=>{release=resolve});return []});
 f.restart();
 const result=f.patient('finishReview',{catalog:[]});
 const signal=await started;
 try{
  await f.patient('configure',{incoming:true,outgoing:true});
  assert.equal(signal.aborted,false);
  await f.patient('configure',{incoming:true,outgoing:false});
  assert.equal(signal.aborted,true);
  await f.patient('configure',{incoming:true,outgoing:true});
 }finally{release()}
 await assert.rejects(result,{status:403});
 assert.notEqual((await f.reports.get(f.owner,f.id)).state,'ready');
});
