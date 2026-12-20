import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,randomUUID} from 'node:crypto';
import {createBackend} from './server.mjs';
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
