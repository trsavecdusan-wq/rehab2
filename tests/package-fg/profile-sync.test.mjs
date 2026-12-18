import {test} from 'node:test';
import assert from 'node:assert/strict';
import {randomBytes,createCipheriv,createDecipheriv} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {mkdtempSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {PatientDevices} from '../../backend/patient-devices.mjs';

test('Android profile envelope with Node sync, replay after lost response and new enrollment',async()=>{
  const dir=mkdtempSync(join(tmpdir(),'rehab-profile-'));
  const src='app/src/main/java/com/rehab2/data/';
  execFileSync('javac',['-encoding','UTF-8','-d',dir,src+'ProtectedEnvelope.java',src+'ProfileDelta.java','tests/package-fg/ProfileDeltaInterop.java']);
  const key=randomBytes(32);
  const java=(op,input)=>execFileSync('java',['-cp',dir,'ProfileDeltaInterop',op],{input:Buffer.concat([key,input])});
  const box=java('seal',Buffer.alloc(0));
  const aad=Buffer.from(JSON.stringify([1,'shared','aiMemory','entry','operation',0,false]));
  const event={kind:'aiMemory',id:'entry',eventId:'operation',expected:0,deleted:false,
    value:{v:1,nonce:box.subarray(0,12).toString('base64url'),ciphertext:box.subarray(12).toString('base64url')}};
  let saved='{}';
  const create=()=>new PatientDevices(fn=>{
    const draft=JSON.parse(saved),result=fn(draft);
    saved=JSON.stringify(draft);
    return result;
  });
  const api=create();
  await api.provision('shared','owner',['caregiver']);
  const add=async client=>client.enroll('shared',(await client.invitation('shared','owner','demo')).code);
  const a=await add(api);
  await api.sync('shared',a,event);
  const restart=create(),b=await add(restart);
  assert.equal((await restart.sync('shared',a,event)).repeated,true);
  const {records}=await restart.changes('shared',b);
  assert.equal(records.length,1);
  const value=records[0].value;
  const bytes=Buffer.from(value.ciphertext,'base64url');
  const dec=createDecipheriv('aes-256-gcm',key,Buffer.from(value.nonce,'base64url'));
  dec.setAAD(aad);dec.setAuthTag(bytes.subarray(-16));
  const plain=Buffer.concat([dec.update(bytes.subarray(0,-16)),dec.final()]);
  assert.equal(plain.toString(),'Hvala · Дякую');
  const nonce=randomBytes(12),enc=createCipheriv('aes-256-gcm',key,nonce);
  enc.setAAD(aad);
  assert.deepEqual(java('open',Buffer.concat([nonce,enc.update(plain),enc.final(),enc.getAuthTag()])),plain);
  assert.ok(!saved.includes('Hvala')&&!saved.includes('Дякую'));
});
