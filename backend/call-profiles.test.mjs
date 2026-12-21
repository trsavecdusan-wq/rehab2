import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createBackend} from './server.mjs';
import {createCalls} from './calls.mjs';
import {callProfiles} from './call-profiles.mjs';
const hash=v=>createHash('sha256').update(v).digest('hex');
const a='A'.repeat(48),b='B'.repeat(48),peerKey='c'.repeat(64),phone=hash(a)+'.'+peerKey;
const group=[{owner:hash(a),profile:'first'},{owner:hash(b),profile:'second'}];
const tick=()=>new Promise(resolve=>setImmediate(resolve));
async function setup(offline=false,configured=group,secondaryId='friend',now=Date.now,managePeerDevices){
 const records=new Map(),reports=new Map(),sent=[];
 const store={get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v)),
 reports:{get:async(k,id)=>reports.get(k+id),put:async(k,id,v)=>reports.set(k+id,v)}};
 const api=createCalls({groups:[configured],store,now,managePeerDevices,push:async(token,id,event,expires,contact)=>{
    sent.push([token,id,event,contact]);if(offline&&token==='a'.repeat(32))return new Promise(()=>{});return {sent:true}
 }});
 const tablet=(i)=>(action,params={})=>api(action,{profile:group[i].profile,contact:group[i].profile+'_'+(i?secondaryId:'friend'),...params},i?b:a,true);
 const first=tablet(0),second=tablet(1),peer=(action,p={})=>api(action,p,phone,false);
 await first('configure',{incoming:true,outgoing:true});
 const {invite}=await first('invite');await peer('claim',{invite,secret:peerKey});
 for(const [client,key] of [[first,'a'],[second,'b'],[peer,'p']])await client('registerPush',{token:key.repeat(32)});
 return {api,first,second,peer,sent,store};
}
for(const index of [0,1])test('First answer wins, including simultaneous taps, winner '+index,async()=>{
 const {first,second,peer,sent}=await setup();
 const [winner,other]=index?[second,first]:[first,second];
 const {id}=await peer('start');await tick();
 assert.deepEqual(sent.map(([t,k,e])=>[t[0],k,e]),[['a',id,'ring'],['b',id,'ring']]);
 assert.deepEqual(sent.map(row=>row[3]),['first_friend','second_friend']);
 assert.equal((await second('poll',{id})).contact,'second_friend');
 const answers=await Promise.allSettled([winner('accept',{id}),other('accept',{id})]);
 assert.equal(answers[0].value.accepted,true);assert.equal(answers[1].reason.status,409);
 await tick();assert.deepEqual(sent.map(([t,,e])=>t[0]+e),['aring','bring',index?'aend':'bend']);
 assert.equal((await winner('accept',{id})).accepted,true);
 assert.deepEqual(await other('poll',{id}),{state:'idle'});
 for(const action of ['end','signal','language','consent','selection'])await assert.rejects(other(action,{id}),{status:409});
 await winner('signal',{id,kind:'answer',payload:{sdp:'synthetic'}});
 assert.equal((await peer('poll',{id})).events.length,1);
 await winner('end',{id});await assert.rejects(other('finishReview',{id}),{status:403});
 assert.equal((await second('history')).history[0].contact,'second_friend');
 assert.ok(!JSON.stringify(await peer('history')).includes(hash(b)));
});
test('An unreachable first tablet does not delay answering, and tokens rotate',async()=>{
 const {peer,second,sent}=await setup(true);
 await second('registerPush',{token:'z'.repeat(32)});
 const {id}=await peer('start');await tick();
 assert.deepEqual(sent.map(([t])=>t[0]),['a','z']);
 assert.equal((await peer('poll',{id})).pushDelivery,'submitted');
 assert.equal((await second('accept',{id})).accepted,true);await peer('end',{id});
});
test('Secondary calls the same peer without changing the original grant',async()=>{
 const {peer,first,second,api}=await setup();
 await assert.rejects(second('invite'),{status:403});
 await assert.rejects(second('revoke'),{status:403});
 await assert.rejects(second('poll',{profile:'first'}),{status:403});
 await assert.rejects(second('configure',{contact:'second_other',outgoing:true}),{status:403});
 const {id}=await second('start');assert.equal((await peer('accept',{id})).accepted,true);
 assert.deepEqual(await first('poll',{id}),{state:'idle'});
 await assert.rejects(api('poll',{id},'D'.repeat(48),true),{status:403});
 await peer('end',{id});
 const next=await peer('start');assert.equal((await first('poll')).id,next.id);
 await second('end',{id:next.id});assert.deepEqual(await peer('poll'),{state:'idle'});
});
test('Duplicate credentials cannot identify independent devices',()=>assert.throws(()=>callProfiles([group,group])));

