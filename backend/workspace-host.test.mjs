import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createCipheriv,createDecipheriv,sign,generateKeyPairSync,randomBytes,randomUUID} from 'node:crypto';
import {mkdtempSync,readFileSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {openWorkspaceHost} from './workspace-host.mjs';
import {workspaceDb} from './workspace-db.mjs';
import {fingerprint} from './workspace-link.mjs';

async function fixture(t){
  let time=1000;
  const dir=mkdtempSync(join(tmpdir(),'rehab-test-')),path=join(dir,'unit.db');
  const key=randomBytes(32),sent=[],owner=randomUUID(),staff=randomUUID(),patient=randomUUID();
  const {publicKey,privateKey}=generateKeyPairSync('ed25519');
  const options={path,key,issuer:publicKey,now:()=>time,
    push:async(target,id,event)=>{sent.push(event);return {sent:true}},alarm:()=>{},ice:()=>({})};
  let host=openWorkspaceHost(options);
  t.after(()=>{host.close();rmSync(dir,{recursive:true,force:true})});
  const args=['facility','room','admin'];
  await host.access.provision('p','c',['caregiver']);
  await host.desk.provision(...args);
  await host.desk.authorizePlacement('facility','room','p','c',5000);
  await host.desk.place(...args,'p','bed');
  await host.desk.schedule(...args,'e',{from:0,until:500000});
  await host.desk.assign(...args,'e','station');
  const approve=(token,device,principal,role,extra={})=>host.approve(fingerprint(token),{
    principal,device,revoked:false,expiresAt:200000000,adminUntil:100000000,
    scopes:role?[{key:'one',role,profile:'p',approved:true,localProfile:'local',org:'facility',ward:'room'}]:[],...extra});
  await approve(owner,'controller','c','caregiver');
  await approve(staff,'station','e','employee');
  await approve(patient,'tablet','u',null,{joinUntil:120000000,localProfile:'local',joinProfile:'p'});
  const request=(token,action,b={})=>host.request(action,{scope:'one',localProfile:'local',...b},token);
  const {code}=await request(owner,'issueLink',{name:'Synthetic tablet'});
  const restart=async()=>{await host.pulse('facility','room');host.close();host=openWorkspaceHost(options);await host.start()};
  return {request,approve,privateKey,patient,staff,owner,code,restart,sent,path,key,host:()=>host,advance:ms=>time+=ms};
}
test('independent device authorization, QR replay after lost reply, wrong profile, expiry and admin scope',async t=>{
  const {request,approve,owner,code,patient,staff,restart,advance}=await fixture(t);
  const other=randomUUID();
  await approve(other,'tablet2','u2',null,{joinUntil:120000000,localProfile:'local',joinProfile:'another'});
  assert.equal((await request(patient,'profiles')).joinable,true);
  await assert.rejects(request(other,'joinLink',{code}));
  await assert.rejects(request(patient,'joinLink',{code,localProfile:'other'}));
  await assert.rejects(request(patient,'joinLink',{code,expectedRole:'therapist'}));
  await assert.rejects(request(staff,'issueLink',{name:'x'}));
  assert.equal((await request(owner,'selectLocal')).target,'local');
  assert.equal((await request(patient,'joinLink',{code})).joined,true);
  await restart();
  await request(patient,'joinLink',{code});
  await assert.rejects(request(other,'joinLink',{code}));
  assert.equal((await request(owner,'devices')).devices.length,1);
  await request(owner,'revoke',{id:'tablet'});
  await assert.rejects(request(patient,'joinLink',{code}));
  assert.deepEqual((await request(patient,'profiles')).choices,[]);
  advance(86400001);
  await assert.rejects(request(patient,'joinLink',{code}));
});
test('cold ward, real host restart, prior cursor, queued work, offline push and no plain storage',async t=>{
  const {request,code,patient,staff,restart,advance,host,sent,path}=await fixture(t);
  await request(staff,'subscribe',{push:randomUUID()});
  await request(patient,'joinLink',{code});
  const {scope}= (await request(patient,'profiles')).choices[0];
  const send=(op,b={})=>request(patient,op,{scope,id:'job',...b});
  advance(35000);
  await send('request');
  await restart();
  assert.deepEqual(sent,['ward_refresh']);
  assert.equal((await request(staff,'dashboard')).requests[0].id,'job');
  await request(staff,'respond',{id:'job',op:'accept',generation:0});
  await send('signal',{generation:1,kind:'offer',payload:{sdp:'synthetic-marker'}});
  const poll=after=>request(staff,'poll',{id:'job',generation:1,after});
  const prior=(await poll(0)).events[0].seq;
  await restart();
  assert.deepEqual(sent,['ward_refresh','ward_clear']);
  const resume=await send('poll',{generation:1,after:prior});
  assert.equal(resume.events[0].kind,'restart');
  assert.ok(resume.events[0].seq>prior);
  await send('signal',{generation:1,kind:'offer',payload:{generation:2}});
  assert.equal((await poll(prior)).events[0].payload.generation,2);
  assert.throws(()=>workspaceDb(path,randomBytes(32)));
  for(const marker of [staff,patient,code,'Synthetic tablet','synthetic-marker','facility'])
    assert.equal(readFileSync(path).includes(marker),false);
  await host().revoke(fingerprint(staff));
  await assert.rejects(poll(0));
});
test('failed write rolls back and an old state without delivery or cursor fields reopens',async t=>{
  const {path,key}=await fixture(t);
  const db=workspaceDb(path,key);
  try{
    await assert.rejects(db.tx(s=>{delete s.wards;throw Error('interrupted')}));
    assert.equal(await db.tx(s=>s.wards['facility/room'].admin),'admin');
  }finally{db.close()}
});

test('role-limited proposals survive restart, are voluntary and disclose no other patients',async t=>{
  const {request,approve,host,patient,privateKey,restart,code,advance}=await fixture(t);
  const c=randomUUID(),therapist=randomUUID();
  await host().access.grantRoles('p','c','teacher',['therapist']);
  await host().access.grantRoles('p','c','visitor',['contact']);
  await approve(c,'mobile','visitor','contact');
  await approve(therapist,'office','teacher','therapist');
  await request(patient,'joinLink',{code});
  const {scope}=(await request(patient,'profiles')).choices[0];
  await assert.rejects(request(therapist,'propose',{id:'offer'}));
  const packet=JSON.stringify({patient:'p',generation:1,plan:'PRO',start:500,end:1500,revision:1,kind:'term',features:['lesson']});
  await host().access.applyGrant('p',packet,sign(null,Buffer.from('NovaRehab/entitlement/v1\n'+packet),privateKey).toString('base64url'));
  await request(therapist,'propose',{id:'offer'});
  await request(c,'propose',{id:'other',kind:'lesson'});
  assert.equal((await request(c,'propose',{id:'duplicate'})).duplicate,true);
  await restart();
  assert.equal((await request(patient,'inbox',{scope})).offers.length,2);
  await assert.rejects(request(patient,'inbox',{scope,localProfile:'different'}));
  const reply={scope,id:'offer',answer:'declined'};
  await request(patient,'reply',reply);
  await request(patient,'reply',reply);
  await assert.rejects(request(patient,'reply',{...reply,answer:'accepted'}));
  assert.deepEqual((await request(c,'inbox')).offers,[{id:'other',kind:'callback',answer:'pending'}]);
  assert.equal((await request(therapist,'inbox')).offers[0].answer,'declined');
  advance(501);
  await assert.rejects(request(therapist,'inbox'));
  await host().access.grantRoles('p','c','visitor',[]);
  assert.equal((await request(patient,'inbox',{scope})).offers.length,0);
});

test('DEV05 two independently enrolled tablets and two phones converge on one voluntary decision',async t=>{
  const {request,approve,patient,code,restart,owner,host}=await fixture(t);
  const two=randomUUID(),mobile=randomUUID(),remote=randomUUID();
  await request(patient,'joinLink',{code});
  const extra=await request(owner,'issueLink',{name:'Tablet 2'});
  await approve(two,'tablet2','u2',null,{joinUntil:120000000,localProfile:'different',joinProfile:'p'});
  await request(two,'joinLink',{localProfile:'different',code:extra.code});
  await host().access.grantRoles('p','c','visitor',['contact']);
  await approve(mobile,'mobile','visitor','contact');
  await approve(remote,'remote','visitor','contact');
  const bound=async(token,localProfile)=>({localProfile,scope:(await request(token,'profiles',{localProfile})).choices[0].scope});
  const x=await bound(patient,'local'),y=await bound(two,'different');
  assert.notEqual(x.scope,y.scope);
  for(const phone of [mobile,remote]){
    await assert.rejects(request(phone,'devices'));
    await assert.rejects(request(phone,'selectLocal'));
    await assert.rejects(request(phone,'request',{id:'notAllowed'}));
    await assert.rejects(host().access.changes('p',{id:'tablet',token:phone}));
  }
  // Exercise the data service separately from workspace invitations. No HTTP
  // grant is implied by ringing membership. Test-only reviewed synthetic data.
  const key=randomBytes(32),a={id:'tablet',token:patient},b={id:'tablet2',token:two};
  const seal=(kind,expected=0)=>{
    const eventId=randomUUID(),id='demo',iv=randomBytes(12);
    const cipher=createCipheriv('aes-256-gcm',key,iv);
    cipher.setAAD(Buffer.from(JSON.stringify(['p',kind,id,eventId,expected,false])));
    const bytes=Buffer.concat([cipher.update('synthetic-'+kind),cipher.final(),cipher.getAuthTag()]);
    return {kind,id,eventId,expected,value:{v:1,nonce:iv.toString('base64url'),ciphertext:bytes.toString('base64url')}};
  };
  const decode=r=>{
    const packet=Buffer.from(r.value.ciphertext,'base64url');
    const d=createDecipheriv('aes-256-gcm',key,Buffer.from(r.value.nonce,'base64url'));
    d.setAAD(Buffer.from(JSON.stringify(['p',r.kind,r.id,r.eventId,r.expected,r.deleted])));
    d.setAuthTag(packet.subarray(-16));
    return Buffer.concat([d.update(packet.subarray(0,-16)),d.final()]).toString();
  };
  const kinds=['layout','contentManifest','imageChunk','speechChunk','translation','contact',
    'callHistory','profile','learning','statistics','progress','aiMemory','proposal','favorite',
    'reporting','language','reportLocale','plan','lessonReset'];
  const events=kinds.map(k=>seal(k));
  for(const [i,event] of events.entries())await host().access.sync('p',i%2?a:b,event);
  await restart();
  assert.equal((await host().access.sync('p',a,events[9])).repeated,true);
  for(const device of [a,b]){
    let cursor=0,received=[];
    while(true){
      const page=await host().access.changes('p',device,cursor,5);
      received.push(...page.records.map(decode));
      assert.ok(page.next>cursor);cursor=page.next;
      if(!page.more)break;
    }
    assert.deepEqual(received,kinds.map(k=>'synthetic-'+k));
  }
  const writes=await Promise.allSettled([a,b].map(device=>host().access.sync('p',device,seal('language',1))));
  assert.equal(writes.filter(x=>x.status==='fulfilled').length,1);
  assert.equal((await host().access.changes('p',b,19)).records.length,1);
  for(const phone of [mobile,remote])await assert.rejects(host().access.sync('p',{id:'tablet',token:phone},seal('profile',1)));
  await request(mobile,'propose',{id:'call1'});
  assert.equal((await request(remote,'inbox')).offers[0].id,'call1');
  await restart();
  for(const [token,b] of [[patient,x],[two,y]])assert.equal((await request(token,'inbox',b)).offers.length,1);
  const replies=await Promise.allSettled([request(patient,'reply',{...x,id:'call1',answer:'accepted'}),
    request(two,'reply',{...y,id:'call1',answer:'declined'})]);
  assert.equal(replies.filter(x=>x.status==='fulfilled').length,1);
  const final=replies.find(x=>x.status==='fulfilled').value.answer;
  for(const phone of [mobile,remote])assert.equal((await request(phone,'inbox')).offers[0].answer,final);
  await host().revoke(fingerprint(mobile));
  await assert.rejects(request(mobile,'inbox'));
  await request(remote,'propose',{id:'call2'});
  await request(owner,'revoke',{id:'tablet'});
  await assert.rejects(request(patient,'inbox',x));
  await assert.rejects(host().access.changes('p',a));
  assert.equal((await host().access.changes('p',b)).records.length,kinds.length);
  assert.equal((await request(two,'inbox',y)).offers[0].id,'call2');
});
test('legacy enrollment and call contract survive an upgrade and failed changes',async t=>{
  const {owner,host,request,restart,approve,staff}=await fixture(t);
  const invitation=await request(owner,'invite',{name:'Existing device'});
  const old=await host().access.enroll('p',invitation.code);
  await host().access.grantRoles('p','c','legacy',['patient']);
  await approve(old.token,old.id,'legacy','patient');
  await restart();
  await request(staff,'dashboard');
  const legacy=(op,b)=>host().request(op,{scope:'one',...b},old.token);
  // Old requests already supplied localProfile on menu only.
  assert.equal((await legacy('menu',{localProfile:'local'})).localMatch,true);
  await assert.rejects(legacy('request',{id:'blocked'}));
  await approve(old.token,old.id,'legacy','patient',{legacySingle:true});
  await assert.rejects(legacy('request',{id:'different',localProfile:'different'}));
  await legacy('request',{id:'prior'});
  await request(staff,'respond',{id:'prior',op:'accept',generation:0});
  await restart();
  assert.equal((await legacy('status',{id:'prior'})).state,'active');
  await legacy('end',{id:'prior',generation:1});
  await assert.rejects(legacy('rename',{id:old.id,name:'replacement'}));
  await assert.rejects(host().access.enroll('p',invitation.code));
  assert.deepEqual((await request(owner,'devices')).devices,[{id:old.id,name:'Existing device'}]);
});

test('resume an unacknowledged ward request only on its origin and never prolong it by browsing',async t=>{
  const {request,code,patient,staff,restart,advance,approve,owner}=await fixture(t);
  await request(patient,'joinLink',{code});
  const scope=(await request(patient,'profiles')).choices[0].scope;
  const second=randomUUID(),another=await request(owner,'issueLink',{name:'Second'});
  await approve(second,'second','other',null,{joinUntil:120000000,localProfile:'different',joinProfile:'p'});
  await request(second,'joinLink',{localProfile:'different',code:another.code});
  const other=(await request(second,'profiles',{localProfile:'different'})).choices[0].scope;
  const first=(op,b={})=>request(patient,op,{scope,...b});
  const job={id:'lostReply',symbol:'food'};
  await first('request',job);
  await restart();
  assert.equal((await first('request',job)).duplicate,true);
  assert.deepEqual((await first('menu')).pending,{...job,generation:0});
  assert.equal((await first('menu',{localProfile:'different'})).pending,undefined);
  assert.equal((await request(second,'menu',{scope:other,localProfile:'different'})).pending,undefined);
  assert.equal((await request(staff,'dashboard')).requests.length,1);
  await request(staff,'respond',{id:job.id,op:'accept',generation:0});
  await restart();
  assert.deepEqual((await first('menu')).pending,{...job,generation:1});
  await first('end',{id:job.id,generation:1});
  assert.equal((await first('menu')).pending,undefined);
  await first('request',{id:'video'});
  advance(59000);
  assert.deepEqual((await first('menu')).pending,{id:'video',symbol:null,generation:0});
  advance(1001);
  assert.equal((await first('menu')).pending,undefined);
});

test('role QR requires independent authorization, does not create tablet rights or infer a new person',async t=>{
  const {request,approve,host,owner,patient,code,restart}=await fixture(t);
  await request(patient,'joinLink',{code});
  const scopes=[];
  for(const [role,id,who] of [['caregiver','control','relative'],['contact','mobile','guest'],
      ['contact','secondPhone','guest'],['therapist','clinic','teacher']]){
    const token=randomUUID();
    await approve(token,id,who,null,{localProfile:'local',joinProfile:'p',joinRole:role,joinUntil:60000});
    const link=await request(owner,'issueLink',{name:'Synthetic',role});
    assert.equal((await request(token,'profiles')).joinRole,role);
    await assert.rejects(request(token,'joinLink',{code}));
    if(id!=='secondPhone'){
      await assert.rejects(request(token,'joinLink',link));
      await host().access.grantRoles('p','c',who,[role]);
    }
    await request(token,'joinLink',{...link,role:'patient'});
    const {scope}= (await request(token,'profiles')).choices[0];
    assert.equal((await request(token,'menu',{scope})).role,role);
    await assert.rejects(host().access.changes('p',{id,token}));
    scopes.push({token,scope});
  }
  await restart();
  const [guardian,x,y,teacher]=scopes;
  await request(x.token,'propose',{scope:x.scope,id:'one'});
  assert.equal((await request(y.token,'inbox',{scope:y.scope})).offers.length,1);
  await assert.rejects(request(teacher.token,'propose',{scope:teacher.scope,id:'two'}));
  assert.equal((await request(guardian.token,'devices',{scope:guardian.scope})).devices.length,1);
  await host().revoke(fingerprint(x.token));
  await assert.rejects(request(x.token,'inbox',{scope:x.scope}));
  assert.equal((await request(y.token,'inbox',{scope:y.scope})).offers.length,1);
  await assert.rejects(request(owner,'issueLink',{name:'Escalation',role:'administrator'}));
});

test('one issuer can retire only its own QR grant without losing the second phone or the person',async t=>{
  const {request,approve,owner,host,restart}=await fixture(t);
  await host().access.grantRoles('p','c','guest',['contact']);
  const phones=[];
  for(const name of ['phoneA','phoneB']){
    const token=randomUUID();
    await approve(token,name,'guest',null,{localProfile:'local',joinProfile:'p',joinRole:'contact',joinUntil:60000});
    const link=await request(owner,'issueLink',{name,role:'contact'});
    await request(token,'joinLink',link);
    phones.push({token,link,scope:(await request(token,'profiles')).choices[0].scope});
  }
  const [a,b]=phones;
  const {devices}=await request(owner,'devices');
  assert.equal(devices.length,2);
  const {id}=devices.find(d=>d.name==='phoneA');
  assert.match(id,/^linked:/);
  const other=randomUUID();
  await host().access.grantRoles('p','c','other',['caregiver']);
  await approve(other,'another','other','caregiver');
  await assert.rejects(request(other,'revoke',{id}));
  await assert.rejects(request(a.token,'rename',{scope:a.scope,id,name:'invalid'}));
  await request(owner,'rename',{id,name:'First'});
  await restart();
  assert.equal((await request(owner,'devices')).devices.find(d=>d.id===id).name,'First');
  await request(owner,'revoke',{id});
  await restart();
  await assert.rejects(request(a.token,'joinLink',a.link));
  await assert.rejects(request(a.token,'menu',{scope:a.scope}));
  assert.equal((await request(b.token,'menu',{scope:b.scope})).role,'contact');
  assert.deepEqual((await request(owner,'devices')).devices.map(d=>d.name),['phoneB']);
});

test('same employee in two wards, two staff stations, independent wake and one atomic claim',async t=>{
  const {host,approve,request,patient,owner,staff,code,restart}=await fixture(t);
  const admin=randomUUID(),station=randomUUID(),a=['facility','room','admin'],b=['facility','other','admin'];
  await approve(admin,'chief','admin','administrator');
  await assert.rejects(request(owner,'issueLink',{role:'employee',name:'test'}));
  const link=await request(admin,'issueLink',{role:'employee',name:'station2'});
  await approve(station,'station2','nurse',null,{joinRole:'employee',joinOrg:'facility',joinWard:'room',joinUntil:5000,localProfile:'local'});
  await assert.rejects(request(station,'joinLink',link));
  await host().desk.schedule(...a,'nurse',{from:0,until:500000});
  await host().desk.assign(...a,'nurse','station2');
  await request(station,'joinLink',link);
  const scope=(await request(station,'profiles')).choices[0].scope;
  await host().desk.provision(...b);
  await host().desk.schedule(...b,'e',{from:0,until:500000});
  await host().desk.assign(...b,'e','station');
  await host().desk.schedule(...b,'different',{from:0,until:500000});
  await assert.rejects(host().desk.assign(...b,'different','station2'));
  const grant=(key,ward)=>({key,role:'employee',approved:true,org:'facility',ward});
  await approve(staff,'station','e','employee',{scopes:[grant('one','room'),grant('two','other')]});
  const push=randomUUID();
  await request(staff,'subscribe',{push});
  await request(staff,'subscribe',{scope:'two',push});
  await request(station,'subscribe',{scope,push:randomUUID()});
  await request(patient,'joinLink',{code});
  const origin=(await request(patient,'profiles')).choices[0].scope;
  await request(patient,'request',{scope:origin,id:'job'});
  await restart();
  assert.equal((await request(staff,'notice')).waiting,true);
  assert.equal((await request(staff,'notice',{scope:'two'})).waiting,false);
  assert.equal((await request(staff,'dashboard',{scope:'two'})).patients.length,0);
  assert.equal((await request(staff,'dashboard')).requests.length,1);
  assert.equal((await request(station,'dashboard',{scope})).requests.length,1);
  const claim={id:'job',op:'accept',generation:0};
  const result=await Promise.allSettled([request(staff,'respond',claim),request(station,'respond',{...claim,scope})]);
  assert.equal(result.filter(x=>x.status==='fulfilled').length,1);
  assert.equal((await request(admin,'stats')).answered,1);
  assert.equal((await request(station,'notice',{scope})).waiting,false);
  await host().desk.schedule(...a,'nurse',null);
  await assert.rejects(request(station,'dashboard',{scope}));
});
test('module revocation withdraws queued lessons even after restart but never a callback',async t=>{
  const {request,approve,patient,code,privateKey,host,restart}=await fixture(t);
  const a=randomUUID(),b=randomUUID();
  await request(patient,'joinLink',{code});
  const {scope}=(await request(patient,'profiles')).choices[0];
  for(const [role,id,token] of [['therapist','coach',a],['contact','friend',b]]){
    await host().access.grantRoles('p','c',id,[role]);
    await approve(token,id,id,role);
  }
  async function grant(revision,features){
    const packet=JSON.stringify({patient:'p',generation:1,plan:'PRO',kind:'term',start:500,end:19000,revision,features});
    await host().access.applyGrant('p',packet,sign(null,Buffer.from('NovaRehab/entitlement/v1\n'+packet),privateKey).toString('base64url'));
  }
  await grant(1,['lesson']);
  await request(a,'propose',{id:'learn'});
  await request(b,'propose',{id:'ring'});
  await grant(2,[]);
  await restart();
  const view=await request(patient,'menu',{scope});
  for(const f of ['communicate','emergency','ownData'])assert.ok(view.capabilities.includes(f));
  assert.deepEqual((await request(patient,'inbox',{scope})).offers.map(x=>x.id),['ring']);
  await assert.rejects(request(patient,'reply',{scope,id:'learn',answer:'accepted'}));
  await grant(3,['lesson']);
  await assert.rejects(request(patient,'reply',{scope,id:'learn',answer:'accepted'}));
  await request(a,'propose',{id:'new'});
  await request(patient,'reply',{scope,id:'new',answer:'accepted'});
});

test('one contact joins a second authorized person via QR without replacing the first scope',async t=>{
  const {request,approve,owner,host,restart}=await fixture(t);
  const other=randomUUID(),phone=randomUUID();
  await host().access.provision('q','other',['caregiver']);
  await approve(other,'another','other','caregiver',{scopes:[{key:'one',role:'caregiver',profile:'q',approved:true,localProfile:'different'}]});
  await host().access.grantRoles('p','c','guest',['contact']);
  await approve(phone,'mobile','guest','contact');
  await request(phone,'propose',{id:'first'});
  const args={role:'contact',profile:'q',local:'local',target:'local',label:'Second',until:9999};
  const link=await request(other,'issueLink',{name:'Second phone',role:'contact'});
  await assert.rejects(host().prepareAdditional(fingerprint(phone),args));
  await host().access.grantRoles('q','other','guest',['contact']);
  await assert.rejects(request(phone,'joinLink',link));
  await host().prepareAdditional(fingerprint(phone),args);
  assert.equal((await request(phone,'profiles')).choices.length,1);
  assert.equal((await request(phone,'profiles')).joinable,true);
  await assert.rejects(request(phone,'joinLink',{...link,localProfile:'wrong'}));
  await request(phone,'joinLink',link);
  await restart();
  await request(phone,'joinLink',link);
  const {choices}=await request(phone,'profiles');
  assert.equal(choices.length,2);
  const scope=choices.find(g=>g.scope!=='one').scope;
  assert.equal((await request(phone,'inbox',{scope})).offers.length,0);
  await request(phone,'propose',{scope,id:'second'});
  assert.equal((await request(phone,'inbox')).offers[0].id,'first');
  assert.equal((await request(phone,'inbox',{scope})).offers[0].id,'second');
  await request(other,'revoke',{id:(await request(other,'devices')).devices[0].id});
  await assert.rejects(request(phone,'inbox',{scope}));
  assert.equal((await request(phone,'profiles')).choices.length,1);
  assert.equal((await request(owner,'devices')).devices.length,0);
});

test('preapproved replacement is atomic and cannot retire a device during a call',async t=>{
  const {host,request,approve,patient,owner,code,restart}=await fixture(t);
  await request(patient,'joinLink',{code});
  const {scope}=(await request(patient,'profiles')).choices[0];
  const next=randomUUID(),invite=await request(owner,'issueLink',{name:'New'});
  const replaceGrant={hash:fingerprint(patient),key:scope,issuer:fingerprint(owner),version:1,invite:fingerprint(invite.code)};
  await approve(next,'tabletNext','u',null,{localProfile:'local',joinProfile:'p',joinUntil:60000,replaceGrant});
  await host().access.incoming('p','busy','c');
  await assert.rejects(request(next,'joinLink',invite));
  assert.equal((await request(patient,'menu',{scope})).role,'patient');
  await host().access.accept('p','busy',{id:'tablet',token:patient});
  await assert.rejects(request(next,'joinLink',invite));
  await host().access.end('p','busy',{id:'tablet',token:patient});
  await request(next,'joinLink',invite);
  await restart();
  await request(next,'joinLink',invite);
  await assert.rejects(request(patient,'menu',{scope}));
  assert.deepEqual((await request(owner,'devices')).devices.map(d=>d.id),['tabletNext']);
});
