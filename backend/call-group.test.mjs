import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';
const hash=s=>createHash('sha256').update(s).digest('hex');
async function setup(names=['ana','bor','cene']){
  const rows=new Map(),pushes=[];let clock=1000000;
  const token='synthetic-owner-'.repeat(3),owner=hash(token);
  const api=createCalls({now:()=>clock,push:async(t,k,event)=>{pushes.push([t,event]);return {sent:true};},transcribe:async()=>'x',review:async()=>[],
    store:{get:async k=>structuredClone(rows.get(k)||{contacts:{}}),put:async(k,v)=>rows.set(k,structuredClone(v))}});
  const tablet=(a,b={})=>api(a,b,token,true),phones={};
  for(const [i,n] of names.entries()){
    await tablet('configure',{contact:n,outgoing:true,incoming:true});
    const {invite}=await tablet('invite',{contact:n}),secret=String(i+1).repeat(64),cred=owner+'.'+secret;
    await api('claim',{invite,secret},cred,false);
    phones[n]=(a,b={})=>api(a,b,cred,false);
    await phones[n]('registerPush',{token:n.padEnd(30,'_')});
  }
  const first=await tablet('start',{contact:'ana'});await phones.ana('accept',{id:first.id});
  return {tablet,phones,first,pushes,tick:ms=>{clock+=ms;},rows,owner};
}
const fails=(p,status)=>assert.rejects(p,e=>e.status===status);
test('only the handling tablet adds one other approved contact to an accepted call',async()=>{
  const {tablet,phones,first}=await setup();
  await fails(phones.bor('start',{join:first.id}),403);
  await fails(phones.ana('start',{join:first.id}),403);
  await fails(phones.bor('start'),409);
  await fails(tablet('start',{contact:'bor'}),409);
  await fails(tablet('start',{contact:'ana',join:first.id}),403);
  await fails(tablet('start',{contact:'bor',join:'0'.repeat(48)}),403);
  const g=await tablet('start',{contact:'bor',join:first.id});
  await fails(tablet('start',{contact:'cene',join:first.id}),409);
  await fails(tablet('start',{contact:'cene',join:g.id}),403);
  assert.equal((await phones.bor('poll')).state,'ringing');
  assert.equal((await phones.ana('poll')).mesh,undefined);
  await phones.bor('accept',{id:g.id});
  const a=await phones.ana('poll'),b=await phones.bor('poll');
  assert.equal(a.mesh.id,b.mesh.id);assert.deepEqual([a.mesh.offer,b.mesh.offer],[true,false]);
  assert.equal((await tablet('poll',{id:first.id})).mesh,undefined);
  assert.equal((await phones.cene('poll')).state,'idle');
});
test('contact link carries only its two members and the right signaling roles',async()=>{
  const {tablet,phones,first}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  const link=(await phones.ana('poll')).mesh.id;
  const A=(op,x={})=>phones.ana('mesh',{id:first.id,link,op,...x}),B=(op,x={})=>phones.bor('mesh',{id:g.id,link,op,...x});
  await A('signal',{kind:'offer',payload:{sdp:'o'}});
  await fails(B('signal',{kind:'offer',payload:{}}),403);await fails(A('signal',{kind:'answer',payload:{}}),403);
  await fails(A('signal',{kind:'games',payload:{}}),400);
  assert.deepEqual((await B('poll')).events.map(e=>e.kind),['offer']);assert.equal((await A('poll')).events.length,0);
  await B('signal',{kind:'answer',payload:{sdp:'a'}});assert.deepEqual((await A('poll')).events.map(e=>e.kind),['answer']);
  assert.equal((await phones.ana('mesh',{id:first.id,link:'x',op:'poll'})).state,'idle');
  await fails(phones.cene('mesh',{id:first.id,link,op:'poll'}),403);
  await fails(tablet('mesh',{id:first.id,contact:'ana',link,op:'poll'}),403);
  // Ordinary signaling of both calls never contains the contact link.
  assert.equal((await phones.ana('poll')).events.length,0);assert.equal((await phones.bor('poll')).events.length,0);
});
test('guest leaves alone, another guest gets a fresh link, first call closes everyone',async()=>{
  const {tablet,phones,first,pushes,rows,owner}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  const old=(await phones.ana('poll')).mesh.id;
  await phones.bor('end',{id:g.id});
  assert.equal((await phones.ana('poll')).state,'accepted');assert.equal((await phones.ana('poll')).mesh,undefined);
  const n=await tablet('start',{contact:'cene',join:first.id});await phones.cene('accept',{id:n.id});
  assert.notEqual((await phones.ana('poll')).mesh.id,old);
  pushes.length=0;await tablet('end',{id:first.id,contact:'ana'});await new Promise(r=>setTimeout(r,5));
  assert.equal((await phones.cene('poll')).state,'idle');assert.equal((await phones.ana('poll')).state,'idle');
  assert.ok(pushes.some(([t,e])=>t.startsWith('cene')&&e==='end'));
  assert.deepEqual(rows.get(owner).history.map(h=>h.outcome),['ended','ended','ended']);
  assert.ok((await tablet('start',{contact:'bor'})).id); // nothing keeps the profile busy
});
test('declined or expired guest leaves the first call untouched',async()=>{
  const {tablet,phones,first,tick}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('end',{id:g.id});
  assert.equal((await tablet('poll',{id:first.id})).state,'accepted');
  const e=await tablet('start',{contact:'cene',join:first.id});tick(46000);
  assert.equal((await tablet('poll',{id:e.id})).state,'idle');
  assert.equal((await tablet('poll',{id:first.id})).state,'accepted');
});
test('transcription stops when a third person is invited and cannot restart',async()=>{
  const {tablet,phones,first}=await setup();
  await tablet('consent',{id:first.id,contact:'ana',enabled:true});await phones.ana('consent',{id:first.id,enabled:true});
  const before=await tablet('poll',{id:first.id});assert.deepEqual(before.consent,{patient:true,peer:true});
  const g=await tablet('start',{contact:'bor',join:first.id});
  const after=await tablet('poll',{id:first.id});assert.deepEqual(after.consent,{patient:false,peer:false});assert.notEqual(after.captureEpoch,before.captureEpoch);
  await phones.bor('accept',{id:g.id});
  for(const [f,id,contact] of [[phones.ana,first.id],[phones.bor,g.id],[tablet,first.id,'ana'],[tablet,g.id,'bor']])
    assert.deepEqual((await f('consent',{id,contact,enabled:true})).consent,{patient:false,peer:false});
  await fails(phones.ana('transcribe',{id:first.id,audio:''}),403);
});
test('removing the first contact closes the linked guest and the media link',async()=>{
  const {tablet,phones,first}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  await tablet('revoke',{contact:'ana'});
  assert.equal((await phones.bor('poll')).state,'idle');assert.equal((await tablet('poll',{id:g.id})).state,'idle');
});
test('ordinary limit stays, shared calls get room for their extra loops',async()=>{
  const {tablet,phones,first}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  for(let i=0;i<300;i++)await phones.ana('poll');
  await phones.bor('end',{id:g.id});await fails(phones.ana('poll'),429);
});
