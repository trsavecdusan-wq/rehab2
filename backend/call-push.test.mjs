import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';

test('contact language follows invitation and both call directions without changing an active call',async()=>{
 const records=new Map(),owner='language-owner',hash=s=>createHash('sha256').update(s).digest('hex'),secret='e'.repeat(64),token=hash(owner)+'.'+secret;
 const api=createCalls({store:{get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))}});
 const patient=(a,b={})=>api(a,b,owner,true),peer=(a,b={})=>api(a,b,token,false);
 await patient('configure',{contact:'friend',incoming:true,outgoing:true,language:'pt-br'});
 const {invite}=await patient('invite',{contact:'friend'});
 assert.equal((await peer('claim',{invite,secret})).language,'pt-br');
 assert.equal((await peer('status')).language,'pt-br');
 const first=await patient('start',{contact:'friend'});
 assert.equal(first.language,'pt-br');assert.equal((await peer('poll')).language,'pt-br');
 await patient('configure',{contact:'friend',incoming:true,outgoing:true,language:'uk'});
 assert.equal((await peer('poll')).language,'pt-br');
 await peer('end',{id:first.id});
 const second=await peer('start');assert.equal(second.language,'uk');
 assert.equal((await patient('poll')).language,'uk');
 await assert.rejects(patient('configure',{contact:'friend',language:'<script>'}),{status:400});
 await patient('configure',{contact:'friend',incoming:true,outgoing:true});
 assert.equal((await peer('status')).language,'uk');
});

test('push registration is authenticated, routed only to allowed recipient, and removed on re-pair',async()=>{
 const records=new Map(),sent=[];const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))};
 const owner='test-owner',hash=s=>createHash('sha256').update(s).digest('hex'),secret='c'.repeat(64),token=hash(owner)+'.'+secret;
 const api=createCalls({store,push:async(...a)=>{sent.push(a);return {sent:true}}});const patient=(a,b={})=>api(a,b,owner,true),peer=(a,b={})=>api(a,b,token,false);
 await assert.rejects(peer('registerPush',{token:'p'.repeat(30)}),{status:401});
 await patient('configure',{contact:'profile_friend',incoming:true,outgoing:true});
 const {invite}=await patient('invite',{contact:'profile_friend'});await peer('claim',{invite,secret});
 await peer('registerPush',{token:'peer-token'.repeat(5)});await patient('registerPush',{profile:'profile',token:'patient-token'.repeat(5)});
 const a=await patient('start',{contact:'profile_friend'});await new Promise(r=>setImmediate(r));assert.equal(sent[0][0],'peer-token'.repeat(5));assert.equal(sent[0][1],a.id);assert.equal(sent[0][2],'ring');
 await patient('end',{contact:'profile_friend',id:a.id});await new Promise(r=>setImmediate(r));assert.equal(sent[1][2],'end');
 const b=await peer('start');await new Promise(r=>setImmediate(r));assert.equal(sent[2][0],'patient-token'.repeat(5));
 await peer('end',{id:b.id});
 await patient('revoke',{contact:'profile_friend',confirmation:(await peer('status')).confirmation});
 const next=await patient('invite',{contact:'profile_friend'});await peer('claim',{invite:next.invite,secret:'d'.repeat(64)});
 const after=await patient('start',{contact:'profile_friend'});assert.equal(after.pushRegistered,false);
 await assert.rejects(peer('poll'),{status:401});
});

test('provider failure is visible in call state without leaking provider details',async()=>{
 const owner='test-failure',hash=s=>createHash('sha256').update(s).digest('hex');
 let value={contacts:{friend:{approved:true,outgoing:true,incoming:true,peerHash:hash(hash(owner)+'.secret'),peerPush:'t'.repeat(30)}}};
 const api=createCalls({store:{get:async()=>structuredClone(value),put:async(k,v)=>{value=structuredClone(v)}},push:async()=>{throw Error('private-provider-detail')}});
 const result=await api('start',{contact:'friend'},owner,true);await new Promise(r=>setImmediate(r));
 const status=await api('poll',{id:result.id},owner,true);assert.equal(status.pushDelivery,'failed');assert.ok(!JSON.stringify(status).includes('private-provider-detail'));
});


test('FCM provider scopes credentials, caches authorization and sends only opaque call metadata',async()=>{
 const {generateKeyPairSync,createVerify}=await import('node:crypto');
 const {createCallPush}=await import('./call-push.mjs');
 const {privateKey,publicKey}=generateKeyPairSync('rsa',{modulusLength:2048});
 let auth=0;const messages=[];
 const push=createCallPush({env:{CALL_FCM_PROJECT:'test-project',CALL_FCM_CLIENT_EMAIL:'test@example.invalid',CALL_FCM_PRIVATE_KEY_B64:Buffer.from(privateKey.export({type:'pkcs8',format:'pem'})).toString('base64')},fetcher:async(url,options)=>{
  if(url==='https://oauth2.googleapis.com/token'){
   auth++;const parts=options.body.get('assertion').split('.');
   assert.ok(createVerify('RSA-SHA256').update(parts[0]+'.'+parts[1]).verify(publicKey,parts[2],'base64url'));
   const claims=JSON.parse(Buffer.from(parts[1],'base64url'));
   assert.equal(claims.scope,'https://www.googleapis.com/auth/firebase.messaging');
   return {ok:true,json:async()=>({access_token:'test-access-token'})};
  }
  assert.equal(url,'https://fcm.googleapis.com/v1/projects/test-project/messages:send');
  assert.equal(options.headers.Authorization,'Bearer test-access-token');
  messages.push(JSON.parse(options.body).message);return {ok:true};
 }});
 await push('device-token','a'.repeat(48),'ring',1234);await push('device-token','a'.repeat(48),'end',1234);
 assert.equal(auth,1);assert.deepEqual(Object.keys(messages[0].data).sort(),['event','expires','id','type']);
 assert.equal(messages[0].android.ttl,'45s');assert.equal(messages[1].android.ttl,'0s');
 assert.equal(messages[0].android.restricted_package_name,'com.rehab2');
 assert.deepEqual(await push('', 'a'.repeat(48),'ring',1234),{sent:false,reason:'unregistered'});
});
