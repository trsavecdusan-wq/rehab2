import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,sign} from 'node:crypto';
import {DatabaseSync} from 'node:sqlite';
import {mkdtempSync,rmSync} from 'node:fs';
import {join} from 'node:path';
import {tmpdir} from 'node:os';
import {ProfileAccess} from './profile-access.mjs';
import {WardDesk} from './ward-desk.mjs';

// Real isolated SQLite transactions, two connections and rollback. This fixture
// deliberately stores no patient content or media and is not a production store.
async function fixture(t){
  const dir=mkdtempSync(join(tmpdir(),'ward-test-'));
  const path=join(dir,'fixture.db');
  const db=new DatabaseSync(path),other=new DatabaseSync(path);
  t.after(()=>{db.close();other.close();rmSync(dir,{recursive:true})});
  db.exec("CREATE TABLE state (body TEXT); INSERT INTO state VALUES ('{}')");
  const tx=database=>async fn=>{
    database.exec('BEGIN IMMEDIATE');
    try{
      const data=JSON.parse(database.prepare('SELECT body FROM state').get().body);
      const result=fn(data);
      database.prepare('UPDATE state SET body=?').run(JSON.stringify(data));
      database.exec('COMMIT');return result;
    }catch(error){database.exec('ROLLBACK');throw error}
  };
  let clock=1000;
  const now=()=>clock;
  const {publicKey,privateKey}=generateKeyPairSync('ed25519');
  const api=new ProfileAccess(tx(db),{issuer:publicKey,now});
  const desk=new WardDesk(tx(db),{now}),second=new WardDesk(tx(other),{now});
  const ward=['org','ward'],admin='admin';
  await desk.provision(...ward,admin,{escalate:5000,grace:5000});
  await desk.provision('else','ward','other');
  for(const p of ['p1','p2','p3']){
    await api.provision(p,'guardian',['caregiver']);
    await api.grantRoles(p,'guardian',p,['patient']);
    await api.grantRoles(p,'guardian','visitor',['contact']);
    await desk.authorizePlacement(...ward,p,'guardian',5000);
    await desk.place(...ward,admin,p,'room'+p);
  }
  async function add(employee,device,other={}){
    await desk.schedule(...ward,admin,employee,{from:0,until:100000,...other});
    await desk.assign(...ward,admin,employee,device);
    await desk.heartbeat(...ward,employee,device);
  }
  await add('s1','a');await add('s2','b');
  const request=(p,k,fields)=>desk.request(...ward,p,p,k,fields);
  const act=(u,d,k,op,gen=0)=>desk.respond(...ward,u,d,k,op,gen);
  const dashboard=(u,d)=>desk.dashboard(...ward,u,d);
  const stats=()=>desk.stats(...ward,admin);
  const signed=data=>{
    const packet=JSON.stringify(data);
    return [packet,sign(null,Buffer.from('NovaRehab/entitlement/v1\\n'+packet),privateKey).toString('base64url')];
  };
  return {api,desk,second,ward,admin,request,act,add,dashboard,stats,signed,advance:n=>clock+=n};
}

test('one claim, receipt is not acceptance, two concurrent calls and no interruption',async t=>{
  const {desk,second,ward,dashboard,act,request,stats,advance}=await fixture(t);
  await request('p1','one',{symbol:'water'});
  assert.deepEqual(await dashboard('s1','a'),await dashboard('s2','b'));
  await act('s1','a','one','received');
  assert.equal((await stats()).answered,0);
  assert.equal((await stats()).received,1);
  advance(80);
  const [a,b]=await Promise.allSettled([act('s1','a','one','accept'),
    second.respond(...ward,'s2','b','one','accept',0)]);
  assert.deepEqual(a.value.stop,['b']);assert.equal(b.status,'rejected');
  assert.equal((await act('s1','a','one','accept')).repeated,true);
  await request('p2','two');
  assert.deepEqual((await dashboard('s1','a')).requests.map(x=>x.id),['one']);
  await act('s2','b','two','accept');
  assert.equal((await stats()).active,2);
  assert.deepEqual((await stats()).firstResponseMs,[80,0]);
  await assert.rejects(desk.session(...ward,'s2','b','one',1));
  assert.equal((await second.session(...ward,'s1','a','one',1)).patient,'p1');
  await act('s2','b','two','end',1);
  assert.equal((await stats()).active,1);
});

