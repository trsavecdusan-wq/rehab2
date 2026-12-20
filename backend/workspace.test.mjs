import {test} from 'node:test';
import {readFileSync} from 'node:fs';
import assert from 'node:assert/strict';
import {createHash,generateKeyPairSync,randomUUID} from 'node:crypto';
import {createBackend} from './server.mjs';
import {wardNotifications} from './ward-notifications.mjs';
import {sessionDirectory} from './workspace-identity.mjs';
import {createWorkspace} from './workspace.mjs';
import {ProfileAccess} from './profile-access.mjs';
import {WardDesk} from './ward-desk.mjs';
import {verifyMedia} from '../tests/ward/rtc-probe.mjs';

async function fixture(t){
  let state={},time=1000;
  const now=()=>time;
  const tx=async fn=>{const next=structuredClone(state);const result=fn(next);state=next;return result};
  const access=new ProfileAccess(tx,{issuer:generateKeyPairSync('ed25519').publicKey,now});
  const desk=new WardDesk(tx,{now}),users={},tokens={},alerts=[];
  const ward=['facility','room'];
  const add=(id,role,extra={})=>{
    const token=tokens[id]=randomUUID();
    users[token]=[{key:id,role,principal:id,org:ward[0],ward:ward[1],device:id,...extra}];
  };
  await desk.provision(...ward,'admin',{grace:5000,escalate:5000});
  add('admin','administrator');
  for(let i=0;i<6;i++){
    const p='p'+i;
    await access.provision(p,'owner',['caregiver']);
    await access.grantRoles(p,'owner',p,['patient']);
    await desk.authorizePlacement(...ward,p,'owner',2000);
    await desk.place(...ward,'admin',p,'bed'+i);
    const session=await access.enroll(p,(await access.invitation(p,'owner','Unit')).code);
    add(p,'patient',{profile:p,session,device:session.id});
  }
  add('owner','caregiver',{profile:'p0'});
  users[tokens.owner].push({key:'second',profile:'p1',role:'caregiver',principal:'owner'});
  for(let i=0;i<4;i++){
    const staff='s'+i;
    await desk.schedule(...ward,'admin',staff,{from:0,until:500000});
    await desk.assign(...ward,'admin',staff,staff);
    await desk.heartbeat(...ward,staff,staff);
    add(staff,'employee');
  }
  const workspace=createWorkspace({access,desk,authenticate:async token=>users[token],now,
    ice:()=>({iceServers:[],iceTransportPolicy:'all'}),notify:async(device,event)=>alerts.push([device,event])});
  const server=createBackend({workspace:workspace.request,deviceHashes:[],calls:()=>assert.fail(),profiles:{},delivery:{},usage:{}});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>server.close());
  async function post(actor,action,body={}){
    const res=await fetch('http://127.0.0.1:'+server.address().port+'/v1/workspace/'+action,{
      method:'POST',headers:{Authorization:'Bearer '+tokens[actor],'content-type':'application/json'},
      body:JSON.stringify({scope:actor,...body})});
    if(!res.ok)throw Error('HTTP '+res.status+' '+actor+' '+action);
    return res.json();
  }
  const ask=i=>post('p'+i,'request',{id:'job'+i});
  const accept=(i,j=i,generation=0)=>post('s'+i,'respond',{id:'job'+j,op:'accept',generation});
  return {post,ask,accept,alerts,users,tokens,advance:ms=>time+=ms};
}

test('authorized scopes, wrong role, separate profiles, no device impersonation or use after revocation',async t=>{
  const {post,users,tokens}=await fixture(t);
  const {choices}=await post('owner','profiles');
  assert.equal(choices.length,2);
  assert.deepEqual(Object.keys(choices[0]).sort(),['label','role','scope']);
  assert.equal((await post('owner','menu',{scope:'second'})).role,'caregiver');
  await assert.rejects(post('owner','request',{id:'job'}),/403/);
  await assert.rejects(post('p0','menu',{scope:'owner'}),/403/);
  await assert.rejects(post('p0','stats',{role:'administrator'}),/403/);
  const id=users[tokens.p0][0].device;
  assert.deepEqual((await post('owner','devices')).devices,[{id,name:'Unit'}]);
  await assert.rejects(post('p0','devices'),/403/);
  await assert.rejects(post('owner','rename',{scope:'second',id,name:'Elsewhere'}),/403/);
  await post('owner','rename',{id,name:'Local'});
  assert.equal((await post('owner','devices')).devices[0].name,'Local');
  await post('owner','revoke',{id});
  assert.equal((await post('owner','devices')).devices.length,0);
  await assert.rejects(post('p0','request',{id:'job'}),/403/);
  assert.equal((await post('p1','menu')).ward,true);
});

