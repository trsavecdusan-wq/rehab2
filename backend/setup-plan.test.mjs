import {test} from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
import {planNewProfile,confirmNewProfile,acceptContactLink} from './setup-plan.mjs';
import {PatientDevices} from './patient-devices.mjs';

test('new profile uses the current 25 neutral Android home IDs, no inherited content, stale or duplicate commit',async()=>{
  const layout=readFileSync(new URL('../app/src/main/java/com/rehab2/aac/AacHomeLayout.kt',import.meta.url),'utf8');
  const ids=JSON.parse('['+layout.match(/val ids = listOf\(([^)]+)\)/)[1]+']');
  const settings={display:'uk',speech:'sl',grid:5,style:'REALISTIC',assistance:'guided'};
  const plan=planNewProfile({...settings,photo:'other.png',role:'caregiver'},ids);
  assert.deepEqual(Object.keys(plan).sort(),[...Object.keys(settings),'schema','mode','catalog'].sort());
  assert.equal(plan.display,'uk');assert.equal(plan.speech,'sl');
  assert.throws(()=>planNewProfile({...settings,grid:7},ids));
  assert.throws(()=>planNewProfile(settings,[...ids.slice(1),ids[1]]));
  const state={},service=new PatientDevices(fn=>fn(state));
  const adapter={genericHomeIds:()=>ids,commitNew:()=>service.provision('p1','owner',['caregiver'])};
  assert.deepEqual(state,{});
  await assert.rejects(confirmNewProfile({...plan,catalog:[...ids].reverse()},adapter));
  assert.equal(await confirmNewProfile(plan,adapter),1);
  await assert.rejects(confirmNewProfile(plan,adapter),/ALREADY_EXISTS/);
  const code=(await service.invitation('p1','owner','Screen')).code;
  await service.enroll('p1',code);
  await assert.rejects(service.enroll('p1',code),/EXPIRED_OR_USED/);
});

test('same contact claim from QR and link, malformed data never reaches claim',async()=>{
  const token='a'.repeat(64)+'.'+'b'.repeat(48);
  const base='https://novarehab-backend.onrender.com/call';
  const calls=[];
  const claim=async value=>{calls.push(value);return 'pending'};
  for(const source of ['qr','link']){
    assert.equal(await acceptContactLink(source,base+'?lang=uk#'+token,claim),'pending');
    for(const bad of [base.replace('https','http'),base.replace('.com','.com.invalid'),base+'?lang=xx',base+'?next=1',base+'/..'])
      await assert.rejects(acceptContactLink(source,bad+'#'+token,claim));
  }
  assert.deepEqual(calls,[token,token]);
});
