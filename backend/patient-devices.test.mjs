import { test } from 'node:test';
import assert from 'node:assert/strict';
import {PatientDevices} from './patient-devices.mjs';

import {randomBytes,createCipheriv,createDecipheriv} from 'node:crypto';
function seal(key,record,data,patient='patient-a'){
 const iv=randomBytes(12),cipher=createCipheriv('aes-256-gcm',key,iv);
 cipher.setAAD(aad(patient,record));
 const payload=Buffer.concat([cipher.update(JSON.stringify(data)),cipher.final(),cipher.getAuthTag()]);
 return {...record,value:{v:1,nonce:iv.toString('base64url'),ciphertext:payload.toString('base64url')}};
}
function aad(patient,r){
 return Buffer.from(JSON.stringify([1,patient,r.kind,r.id,r.eventId,r.expected,r.deleted??false]));
}
function open(key,record,patient='patient-a'){
 const {nonce,ciphertext}=record.value,bytes=Buffer.from(ciphertext,'base64url');
 const decipher=createDecipheriv('aes-256-gcm',key,Buffer.from(nonce,'base64url'));
 decipher.setAAD(aad(patient,record));
 decipher.setAuthTag(bytes.subarray(-16));
 return JSON.parse(Buffer.concat([decipher.update(bytes.subarray(0,-16)),decipher.final()]));
}
function fixture(){let state={},tail=Promise.resolve(),time=1000;const api=new PatientDevices(fn=>{
  const task=tail.then(()=>{const staged=structuredClone(state);const out=fn(staged);state=staged;return structuredClone(out);});tail=task.catch(()=>{});return task;
},{now:()=>time});return {api,advance:ms=>time+=ms,state:()=>structuredClone(state)};}
async function setup(){const f=fixture();await f.api.provision('patient-a','caregiver',['caregiver']);await f.api.grantRoles('patient-a','caregiver','peer',['contact']);
 const devices=[];for(let i=0;i<3;i++){const invite=await f.api.invitation('patient-a','caregiver','synthetic-'+i);devices.push(await f.api.enroll('patient-a',invite.code));}return {...f,devices};}
test('three devices: exactly one atomic accept; no phantom missed call; old call cannot reopen',async()=>{
 const {api,devices}=await setup();assert.equal((await api.incoming('patient-a','call-a','peer')).length,3);
 const results=await Promise.allSettled(devices.map(d=>api.accept('patient-a','call-a',d)));
 assert.equal(results.filter(r=>r.status==='fulfilled').length,1);const winner=results.findIndex(r=>r.status==='fulfilled');assert.equal(results[winner].value.stopRinging.length,2);
 assert.equal(results[winner].value.reason,'handledElsewhere');assert.equal((await api.accept('patient-a','call-a',devices[winner])).alreadyAccepted,true);
 await api.end('patient-a','call-a',devices[winner]);await assert.rejects(api.accept('patient-a','call-a',devices[winner]),/HANDLED/);
});
test('revoke/authentication/expired invitation/contact must not become therapist',async()=>{
 const {api,devices,advance}=await setup();await assert.rejects(api.read('patient-a','peer','statistics'),/FORBIDDEN/);
 await assert.rejects(api.invitation('patient-a','peer','attack'),/FORBIDDEN/);
 const invite=await api.invitation('patient-a','caregiver','later');advance(24*60*60*1000);await assert.rejects(api.enroll('patient-a',invite.code),/EXPIRED/);
 await api.revoke('patient-a','caregiver',devices[0].id);await assert.rejects(api.sync('patient-a',devices[0],{}),/UNAUTHORIZED/);
 const next=await api.invitation('patient-a','caregiver','replacement');const device=await api.enroll('patient-a',next.code);assert.notEqual(device.id,devices[0].id);await assert.rejects(api.enroll('patient-a',next.code),/USED/);
 await assert.rejects(api.sync('patient-a',{...devices[1],token:'wrong'},{}),/UNAUTHORIZED/);
});
test('offline replay is idempotent; stale revision/data conflict rejected; device-local settings excluded',async()=>{
 const {api,devices}=await setup();const key=randomBytes(32),event=seal(key,{kind:'statistics',id:'exercise',eventId:'event1',expected:0},{attempts:1});
 assert.equal((await api.sync('patient-a',devices[0],event)).revision,1);assert.equal((await api.sync('patient-a',devices[1],event)).repeated,true);
 await assert.rejects(api.sync('patient-a',devices[0],seal(key,event,{attempts:2})),/EVENT_ID_CONFLICT/);
 await assert.rejects(api.sync('patient-a',devices[1],{...event,eventId:'event2'}),/REVISION_CONFLICT/);
 await assert.rejects(api.sync('patient-a',devices[0],{...event,kind:'volume'}),/DEVICE_LOCAL/);
 await api.provision('patient-b','caregiver',['caregiver']);await assert.rejects(api.sync('patient-b',devices[0],event),/UNAUTHORIZED/);
 assert.deepEqual(await api.read('patient-b','caregiver','statistics'),{});
});