test('A struggling tablet cannot exhaust the other tablet or caller polling budget',async()=>{
 const {peer,first,second}=await setup();
 for(let i=0;i<177;i++)await first('poll');
 await assert.rejects(first('poll'),{status:429});
 const {id}=await peer('start');
 assert.equal((await second('poll')).id,id);
 assert.equal((await second('accept',{id})).accepted,true);
 assert.equal((await peer('poll',{id})).state,'accepted');
 await peer('end',{id});
});

test('Authenticated HTTP clients select a person, both tablets ring, only one receives signaling',async t=>{
 const {api}=await setup();
 const server=createBackend({deviceHashes:group.map(m=>m.owner),apiKey:'',calls:api});
 await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
 t.after(()=>new Promise(resolve=>server.close(resolve)));
 const request=async(token,action,body={})=>{
   const response=await fetch('http://127.0.0.1:'+server.address().port+'/v1/calls/'+action,{
     method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify(body)});
   return {status:response.status,data:await response.json()};
 };
 const clients=[a,b].map((token,i)=>(action,params={})=>request(token,action,{profile:group[i].profile,...params}));
 const {data:{id}}=await request(phone,'start');
 assert.ok(id);
 // Background Android polls send only the local profile, without a contact.
 const offers=await Promise.all(clients.map(c=>c('poll')));
 for(const [i,r] of offers.entries()){
   assert.equal(r.data.id,id);assert.equal(r.data.state,'ringing');assert.equal(r.data.contact,group[i].profile+'_friend');
 }
 assert.equal((await request(b,'poll',{profile:'first'})).status,403);
 const answers=await Promise.all(clients.map((c,i)=>c('accept',{id,contact:offers[i].data.contact})));
 assert.deepEqual(answers.map(r=>r.status).sort(),[200,409]);
 const winner=answers.findIndex(r=>r.data.accepted);
 assert.ok(winner>=0);
 assert.equal((await request(phone,'signal',{id,kind:'offer',payload:{sdp:'fixture'}})).status,200);
 assert.equal((await clients[winner]('poll',{id})).data.events.length,1);
 assert.deepEqual((await clients[1-winner]('poll',{id})).data,{state:'idle'});
 assert.equal((await request(phone,'end',{id})).data.state,'idle');
});

