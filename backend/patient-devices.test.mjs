import { test } from 'node:test';
import assert from 'node:assert/strict';
import {PatientDevices} from './patient-devices.mjs';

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
 const {api,devices}=await setup();const event={kind:'statistics',id:'exercise',eventId:'event1',expected:0,value:{attempts:1}};
 assert.equal((await api.sync('patient-a',devices[0],event)).revision,1);assert.equal((await api.sync('patient-a',devices[1],event)).repeated,true);
 await assert.rejects(api.sync('patient-a',devices[0],{...event,value:{attempts:2}}),/EVENT_ID_CONFLICT/);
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