test('a picture request is local-profile bound, visible only in its ward and never opens media',async t=>{
  const {post,users,tokens,accept}=await fixture(t);
  users[tokens.p0][0].localProfile='local0';
  const base={localProfile:'local0',id:'job0',symbol:'water'};
  assert.equal((await post('p0','profiles',base)).choices[0].localWard,true);
  assert.equal((await post('p0','profiles',{localProfile:'other'})).choices[0].localWard,undefined);
  await assert.rejects(post('p0','request',{...base,localProfile:'other'}),/403/);
  await assert.rejects(post('p0','request',{...base,symbol:'private'}),/400/);
  await post('p0','request',base);
  assert.ok((await post('p0','request',base)).duplicate);
  assert.equal((await post('s0','dashboard')).requests[0].symbol,'water');
  users[tokens.s3][0].ward='other';
  await assert.rejects(post('s3','dashboard'),/403/);
  await post('s0','respond',{op:'received',id:'job0',generation:0});
  assert.equal((await post('p0','status',base)).received,true);
  await accept(0);
  assert.equal((await post('p0','status',base)).symbol,'water');
  for(const user of ['s0','p0'])for(const action of ['ice','signal','poll']){
    await assert.rejects(post(user,action,{id:'job0',generation:1}),/403/);
  }
  await post('s0','respond',{op:'end',id:'job0',generation:1});
  assert.equal((await post('p0','status',base)).state,'closed');
  assert.equal((await post('admin','stats')).requests,1);
});

test('same request races, queued patient, notification clearance, disconnect and next handler',async t=>{
  const {post,ask,accept,alerts,advance}=await fixture(t);
  await ask(0);
  const race=await Promise.allSettled([accept(0),accept(1,0)]);
  assert.equal(race.filter(x=>x.status==='fulfilled').length,1);
  const winner=race[0].status==='fulfilled'?0:1, other=1-winner;
  assert.equal(alerts.filter(x=>x[1]==='refresh').length,4);
  assert.equal(alerts.filter(x=>x[1]==='clear').length,4);
  await ask(1);await accept(other,1);
  await assert.rejects(post('p2','status',{id:'job0'}),/403/);
  advance(29000);await post('s'+other,'dashboard');
  advance(7000);await post('s2','dashboard');await accept(2,0,1);
  await assert.rejects(post('s'+winner,'poll',{id:'job0',generation:1}),/403/);
  await assert.rejects(post('p0','end',{id:'job0',generation:1}),/409/);
  assert.equal((await post('p0','status',{id:'job0'})).generation,2);
  assert.equal((await post('admin','stats')).active,2);
});

test('four simultaneous Android WebRTC pages in both directions with two additional waiting patients',
 {timeout:95000},async t=>{
  const {ask,accept,post}=await fixture(t);
  for(let i=0;i<4;i++){await ask(i);await accept(i)}
  await ask(4);await ask(5);
  const before=await post('admin','stats');
  assert.equal(before.active,4);assert.equal(before.waiting,2);
  const send=(index,op,body)=>post((index%2?'s':'p')+Math.floor(index/2),op,
    {...body,id:'job'+Math.floor(index/2),generation:1});
  await assert.rejects(send(1,'signal',{kind:'offer',payload:{}}),/403/);
  await verifyMedia(t,send);
  assert.equal((await post('admin','stats')).active,4);
  await send(1,'end',{});
  assert.equal((await post('s0','dashboard')).requests[0].id,'job4');
  await accept(0,4);
  assert.equal((await post('admin','stats')).waiting,1);
});

test('revocation and abandoned patient devices free the staff slot without waiting for a media write',async t=>{
  const {post,ask,accept,advance,tokens,users}=await fixture(t);
  await ask(0);await accept(0);
  await post('owner','revoke',{id:users[tokens.p0][0].device});
  await assert.rejects(post('s0','poll',{id:'job0',generation:1}),/409/);
  assert.equal((await post('admin','stats')).active,0);
  await ask(1);await accept(1);
  await assert.rejects(post('p1','request',{id:'double'}));
  advance(29000);
  await post('s1','poll',{id:'job1',generation:1});
  await post('p1','poll',{id:'job1',generation:1});
  advance(29000);await post('s1','poll',{id:'job1',generation:1});
  advance(29000);await post('s1','poll',{id:'job1',generation:1});
  advance(4000);
  await assert.rejects(post('s1','poll',{id:'job1',generation:1}),/409/);
  assert.equal((await post('admin','stats')).active,0);
});

// Independent of profile IDs, a session needs a current server approval.
test('directory resolves authenticated roles only, expiring admin sessions and revocation without a reconnect',async()=>{
  let now=5;
  const token=randomUUID(),digest=createHash('sha256').update(token).digest('hex');
  const scope={approved:true,key:'one',role:'caregiver',profile:'a'};
  const record={principal:'owner',device:'device',revoked:false,expiresAt:100,adminUntil:10,
    scopes:[scope,{...scope,key:'two',profile:'b',role:'contact'},{...scope,key:'three',approved:false}]};
  const resolve=sessionDirectory(async key=>key===digest?record:null,()=>now);
  assert.deepEqual(await resolve(randomUUID()),[]);
  assert.deepEqual((await resolve(token)).map(x=>x.key),['one','two']);
  now=10;
  assert.deepEqual((await resolve(token)).map(x=>x.key),['two']);
  record.revoked=true;
  assert.deepEqual(await resolve(token),[]);
  record.revoked=false;record.scopes.push({...scope,key:'two'});
  assert.deepEqual(await resolve(token),[]);
  record.scopes.pop();now=100;
  assert.deepEqual(await resolve(token),[]);
});