const limited=[group[0],{...group[1],contacts:{local_friend:'friend'}}];
test('Independent address books: only the confirmed local contact receives the offer, history and push',async()=>{
 const {first,second,peer,api,sent}=await setup(false,[group[0],{...group[1],contacts:{friend:'friend'}}]);
 const altKey='e'.repeat(64),altPhone=hash(a)+'.'+altKey;
 await first('configure',{contact:'first_other',incoming:true,outgoing:true});
 const {invite}=await first('invite',{contact:'first_other'});
 await api('claim',{invite,secret:altKey},altPhone,false);
 await first('registerPush',{token:'a'.repeat(32)});
 await second('registerPush',{token:'y'.repeat(32)});
 const {id}=await api('start',{},altPhone,false);await tick();
 assert.deepEqual(sent.map(row=>row[0][0]),['a']);
 assert.deepEqual(await second('poll',{id}),{state:'idle'});
 assert.deepEqual((await second('history')).history,[]);
 assert.deepEqual((await second('status')).contacts.map(c=>c.contact),['second_friend']);
 await assert.rejects(second('accept',{id,contact:'second_other'}),{status:403});
 await api('end',{id},altPhone,false);
 const k=await peer('start');await second('accept',{id:k.id});await peer('end',{id:k.id});
 const rows=(await second('history')).history;
 assert.equal(rows.length,1);assert.equal(rows[0].handledHere,true);
 assert.equal(rows[0].missedMailOwner,false);
 assert.equal((await first('history')).history.at(-1).handledHere,false);
 assert.equal((await peer('history')).history.at(-1).handledHere,undefined);
});
test('Nonidentical local IDs translate in both directions. Invalid or ambiguous configuration fails closed',()=>{
 const routes=callProfiles([limited]);
 const result=routes.route(true,hash(b),{contact:'second_local_friend',profile:'second'},'accept');
 assert.equal(result.body.contact,'first_friend');assert.equal(result.local('first_friend'),'second_local_friend');
 assert.throws(()=>result.local('first_other'),{status:403});
 assert.throws(()=>routes.route(true,hash(b),{contact:'second_friend',profile:'second'},'poll'),{status:403});
 assert.deepEqual(routes.targets(hash(a),'first_friend',{patientDevices:{[hash(b)]:'t'}}),[{token:'t',contact:'second_local_friend'}]);
 for(const contacts of [{},null,[],{a:'b',c:'b'},{a:1},{'bad key':'x'},{x:'y'.repeat(160)}]){
   assert.throws(()=>callProfiles([[group[0],{...group[1],contacts}]]));
 }
});
test('After restart, accepted calls are marked interrupted without a fabricated end timestamp',async()=>{
 const {first,peer,store}=await setup();
 const {id}=await peer('start');await first('accept',{id});
 const restarted=createCalls({groups:[group],store});
 const h=(await restarted('history',{profile:'first'},a,true)).history[0];
 assert.equal(h.interrupted,true);assert.equal(h.endedAt,undefined);assert.equal(h.handledHere,true);
});

test('Different contact IDs retain the original phone pair across two incoming and one outgoing call',async()=>{
 const {peer,second,first,sent,api}=await setup(false,limited,'local_friend');
 const status=await second('configure',{incoming:true,outgoing:true});
 assert.equal(status.managedByProfile,true);
 for(const picked of [second,first]){
  sent.length=0;
  const {id}=await peer('start');await tick();
  assert.deepEqual(sent.map(r=>r[3]),['first_friend','second_local_friend']);
  const waiting=await api('poll',{profile:'second'},b,true);
  assert.equal(waiting.contact,'second_local_friend');assert.equal(waiting.id,id);
  const other=picked===first?second:first;
  await picked('accept',{id});
  await assert.rejects(other('accept',{id}),{status:409});
  await picked('signal',{id,kind:'answer',payload:{sdp:'synthetic'}});
  assert.equal((await peer('poll',{id})).events.length,1);
  await peer('end',{id});
 }
 const {id}=await second('start');
 await peer('accept',{id});
 assert.deepEqual(await first('poll',{id}),{state:'idle'});
 await second('end',{id});
 const history=(await api('history',{profile:'second'},b,true)).history;
 assert.equal(history.length,3);
 assert.equal(new Set(history.map(h=>h.id)).size,3);
 assert.ok(history.every(h=>h.contact==='second_local_friend'&&h.missedMailOwner===false));
 assert.ok((await first('history')).history.every(h=>h.contact==='first_friend'));
 assert.equal((await peer('history')).history.length,3);
});