test('prototype names cannot become patient, principal, device or event identities',async()=>{
 const {api,devices}=await setup();
 for(const name of ['__proto__','constructor','prototype','toString','valueOf']){
  await assert.rejects(api.provision(name,'caregiver',['caregiver']),/INVALID_ID/);
  await assert.rejects(api.grantRoles('patient-a','caregiver',name,['therapist']),/INVALID_ID/);
  await assert.rejects(api.revoke('patient-a','caregiver',name),/UNKNOWN_DEVICE/);
  await assert.rejects(api.sync('patient-a',devices[0],{kind:'statistics',id:name,eventId:'safe',expected:0,value:{}}),/INVALID_ID/);
 }
 assert.deepEqual(await api.read('patient-a','caregiver','statistics'),{});
});

test('new tablet catches up across concurrent edits, offline retry and deletion',async()=>{
 const {api,devices:[a,b],state}=await setup(),key=randomBytes(32),p='patient-a';
 const first=seal(key,{kind:'aiMemory',id:'p1',eventId:'op1',expected:0},{confirmed:'private-sample'});
 await api.sync(p,a,first);
 const page=await api.changes(p,b);
 assert.equal(open(key,page.records[0]).confirmed,'private-sample');
 assert.ok(!JSON.stringify(state()).includes('private-sample'));
 assert.throws(()=>open(key,page.records[0],'different'));
 assert.throws(()=>open(key,{...page.records[0],id:'swapped'}));
 const changes=['a','b'].map(eventId=>seal(key,{...first,eventId,expected:1},{confirmed:eventId}));
 const results=await Promise.allSettled(changes.map((ev,i)=>api.sync(p,[a,b][i],ev)));
 assert.equal(results.filter(r=>r.status==='fulfilled').length,1);
 assert.match(results.find(r=>r.status==='rejected').reason.message,/REVISION_CONFLICT/);
 assert.equal((await api.sync(p,b,first)).repeated,true);
 const last=await api.changes(p,b,page.next);
 assert.equal(last.records.length,1);assert.equal(last.records[0].revision,2);
 const deletion=seal(key,{...first,eventId:'op3',expected:2,deleted:true},null);
 await api.sync(p,a,deletion);
 const invite=await api.invitation(p,'caregiver','new');
 const c=await api.enroll(p,invite.code),snapshot=await api.changes(p,c);
 assert.equal(snapshot.records.length,1);
 assert.equal(snapshot.records[0].deleted,true);assert.equal(open(key,snapshot.records[0]),null);
 await assert.rejects(api.sync(p,b,changes[1]),/REVISION_CONFLICT/);
 assert.deepEqual((await api.changes(p,c,snapshot.next)).records,[]);
});
test('all supported kinds, paging and contact boundaries including revocation',async()=>{
 const {api,devices:[a,b]}=await setup(),key=randomBytes(32),p='patient-a';
 const kinds='layout contentManifest imageChunk speechChunk translation contact callHistory profile learning statistics progress aiMemory proposal favorite reporting language reportLocale plan lessonReset'.split(' ');
 for(const kind of kinds)await api.sync(p,a,seal(key,{kind,id:kind,eventId:kind,expected:0},{example:kind}));
 let cursor=0;const received=[];
 for(let i=0;i<10;i++){
  const page=await api.changes(p,b,cursor,2);
  received.push(...page.records.map(row=>open(key,row).example));cursor=page.next;
  if(!page.more)break;
 }
 assert.deepEqual(received,kinds);
 for(const kind of kinds)await assert.rejects(api.read(p,'peer',kind),/FORBIDDEN/);
 await assert.rejects(api.changes(p,b,cursor+1),/INVALID_CURSOR/);
 await assert.rejects(api.changes(p,b,0,500),/INVALID_LIMIT/);
 await api.provision('different','caregiver',['caregiver']);
 await assert.rejects(api.changes('different',b),/UNAUTHORIZED/);
 await api.revoke(p,'caregiver',b.id);
 await assert.rejects(api.changes(p,b),/UNAUTHORIZED/);
});
test('reject plaintext, extra fields, hardware settings and rewritten statistic',async()=>{
 const {api,devices:[a]}=await setup(),key=randomBytes(32),p='patient-a';
 const row=seal(key,{kind:'statistics',id:'attempt',eventId:'op1',expected:0},{attempts:1});
 for(const bad of [{...row,value:{plain:true}},{...row,extra:true},{...row,value:{...row.value,extra:true}}])
   await assert.rejects(api.sync(p,a,bad),/SEALED_RECORD_REQUIRED/);
 for(const kind of ['pin','accessToken','hardware','permissions','backup'])
   await assert.rejects(api.sync(p,a,{...row,kind}),/DEVICE_LOCAL/);
 await api.sync(p,a,row);
 await assert.rejects(api.sync(p,a,seal(key,{...row,eventId:'op2',expected:1},{attempts:2})),/IMMUTABLE_EVENT/);
 assert.equal((await api.changes(p,a)).records.length,1);
});