test('Android client and workspace share operations, translations and compact phone dimensions',()=>{
  const read=p=>readFileSync(new URL('../app/src/main/'+p,import.meta.url),'utf8');
  const src=name=>read('java/com/rehab2/workspace/'+name+'.kt');
  const ui=['WorkspaceActivity','WorkspacePanels','WardWake','InvitationReader'].map(src).join('\n'),client=src('WorkspaceClient'),video=src('WardVideo');
  const choices=lang=>JSON.parse(read('assets/localization/workspace/'+lang+'.json'));
  const sl=choices('sl'),uk=choices('uk');
  assert.deepEqual(Object.keys(sl).sort(),Object.keys(uk).sort());
  assert.ok(Object.values(uk).every(s=>s.trim())&&Object.values(sl).every(s=>s.trim()));
  for(const [,key] of ui.matchAll(/\b(?:t|button|page)\("([A-Za-z]+)"/g))assert.ok(sl['workspace.'+key],key);
  for(const [,op] of ui.matchAll(/\bsend\("([A-Za-z]+)"/g))assert.ok(client.includes('"'+op+'"'),op);
  for(const key of ['resumeVideo','resumePicture','issuePatient','issueCaregiver','issueContact','issueTherapist','issueEmployee','receivedCount','answeredCount'])assert.ok(sl['workspace.'+key]&&uk['workspace.'+key]);
  const recovery=ui.slice(ui.indexOf('private fun wardMenu('),ui.indexOf('private fun request('));
  assert.ok(recovery.includes('prior.getString("id")') && recovery.includes('symbol!=null || ready()'));
  assert.ok(!recovery.includes('connect()')&&!recovery.includes('UUID.randomUUID()'));
  const retry=ui.slice(ui.indexOf('private fun submitPending('),ui.indexOf('private fun ready('));
  assert.ok(retry.includes('send("request",message()')&&!retry.includes('UUID.randomUUID()'));
  const pictures=src('WardPictures');
  const service=readFileSync(new URL('./workspace.mjs',import.meta.url),'utf8');
  for(const key of ['water','food','toilet','bed']){
    assert.ok(sl['workspace.'+key] && uk['workspace.'+key] && pictures.includes('"'+key+'" to') && service.includes("'"+key+"'"));
  }
  assert.ok(ui.includes('if(picture)') && ui.includes('if(!data.isNull("symbol")'));
  assert.ok(read('java/com/rehab2/CallContactsActivity.kt').includes('putExtra("patientWard",true)'));
  const assets=[...video.matchAll(/"(calls\/[^"\n]+)"/g)].map(m=>m[1]).sort();
  assert.deepEqual(assets,['calls/call-l10n.js','calls/call.html','calls/call.js','calls/play-engine.js','calls/play-ui.js','calls/play.css'].sort());
  for(const file of assets)assert.ok(read('assets/'+file).length>0,file);
  assert.match(video,/transcription",false/);
  assert.ok(!video.includes('deviceToken(')&&!video.includes('LiveBackend.save'));
  assert.ok(client.includes('boundOrigin = origin') && client.includes('BuildConfig.DEBUG'));
  assert.match(read('AndroidManifest.xml'),/workspace.WorkspaceActivity" android:exported="false"/);
  const dims=folder=>Object.fromEntries([...read('res/'+folder+'/communicator.xml')
    .matchAll(/name="communicator_(\w+)">(\d+)dp/g)].map(([,name,n])=>[name,Number(n)]));
  const compact=dims('values'),wide=dims('values-w480dp');
  assert.equal(wide.side,24);
  for(const width of [320,360,411]){
    assert.ok((width-2*compact.side-12)/6>=48);
    assert.ok((width-2*compact.side-8)*0.425-8-compact.flag>64);
  }
  assert.equal(read('res/layout/activity_main.xml').match(/android:id="@\+id\/tileAac/g).length,16);
});

test('scheduled notifications retry missed sends and clears, no repeated alerts or patient data',async()=>{
  let tick,stopped=false,pending=true,first=true;
  const sent=[],errors=[];
  const desk={run:async(o,w,fn)=>fn({jobs:pending?[{id:'sample',state:'waiting',generation:0,ringing:['device']}]:[]})};
  const {watch}=wardNotifications(desk,async(...args)=>{
    sent.push(args);
    if(first){first=false;throw Error('offline')}
  });
  const stop=watch('unit','ward',code=>errors.push(code),{schedule:f=>{tick=f},cancel:()=>{stopped=true}});
  await tick();await tick();await tick();
  pending=false;first=true;
  await tick();await tick();await tick();
  stop();pending=true;await tick();
  assert.equal(stopped,true);
  assert.deepEqual(errors,['DELIVERY_RETRY','DELIVERY_RETRY']);
  assert.deepEqual(sent,[['device','refresh'],['device','refresh'],['device','clear'],['device','clear']]);
});