test('An uncommitted answer frees the second tablet only after a successful history read',async()=>{
 const {first,second,peer,store,sent}=await setup();
 const {id}=await peer('start');
 const {put,get}=store;
 store.put=async()=>{throw Error('offline write')};
 await assert.rejects(first('accept',{id}),/offline write/);
 store.put=put;
 store.get=async()=>{throw Error('offline read')};
 await assert.rejects(second('accept',{id}),/offline read/);
 store.get=get;
 assert.equal((await second('poll',{id})).state,'ringing');
 assert.deepEqual(await second('accept',{id}),{accepted:true});
 await assert.rejects(first('end',{id}),{status:409});
 await tick();
 assert.deepEqual(sent.map(([token,,event])=>token[0]+event),['aring','bring','aend']);
 assert.equal((await peer('poll',{id})).state,'accepted');
 await second('end',{id});
 assert.equal((await second('history')).history[0].handledHere,true);
});
for(const fault of ['lost write acknowledgement','report snapshot'])test('Retry after '+fault+' keeps the winner and original timestamp',async()=>{
 let time=100000;
 const {first,second,peer,store,sent}=await setup(false,group,'friend',()=>time);
 const {id}=await peer('start');
 const target=fault==='report snapshot'?store.reports:store;
 const put=target.put;
 target.put=async(...args)=>{
   if(target===store)await put(...args);
   throw Error('simulated outage');
 };
 await assert.rejects(second('accept',{id}),/simulated outage/);
 target.put=put;
 time+=2500;
 await assert.rejects(first('accept',{id}),{status:409});
 await assert.rejects(first('end',{id}),{status:409});
 assert.deepEqual(await first('poll',{id}),{state:'idle'});
 assert.deepEqual(await second('accept',{id}),{accepted:true});
 assert.deepEqual(await second('accept',{id}),{accepted:true});
 assert.equal((await second('history')).history[0].acceptedAt,100000);
 assert.equal((await store.reports.get(hash(a),id)).call.acceptedAt,100000);
 await tick();
 assert.deepEqual(sent.map(([token,,event])=>token[0]+event),['aring','bring','aend']);
 await peer('end',{id});
});
test('Phone hang-up after a committed answer cannot create a missed call on snapshot failure',async()=>{
 const {second,peer,store}=await setup();
 const {id}=await peer('start');
 const put=store.reports.put;
 store.reports.put=async()=>{throw Error('temporary outage')};
 await assert.rejects(second('accept',{id}),/temporary outage/);
 store.reports.put=put;
 await peer('end',{id});
 const history=(await second('history')).history;
 assert.equal(history.length,1);
 assert.equal(history[0].outcome,'ended');
 assert.equal(history[0].handledHere,true);
});

test('Single-use private gallery exchange needs an open receiver and never creates a call or report',async()=>{
  let t=1000;
  const {first,second,peer,store,sent}=await setup(false,group,'friend',()=>t);
  const open={op:'open',publicKey:'x'.repeat(392)};
  const payload='y'.repeat(328062);
  await assert.rejects(peer('photo',{op:'request'}));
  await assert.rejects(peer('photo',open));
  const {session}=await second('photo',open);
  await assert.rejects(first('photo',open));
  await assert.rejects(first('photo',{session,op:'read'}));
  assert.deepEqual(await peer('photo',{op:'request'}),{session,publicKey:open.publicKey});
  assert.deepEqual(await second('photo',{session,op:'read'}),{payload:''});
  await assert.rejects(second('photo',{session,op:'send',payload}));
  await assert.rejects(peer('photo',{session,op:'send',payload:payload+'='.repeat(2200)}));
  await assert.rejects(peer('photo',{session:'old',op:'send',payload}));
  for(let i=0;i<2;i++)assert.deepEqual(await peer('photo',{session,op:'send',payload}),{sent:true});
  await assert.rejects(peer('photo',{session,op:'send',payload:'z'.repeat(500)}));
  await assert.rejects(peer('photo',{session,op:'read'}));
  assert.equal((await second('photo',{session,op:'read'})).payload,payload);
  await second('photo',{session,op:'close'});
  await assert.rejects(second('photo',{session,op:'read'}));
  assert.equal(sent.length,0);
  assert.ok(!JSON.stringify(await store.get(hash(a))).includes(payload));
  const next=await first('photo',open);
  t+=120001;
  await assert.rejects(peer('photo',{session:next.session,op:'send',payload}));
  const fresh=await first('photo',open);
  await first('configure',{incoming:false,outgoing:true});
  await assert.rejects(peer('photo',{session:fresh.session,op:'send',payload}));
  await first('configure',{incoming:true,outgoing:true});
  await assert.rejects(first('photo',{session:fresh.session,op:'read'}));
  const rev=await second('photo',open);
  await first('revoke');
  await assert.rejects(peer('photo',{session:rev.session,op:'send',payload}));
  await assert.rejects(second('photo',{session:rev.session,op:'read'}));
});