test('queue, priority, reserve, repeated alerts and duplicate request',async t=>{
  const {desk,ward,admin,request,add,act,advance,dashboard,stats}=await fixture(t);
  await add('s3','c',{reserve:true});
  await request('p1','one');await request('p2','two');await request('p3','three');
  assert.equal((await request('p1','one')).duplicate,true);
  await assert.rejects(request('p1','one',{symbol:'food'}),/CONFLICT/);
  await desk.prioritize(...ward,admin,'two');
  await assert.rejects(act('s1','a','one','accept'));
  await act('s1','a','two','accept');await act('s2','b','one','accept');
  assert.equal((await dashboard('s3','c')).requests.length,0);
  advance(5100);
  for(let i=0;i<2;i++)assert.deepEqual((await stats()).escalated,['three']);
  assert.equal((await dashboard('s3','c')).requests[0].id,'three');
  assert.equal((await stats()).requests,3);
});

test('heartbeat, grace, lease expiry, reconnect and stale response across instances',async t=>{
  const {desk,ward,act,request,advance,second,stats}=await fixture(t);
  await request('p1','one');await act('s1','a','one','accept');
  advance(31000);
  await assert.rejects(desk.session(...ward,'s1','a','one',1));
  await second.heartbeat(...ward,'s1','a');
  assert.equal((await second.session(...ward,'s1','a','one',1)).generation,1);
  advance(36000);
  await second.heartbeat(...ward,'s2','b');
  await act('s2','b','one','accept',1);
  await desk.heartbeat(...ward,'s1','a');
  await assert.rejects(act('s1','a','one','end',1));
  assert.equal((await stats()).answered,1);
  assert.equal((await second.session(...ward,'s2','b','one',2)).generation,2);
});

test('tenant, employee and patient isolation, time-limited cover, revoked assignments',async t=>{
  const {desk,ward,admin,request,act,advance,add,dashboard}=await fixture(t);
  await assert.rejects(desk.place('else','ward','other','p1','otherRoom'));
  await assert.rejects(desk.dashboard('else','ward','s1','a'));
  await assert.rejects(desk.request(...ward,'p2','p1','one'));
  await assert.rejects(dashboard('s2','a'));
  await assert.rejects(desk.schedule(...ward,'s1','s3',{from:0,until:9000}));
  await add('sub','replacement',{cover:'s1',until:2000});
  await request('p1','one');await act('sub','replacement','one','accept');
  advance(1000);
  await assert.rejects(dashboard('sub','replacement'));
  await act('s2','b','one','accept',1);
  await desk.schedule(...ward,admin,'s2',null);
  await assert.rejects(dashboard('s2','b'));
  assert.equal((await dashboard('s1','a')).requests[0].generation,2);
});

test('verification per profile, free invited roles, original access after expiry and no grant replay',async t=>{
  const {api,signed,advance}=await fixture(t);
  const invite=await api.invitation('p1','guardian','Tablet');
  const d=await api.enroll('p1',invite.code);
  await api.rename('p1','guardian',d.id,'Screen');
  const alt=await api.enroll('p1',(await api.invitation('p1','guardian','Phone')).code);
  const grant={patient:'p1',generation:1,plan:'PRO',kind:'term',start:500,end:1500,revision:1,features:['learn','review']};
  const packet=signed(grant);
  await assert.rejects(api.applyGrant('p2',...packet));
  await assert.rejects(api.applyGrant('p1',packet[0].replace('PRO','PROFESSIONAL'),packet[1]));
  await api.applyGrant('p1',...packet);
  await assert.rejects(api.applyGrant('p1',...packet));
  for(const device of [d,alt])await api.authorize('p1','p1','patient',device,'learn');
  await assert.rejects(api.menu('p2','p2','patient',d));
  await assert.rejects(api.menu('p1','visitor','caregiver'));
  assert.equal((await api.profiles('visitor')).length,3);
  assert.deepEqual((await api.menu('p1','visitor','contact')).capabilities,['call','sharedActivity']);
  advance(600);
  assert.deepEqual((await api.menu('p1','p1','patient',d)).capabilities,['communicate','emergency','ownData','call']);
  await api.applyGrant('p1',...signed({...grant,kind:'lifetime',revision:2,end:null}));
  await api.revoke('p1','guardian',d.id);
  await assert.rejects(api.menu('p1','p1','patient',d));
  await api.authorize('p1','p1','patient',alt,'learn');
});
