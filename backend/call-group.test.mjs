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
const wav=()=>{const n=16000,b=Buffer.alloc(44+n*2);b.write('RIFF');b.writeUInt32LE(36+n*2,4);b.write('WAVEfmt ',8);b.writeUInt32LE(16,16);b.writeUInt16LE(1,20);b.writeUInt16LE(1,22);b.writeUInt32LE(16000,24);b.writeUInt32LE(32000,28);b.writeUInt16LE(2,32);b.writeUInt16LE(16,34);b.write('data',36);b.writeUInt32LE(n*2,40);return b.toString('base64');};
const say=(f,id,x={})=>f('transcribe',{id,audio:wav(),language:'sl',...x});
async function pair(){
  const s=await setup();
  await s.tablet('consent',{id:s.first.id,contact:'ana',enabled:true});await s.phones.ana('consent',{id:s.first.id,enabled:true});
  await say(s.phones.ana,s.first.id);
  return s;
}
test('transcription pauses for a guest and resumes only after all three agree to this link',async()=>{
  const {tablet,phones,first,tick}=await pair();
  const before=await tablet('poll',{id:first.id});assert.deepEqual(before.consent,{patient:true,peer:true});assert.equal(before.transcripts.length,1);
  const g=await tablet('start',{contact:'bor',join:first.id});
  const paused=await tablet('poll',{id:first.id});assert.deepEqual(paused.consent,{patient:false,peer:false});assert.notEqual(paused.captureEpoch,before.captureEpoch);
  await fails(say(phones.ana,first.id),403);
  await phones.bor('accept',{id:g.id});
  const link=(await tablet('poll',{id:first.id})).shared;assert.equal(link,(await phones.ana('poll')).mesh.id);
  // An older phone knows only the two-person consent. It never opens a shared transcript.
  await phones.bor('consent',{id:g.id,enabled:true});
  await tablet('consent',{id:first.id,contact:'ana',enabled:true,shared:link});await phones.ana('consent',{id:first.id,enabled:true,shared:link});
  tick(7000);await fails(say(phones.bor,g.id),403);await fails(say(phones.ana,first.id),403);
  await phones.bor('consent',{id:g.id,enabled:true,shared:'0'.repeat(48)});await fails(say(phones.bor,g.id),403);
  assert.deepEqual((await phones.bor('consent',{id:g.id,enabled:true,shared:link})).consent,{patient:true,peer:true});
  await say(phones.bor,g.id);await say(phones.ana,first.id);await say(tablet,first.id,{contact:'ana'});
  const rows=(await tablet('poll',{id:first.id})).transcripts;
  assert.deepEqual(rows.map(r=>[r.seq,r.source,r.speaker]),[[1,'peer_microphone',undefined],[2,'peer_microphone','guest'],[3,'peer_microphone',undefined],[4,'patient_microphone',undefined]]);
  // Words never travel to either phone.
  assert.deepEqual((await phones.ana('poll')).transcripts,[]);assert.deepEqual((await phones.bor('poll')).transcripts,[]);
  await phones.bor('end',{id:g.id});
  const back=await tablet('poll',{id:first.id});assert.deepEqual(back.consent,{patient:true,peer:true});assert.equal(back.transcripts.length,4);
  tick(7000);await say(phones.ana,first.id);
});
test('one stop ends shared transcription for the rest of the call and removes the words',async()=>{
  for(const who of ['ana','bor','tablet']){
    const {tablet,phones,first,tick}=await pair();
    const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
    const shared=(await tablet('poll',{id:first.id})).shared;
    const all=()=>Promise.all([tablet('consent',{id:first.id,contact:'ana',enabled:true,shared}),phones.ana('consent',{id:first.id,enabled:true,shared}),phones.bor('consent',{id:g.id,enabled:true,shared})]);
    await all();tick(7000);await say(phones.bor,g.id);
    const stop={enabled:false,stopForCall:true};
    if(who==='tablet')await tablet('consent',{id:first.id,contact:'ana',...stop});else await phones[who]('consent',{id:who==='ana'?first.id:g.id,...stop});
    await all();
    const p=await tablet('poll',{id:first.id});assert.deepEqual([p.consent,p.transcripts],[{patient:false,peer:false},[]],who);
    await phones.bor('end',{id:g.id});assert.deepEqual((await tablet('poll',{id:first.id})).consent,{patient:false,peer:false},who);
  }
});
test('a declined guest restores the pair, a withdrawal while ringing stays withdrawn',async()=>{
  const {tablet,phones,first}=await pair();
  let g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('end',{id:g.id});
  assert.deepEqual((await tablet('poll',{id:first.id})).consent,{patient:true,peer:true});
  g=await tablet('start',{contact:'cene',join:first.id});await phones.ana('consent',{id:first.id,enabled:false});await phones.cene('end',{id:g.id});
  const p=await tablet('poll',{id:first.id});assert.deepEqual([p.consent.peer,p.transcripts],[false,[]]);
});
test('removing the first contact closes the linked guest and the media link',async()=>{
  const {tablet,phones,first}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  await tablet('revoke',{contact:'ana'});
  assert.equal((await phones.bor('poll')).state,'idle');assert.equal((await tablet('poll',{id:g.id})).state,'idle');
});
test('ordinary limit stays, shared calls get room for their extra loops',async()=>{
  const {tablet,phones,first,tick}=await setup();
  const g=await tablet('start',{contact:'bor',join:first.id});await phones.bor('accept',{id:g.id});
  for(let i=0;i<300;i++)await phones.ana('poll');
  // Leaving must not cut off the two who stay; the ordinary limit returns with the next minute.
  await phones.bor('end',{id:g.id});for(let i=0;i<50;i++)await phones.ana('poll');
  tick(60001);for(let i=0;i<180;i++)await phones.ana('poll');await fails(phones.ana('poll'),429);
});