test('Photo wire limit is confined to the exchange and ciphertext is private to the receiver',async t=>{
 const {api}=await setup();
 const server=createBackend({deviceHashes:group.map(m=>m.owner),apiKey:'',calls:api});
 await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
 t.after(()=>new Promise(resolve=>server.close(resolve)));
 const request=async(token,body,path='photo')=>{
   const response=await fetch('http://127.0.0.1:'+server.address().port+'/v1/calls/'+path,{
     method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify(body)})
     .catch(e=>{throw new Error('test transfer '+path+' '+body.op+' bytes='+JSON.stringify(body).length,{cause:e})});
   return {status:response.status,data:await response.json()};
 };
 const recipient={profile:'second',contact:'second_friend'};
 const first={profile:'first',contact:'first_friend'};
 const publicKey='x'.repeat(392);
 const {status,data:{session}}=await request(b,{...recipient,op:'open',publicKey});
 assert.equal(status,200);
 assert.equal((await request(phone,{op:'request'})).data.session,session);
 const payload=Buffer.alloc(240*1024+284,255).toString('base64url');
 const packet={op:'send',session,payload};
 assert.equal((await request(phone,packet,'signal')).status,413);
 assert.equal((await request(phone,{...packet,payload:'x'.repeat(331001)})).status,413);
 assert.equal((await request(phone,packet)).status,200);
 const read={op:'read',session};
 for(const [token,body] of [[a,first],[phone,{}],[b,first],[a,recipient]]){
   const denied=await request(token,{...body,...read});
   assert.ok(denied.status>=400);
   assert.ok(!JSON.stringify(denied.data).includes(payload));
 }
 assert.equal((await request(b,{...recipient,...read})).data.payload,payload);
 assert.equal((await request(b,{...recipient,op:'close',session})).status,200);
 assert.equal((await request(b,{...recipient,...read})).status,404);
});

async function secondPhone(now=Date.now){
  let approved=true;
  const f=await setup(false,group,'friend',now,()=>approved);
  const confirmation=(await f.peer('status')).confirmation;
  const manage=(op,fields={})=>f.first('peerDevices',{op,confirmation,...fields});
  const secret='d'.repeat(64),extra=(action,body={})=>f.api(action,body,hash(a)+'.'+secret,false);
  const {invite}=await manage('invite',{name:'Second'});
  await extra('claim',{invite,secret});
  await assert.rejects(extra('claim',{invite,secret}),{status:410});
  await extra('registerPush',{token:'q'.repeat(32)});
  const devices=(await manage('list')).devices;
  assert.equal(devices.length,2);
  assert.deepEqual(Object.keys(devices[1]).sort(),['id','name']);
  return {...f,extra,manage,deviceId:devices[1].id,withdraw:()=>{approved=false}};
}

for(const index of [0,1])test('Two independent phones on one contact, first answer wins '+index,async()=>{
  const {first,peer,extra,sent,second}=await secondPhone();
  const winner=index?extra:peer,other=index?peer:extra;
  const {id}=await first('start');
  await tick();
  assert.deepEqual(sent.map(([t,,event])=>t[0]+event),['pring','qring']);
  const pair=await Promise.allSettled([winner('accept',{id}),other('accept',{id})]);
  assert.equal(pair[0].value.accepted,true);
  assert.equal(pair[1].reason.status,409);
  await tick();
  assert.deepEqual(sent.map(([t,,event])=>t[0]+event),['pring','qring',index?'pend':'qend']);
  assert.equal((await winner('accept',{id})).accepted,true);
  await first('signal',{id,kind:'offer',payload:{sdp:'synthetic'}});
  assert.equal((await winner('poll',{id})).events.length,1);
  assert.deepEqual(await other('poll',{id}),{state:'idle'});
  for(const action of ['end','signal','language','consent','selection'])await assert.rejects(other(action,{id}),{status:409});
  await winner('end',{id});
  const next=await extra('start');
  await tick();
  assert.deepEqual(sent.filter(row=>row[1]===next.id&&row[2]==='ring').map(row=>row[0][0]),['a','b']);
  assert.deepEqual(await peer('poll',{id:next.id}),{state:'idle'});
  await second('accept',{id:next.id});
  await assert.rejects(peer('end',{id:next.id}),{status:409});
  await extra('end',{id:next.id});
  assert.equal((await peer('history')).history.length,2);
  assert.equal((await extra('history')).history.length,2);
});

