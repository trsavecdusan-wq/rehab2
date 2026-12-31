import test from 'node:test';
import assert from 'node:assert/strict';
import {createCalls} from './call-test-fixture.mjs';
import {createHash} from 'node:crypto';
test('durable pairing approval, direction enforcement, acceptance, isolation, revocation and expiry',async()=>{
  const records=new Map();const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))};
  let time=1000;let api=createCalls({store,now:()=>time});const owner='device-secret'.repeat(4), hash=s=>createHash('sha256').update(s).digest('hex');
  const patient=(a,b={})=>api(a,b,owner,true);
  await patient('configure',{contact:'dusan',outgoing:true,incoming:false});
  const {invite}=await patient('invite',{contact:'dusan'});const secret='b'.repeat(64), credential=hash(owner)+'.'+secret;
  const peer=(a,b={})=>api(a,b,credential,false);
  const claim=await peer('claim',{invite,secret});assert.equal(claim.pending,false);assert.equal(claim.approved,true);
  await assert.rejects(peer('claim',{invite,secret}),{status:410});
  await assert.rejects(peer('invite'),{status:403});
  await assert.rejects(peer('start'),{status:403});
  await assert.rejects(patient('approve',{contact:'dusan',confirmation:'BAD'}),{status:409});
  // No second caregiver approval: the device-issued invitation grants access.
  api=createCalls({store,now:()=>time});assert.equal((await peer('status')).approved,true);
  await assert.rejects(peer('start'),{status:403});
  const call=await patient('start',{contact:'dusan'});assert.equal((await peer('poll')).id,call.id);
  await assert.rejects(patient('signal',{contact:'dusan',id:call.id,kind:'offer',payload:{}}),{status:409});
  await peer('accept',{id:call.id});
  await patient('signal',{contact:'dusan',id:call.id,kind:'offer',payload:{type:'offer',sdp:'test'}});
  assert.equal((await peer('poll',{id:call.id})).events.length,1);
  assert.equal((await patient('poll')).id,call.id);
  await assert.rejects(api('poll',{},hash(owner)+'.'+'c'.repeat(64),false),{status:401});
  await patient('revoke',{contact:'dusan'});await assert.rejects(peer('poll'),{status:401});
  assert.equal((await patient('poll')).state,'idle');
  const revoked=await patient('invite',{contact:'dusan'});
  await patient('revoke',{contact:'dusan'});
  await assert.rejects(peer('claim',{invite:revoked.invite,secret}),{status:410});
  const next=await patient('invite',{contact:'dusan'});time+=86400000;
  await assert.rejects(peer('claim',{invite:next.invite,secret}),{status:410});
});

test('invitation lasts 24 hours across restart and remains single use',async()=>{
  let time=1000,value={contacts:{}};
  const store={get:async()=>structuredClone(value),put:async(k,v)=>{value=structuredClone(v)}};
  const owner='test-device',hash=s=>createHash('sha256').update(s).digest('hex');
  let api=createCalls({store,now:()=>time});
  await api('configure',{contact:'friend',incoming:true,outgoing:true},owner,true);
  const issued=await api('invite',{contact:'friend'},owner,true);
  assert.equal(issued.expiresIn,86400);
  time+=86400000-1;
  api=createCalls({store,now:()=>time});
  const secret='a'.repeat(64),token=hash(owner)+'.'+secret;
  assert.equal((await api('claim',{invite:issued.invite,secret},token,false)).approved,true);
  await assert.rejects(api('claim',{invite:issued.invite,secret},token,false),{status:410});
  time+=86400000;
  assert.equal((await api('status',{},token,false)).approved,true);
});

test('previously issued invitations keep explicit approval until reissued',async()=>{
  const owner='legacy-device',hash=s=>createHash('sha256').update(s).digest('hex');
  const invite=hash(owner)+'.'+'a'.repeat(48),secret='b'.repeat(64);
  let value={contacts:{friend:{inviteHash:hash(invite),inviteExpires:2000,incoming:true,outgoing:true}}};
  const store={get:async()=>structuredClone(value),put:async(k,v)=>{value=structuredClone(v)}};
  const api=createCalls({store,now:()=>1000}),token=hash(owner)+'.'+secret;
  const result=await api('claim',{invite,secret},token,false);
  assert.equal(result.pending,true);assert.equal(result.approved,false);
  await assert.rejects(api('start',{},token,false),{status:403});
});

// Standalone calls checks include these. Full CI discovers each file separately.
if(process.env.NOVAREHAB_DISCOVER_CALL_SUITES!=='1'){
  await import('./call-transcript.test.mjs');
  await import('./call-page.test.mjs');
  await import('./call-history.test.mjs');
}

test('a stale caregiver screen cannot revoke the replacement phone',async()=>{
  const values=new Map();
  const api=createCalls({store:{get:async k=>structuredClone(values.get(k)||{contacts:{}}),
    put:async(k,v)=>values.set(k,structuredClone(v))}});
  const owner='synthetic'.repeat(7),contact='example';
  const send=(a,extra={})=>api(a,{contact,...extra},owner,true);
  await send('configure',{outgoing:true,incoming:true});
  async function pair(secret){
    const {invite}=await send('invite');
    const token=createHash('sha256').update(owner).digest('hex')+'.'+secret;
    const {confirmation}=await api('claim',{invite,secret},token,false);
    return {confirmation,status:()=>api('status',{},token,false)};
  }
  const old=await pair('b'.repeat(64));
  await send('revoke',{confirmation:old.confirmation});
  const current=await pair('d'.repeat(64));
  assert.notEqual(old.confirmation,current.confirmation);
  for(const confirmation of [old.confirmation,'',null,true]){
    await assert.rejects(send('revoke',{confirmation}),{status:409});
    assert.equal((await current.status()).approved,true);
  }
  await send('revoke',{confirmation:current.confirmation});
  await assert.rejects(current.status(),{status:401});
});