test('Device operations cannot silently replace a relationship or grant themselves access',async()=>{
  const old=await setup();
  const request={op:'invite',name:'Additional',confirmation:(await old.peer('status')).confirmation};
  await assert.rejects(old.first('peerDevices',request),{status:403});
  const {peer,first,second,extra,manage,deviceId,withdraw}=await secondPhone();
  await assert.rejects(second('peerDevices',request),{status:403});
  await assert.rejects(peer('peerDevices',request),{status:403});
  await assert.rejects(first('invite'),{status:409});
  await manage('rename',{name:'Renamed',deviceId});
  assert.equal((await manage('list')).devices[1].name,'Renamed');
  await manage('revoke',{deviceId});
  await assert.rejects(extra('status'),{status:401});
  assert.equal((await peer('status')).approved,true);
  await assert.rejects(manage('revoke',{deviceId:'original'}),{status:409});
  withdraw();
  await assert.rejects(manage('list'),{status:403});
});

for(const index of [0,1])test('A busy phone must not throttle the other phone answering '+index,async()=>{
  let time=100000;
  const {first,peer,extra,manage,deviceId}=await secondPhone(()=>time);
  const [busy,other]=index?[peer,extra]:[extra,peer];
  time+=60001; // fresh counters for both phones
  for(let i=0;i<180;i++)await busy('poll');
  await assert.rejects(busy('poll'),{status:429});
  const {id}=await first('start');
  assert.equal((await other('poll')).id,id);
  assert.equal((await other('accept',{id})).accepted,true);
  await other('signal',{id,kind:'answer',payload:{sdp:'fixture'}});
  assert.equal((await first('poll',{id})).events.length,1);
  await first('end',{id});
  time+=60001;
  assert.equal((await busy('poll')).state,'idle');
  await manage('revoke',{deviceId});
  await assert.rejects(extra('poll'),{status:401});
  assert.equal((await peer('status')).approved,true);
});

test('Rotating unknown phone credentials cannot multiply the anonymous request budget',async()=>{
  const {api,peer}=await setup(false,group,'friend',()=>100000);
  for(let i=0;i<179;i++)
    await assert.rejects(api('poll',{},hash(a)+'.'+hash('unpaired'+i),false),{status:401});
  await assert.rejects(api('poll',{},hash(a)+'.'+hash('overflow'),false),{status:429});
  assert.equal((await peer('status')).approved,true);
});

test('Retiring the original phone keeps the other device and relationship',async()=>{
  const {first,extra,peer,sent,manage}=await secondPhone();
  await manage('revoke',{deviceId:'original'});
  await assert.rejects(peer('poll'),{status:401});
  const {id}=await first('start');await tick();
  assert.deepEqual(sent.map(row=>row[0][0]),['q']);
  await extra('accept',{id});
  await first('end',{id});
  assert.equal((await extra('history')).history.length,1);
});

test('Membership over twelve uses per-device authorization, not a tablet count',()=>{
  const devices=Array.from({length:25},(_,i)=>({owner:hash('fixture'+i),profile:'p'+i}));
  const routes=callProfiles([devices]);
  const patientDevices=Object.fromEntries(devices.map(({owner},i)=>[owner,'address'+i]));
  assert.equal(routes.targets(devices[0].owner,'p0_friend',{patientDevices}).length,25);
  assert.throws(()=>callProfiles([[...devices,devices[0]]]));
});

test('1100 legacy admin invitation enrolls just one additional phone, survives restart and preserves both routes',async()=>{
 const {store,first}=await setup();
 const owner=hash(a),contact='first_friend',from=Date.now();
 const grant={owner,contact,relationship:hash(phone),grant:hash('synthetic permit'),from,until:from+36*3600000};
 let time=from;
 const sent=[];
 assert.throws(()=>createCalls({groups:[],store,enrollments:[grant]}),/Invalid phone enrollment policy/);
 const boot=(row=grant)=>createCalls({groups:[group],store,enrollments:JSON.stringify(row?[row]:[]),
   now:()=>time,push:async(token,id,event)=>{sent.push(token[0]+event);return {sent:true}}});
 const admin=(api,op,t=a)=>api(op,t===a?{profile:'first',contact}:{profile:'second',contact:'second_friend'},t,true);
 const next='e'.repeat(64),extra=owner+'.'+next;
 await assert.rejects(first('invite'),{status:409});
 await assert.rejects(admin(boot(),'invite',b),{status:403});
 await assert.rejects(admin(boot({...grant,relationship:hash('different')}),'invite'),{status:409});
 await assert.rejects(admin(boot({...grant,from:from+1}),'invite'),{status:409});
 const {invite,expiresIn}=await admin(boot(),'invite');
 assert.equal(expiresIn,86400);
 const claim=api=>api('claim',{invite,secret:next},extra,false);
 await assert.rejects(admin(boot(),'invite'),{status:409});
 await assert.rejects(claim(boot(null)),{status:403});
 await assert.rejects(claim(boot({...grant,grant:hash('different')})),{status:403});
 assert.equal((await claim(boot())).approved,true);
 await assert.rejects(claim(boot()),{status:410});
 await assert.rejects(admin(boot(),'invite'),{status:409});
 const api=boot(null);
 const phones=[phone,extra].map(t=>(op,p={})=>api(op,p,t,false));
 for(const client of phones)assert.equal((await client('status')).approved,true);
 await phones[1]('registerPush',{token:'q'.repeat(32)});
 const {id}=await admin(api,'start',b);
 await tick();assert.deepEqual(sent,['pring','qring']);
 const race=await Promise.allSettled(phones.map(f=>f('accept',{id})));
 assert.deepEqual(race.map(r=>r.value?.accepted||r.reason.status),[true,409]);
 await tick();assert.deepEqual(sent,['pring','qring','qend']);
 await assert.rejects(phones[1]('end',{id}),{status:409});
 await phones[0]('end',{id});await tick();sent.length=0;
 const back=await phones[1]('start');await tick();
 assert.deepEqual(sent,['aring','bring']);
 await api('accept',{profile:'first',contact,id:back.id},a,true);
 await tick();assert.deepEqual(sent,['aring','bring','bend']);
 await phones[1]('end',{id:back.id});
 for(const client of phones)assert.equal((await client('history')).history.length,2);
 // A full explicit revoke must still allow later enrollment as a new relationship.
 const confirmation=(await phones[0]('status')).confirmation;
 await api('revoke',{profile:'first',contact,confirmation},a,true);
 for(const client of phones)await assert.rejects(client('status'),{status:401});
 assert.ok((await admin(createCalls({groups:[],store}),'invite')).invite);
});
test('Legacy replacement issued before grouping cannot displace the confirmed phone',async()=>{
 const {store}=await setup();
 const data={profile:'first',contact:'first_friend'};
 const old=createCalls({groups:[],store});
 const {invite}=await old('invite',data,a,true);
 const grouped=createCalls({groups:[group],store});
 const secret='f'.repeat(64);
 await assert.rejects(grouped('claim',{invite,secret},hash(a)+'.'+secret,false),{status:409});
 assert.equal((await grouped('status',{},phone,false)).approved,true);
 assert.throws(()=>createCalls({enrollments:'malformed',store}),/^Error: Invalid phone enrollment policy$/);
});
