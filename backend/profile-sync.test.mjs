import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash,randomBytes} from 'node:crypto';
import {createProfileSync,firestoreProfileStore,confirmRetirements} from './profile-sync.mjs';
import {createBackend} from './server.mjs';
import {createDelivery} from './delivery.mjs';

const hash=v=>createHash('sha256').update(v).digest('hex');
const tokens=['a','b','c'].map(k=>k.repeat(40));
const members=tokens.slice(0,2).map((token,i)=>({owner:hash(token),role:'tablet',profile:'local'+i}));
const review={confirmed:true,epoch:1,catalog:hash('final'),inventories:Object.fromEntries(members.map((d,i)=>[d.owner,hash('snapshot'+i)]))};
const approved=i=>({catalog:review.catalog,inventory:review.inventories[members[i].owner]});
const group={id:'shared',epoch:1,members,review};
const body=(i,other={})=>({profile:members[i].profile,shared:'shared',epoch:1,...approved(i),...other});
function row(id,expected=0,kind='aiMemory'){
  return {id,eventId:randomBytes(16).toString('hex'),expected,kind,
    value:{v:1,nonce:randomBytes(12).toString('base64url'),ciphertext:randomBytes(100).toString('base64url')}};
}
// Synthetic emulator of the exact document paths, preconditions and atomic commit.
function fixture(){
  const docs=new Map();let sequence=0,drop=false,offline=false,intercept=null;
  async function fetcher(url,req){
    if(offline)throw new Error('offline');
    const path=url.split('/v1/')[1],data=req.body&&JSON.parse(req.body);
    const ok=value=>({ok:true,status:200,json:async()=>structuredClone(value)});
    if(req.method==='GET')return docs.has(path)?ok(docs.get(path)):{status:404};
    if(path.endsWith(':runQuery')){
      const q=data.structuredQuery,prefix=path.split(':')[0]+'/'+q.from[0].collectionId+'/';
      const n=d=>Number(d.fields.sequence.integerValue);
      return ok([...docs.values()].filter(d=>d.name.startsWith(prefix)&&n(d)>Number(q.where.fieldFilter.value.integerValue))
        .sort((a,b)=>n(a)-n(b)).slice(0,q.limit).map(document=>({document})));
    }
    assert.ok(path.endsWith(':commit'));assert.ok([1,4].includes(data.writes.length));
    if(intercept && data.writes.length===4){const f=intercept;intercept=null;await f();}
    for(const {update,currentDocument:c} of data.writes){
      const old=docs.get(update.name);
      if(old?c.updateTime!==old.updateTime:c.exists!==false)return {status:409};
    }
    for(const {update} of data.writes)docs.set(update.name,{...update,updateTime:String(++sequence)});
    if(drop){drop=false;throw Error('response lost');}
    return ok({});
  }
  const restart=(groups=[group])=>createProfileSync({groups,store:firestoreProfileStore({
    env:{FIRESTORE_MAIL_PROJECT:'synthetic'},fetcher,access:async()=>'test'})});
  return {restart,beforeCommit:f=>{intercept=f;},lose:()=>{drop=true;},offline:v=>{offline=v;},
    omit:n=>{for(const [path,d] of docs)if(path.includes('/items/')&&Number(d.fields.sequence.integerValue)===n)docs.delete(path)}};
}
const fakeCutoff=async(_,minimum)=>minimum;
function channel(api,i){
  return {push:event=>api.handle(members[i].owner,'push',body(i,{event})),
    changes:(after=0,limit=32)=>api.handle(members[i].owner,'changes',body(i,{after,limit}))};
}
test('A to B, B to A, offline retry, server restart, concurrent writes and replacement tablet',async()=>{
  const f=fixture(),api=f.restart(),a=channel(api,0),b=channel(api,1);
  const event=row('fav');
  f.offline(true);await assert.rejects(a.push(event),/offline/);f.offline(false);
  f.lose();await assert.rejects(a.push(event),/lost/);
  const fresh=f.restart();
  assert.equal((await channel(fresh,0).push(event)).repeated,true);
  const page=await b.changes();
  assert.equal(page.records.length,1);assert.deepEqual(page.records[0].value,event.value);
  const fromB=row('fav',1);await b.push(fromB);
  assert.deepEqual((await a.changes(page.next)).records[0].value,fromB.value);
  const updates=await Promise.allSettled([a.push(row('fav',2)),b.push(row('fav',2))]);
  assert.equal(updates.filter(r=>r.status==='fulfilled').length,1);
  assert.equal(updates.find(r=>r.status==='rejected').reason.status,409);
  const stats=row('activity',0,'statistics');
  await Promise.all([a.push(stats),b.push(stats)]);
  await assert.rejects(a.push(row('activity',1,'statistics')),{status:409});
  await Promise.all([a.push(row('newA')),b.push(row('newB'))]);
  const all=await channel(f.restart(),1).changes();
  assert.equal(all.records.length,4);assert.equal(all.records.filter(x=>x.kind==='statistics').length,1);
  assert.equal((await a.changes(0,1)).more,true);
  assert.equal((await a.changes(all.next)).records.length,0);
  await b.push({...row('fav',3),deleted:true});
  await assert.rejects(a.push(row('fav',2)),{status:409});
  assert.equal((await a.changes(all.next)).records[0].deleted,true);
});
test('HTTP checks membership independently from pairing and rejects revoked or mismatched profiles',async t=>{
  const f=fixture(),profiles=f.restart(),server=createBackend({deviceHashes:tokens.map(hash),profiles});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>server.close());
  const post=async(i,action,params)=>fetch('http://127.0.0.1:'+server.address().port+'/v1/profile/'+action,{
    method:'POST',headers:{Authorization:'Bearer '+tokens[i]},body:JSON.stringify(params)});
  assert.equal((await post(2,'binding',body(1))).status,403);
  assert.equal((await post(1,'binding',body(0))).status,403);
  assert.equal((await post(0,'push',body(0,{event:row('value'),epoch:2}))).status,403);
  assert.equal((await post(0,'push',body(0,{event:row('value',0,'pin')}))).status,400);
  assert.equal((await post(0,'push',body(0,{event:row('value')}))).status,200);
  assert.equal((await (await post(1,'changes',body(1,{after:0,limit:10}))).json()).records.length,1);
  const revoked=f.restart([{...group,members:members.slice(0,1)}]);
  await assert.rejects(channel(revoked,1).changes(),{status:403});
});
test('one send per profile, recipient, time or call, including concurrent requests and restart',async()=>{
  const f=fixture(),profiles=f.restart(),records=new Map();let sent=0;
  const config={now:()=>180000,env:{MAIL_PROVIDER:'gmail',GMAIL_CLIENT_ID:'test',GMAIL_CLIENT_SECRET:'test',
    GMAIL_REFRESH_TOKEN:'test',REPORT_FROM:'sender@example.invalid'},
    storage:{async get(k){return records.get(k);},async put(k,v,onlyNew){if(onlyNew&&records.has(k))return false;records.set(k,v);return true;}},
    fetcher:async url=>{
      if(url.includes('oauth2'))return {ok:true,json:async()=>({access_token:'test',expires_in:3600})};
      sent++;return {ok:true,json:async()=>({id:'accepted'})};
    }};
  const send=async(i,extra={},deliver=createDelivery(config))=>{
    const report={patient:members[i].profile,sharedProfile:'shared',sharedEpoch:1,...approved(i),
      kind:'events',summaryKind:'interim',closedAt:120000,id:'local-id-'+i,
      to:['one@example.invalid'],language:'sl',text:'Povzetek',createdAt:180000,...extra};
    const routed=await profiles.report(members[i].owner,report);
    return deliver('/v1/delivery/report','POST',routed.body,routed.owner,routed.check);
  };
  const races=await Promise.allSettled([send(0),send(1)]);
  assert.ok(races.some(x=>x.status==='fulfilled'));assert.equal(sent,1);
  assert.equal((await send(1)).data.duplicate,true);
  await assert.rejects(send(1,{text:'different'}),{status:409});assert.equal(sent,1);
  await send(1,{to:['two@example.invalid']});await send(0,{closedAt:180000});assert.equal(sent,3);
  const call={kind:'call',id:'call-final-'+'f'.repeat(48)+'-123456abcdef'};
  await send(1,call);await send(0,call);assert.equal(sent,4);
  await assert.rejects(send(1,{...call,id:call.id.replace('call-final-','missed-'),text:'missed'}),{status:409});
  await assert.rejects(send(1,{sharedProfile:'another'}),{status:409});
  assert.equal(sent,4);
});

test('no first exchange until both inventories and the final catalog are confirmed',async()=>{
  for(const entry of [undefined,{...review,confirmed:false},{...review,epoch:2},{...review,catalog:''},
    {...review,inventories:{[members[0].owner]:hash('snapshot0')}}]){
    const api=fixture().restart([{...group,review:entry}]);
    const status=await api.handle(members[0].owner,'binding',body(0));
    assert.equal(status.ready,false);
    await assert.rejects(channel(api,0).push(row('first')),{status:412});
    await assert.rejects(channel(api,1).changes(),{status:412});
    await assert.rejects(api.report(members[0].owner,{kind:'events',patient:'local0'}),{status:412});
  }
  const api=fixture().restart();
  for(const extra of [{catalog:hash('unconfirmed')},approved(1),{inventory:undefined}]){
    await assert.rejects(api.handle(members[0].owner,'push',body(0,{event:row('key'),...extra})),{status:412});
  }
  for(const kind of ['layout','translation','imageChunk','speechChunk','contentManifest']){
    await assert.rejects(channel(api,0).push(row('key',0,kind)),{status:412});
  }
  assert.equal((await channel(api,1).changes()).records.length,0);
});
test('roster contains no credentials, hashes, local profiles or inferred online state',async()=>{
  const api=createProfileSync({groups:[group],now:()=>123,store:{cutoff:fakeCutoff}});
  const get=i=>api.handle(members[i].owner,'binding',body(i));
  assert.deepEqual(await get(0),{shared:'shared',epoch:1,ready:true,devices:[
    {number:1,self:true,lastSeen:123},{number:2,self:false,lastSeen:0}]});
  assert.deepEqual((await get(1)).devices,[{number:1,self:false,lastSeen:123},{number:2,self:true,lastSeen:123}]);
  assert.throws(()=>createProfileSync({groups:[{...group,members:[members[0],{...members[0],profile:'other'}]}]}));
});

test('catalog transfer is opt-in, publisher-only, resumable and separate from profile edits',async()=>{
  const f=fixture(),g={...group,review:{...review,publisher:members[0].owner}};
  const api=f.restart([g]),id=hash('part');
  const event={...row(id,0,'imageChunk'),eventId:id};
  const get=(s,i=1,extra={})=>s.handle(members[i].owner,'catalog',body(i,{operation:'read',kind:event.kind,id,...extra}));
  const put=(s,i,part=event)=>s.handle(members[i].owner,'catalog',body(i,{operation:'publish',event:part}));
  await assert.rejects(get(f.restart()),{status:412});
  assert.equal((await get(api)).value,null);
  await assert.rejects(put(api,1),{status:403});
  await assert.rejects(put(api,0,{...event,kind:'contact'}),{status:400});
  await assert.rejects(put(api,0,{...event,expected:1}),{status:400});
  f.lose();await assert.rejects(put(api,0),/lost/);
  const resumed=f.restart([g]);
  assert.equal((await put(resumed,0)).repeated,true);
  assert.deepEqual((await get(resumed)).value,event.value);
  await assert.rejects(put(api,0,{...event,value:row(id).value}),{status:409});
  await assert.rejects(get(api,1,{inventory:hash('changed')}),{status:412});
  assert.equal((await channel(api,1).changes()).records.length,0);
  const other=f.restart([{...g,review:{...g.review,catalog:hash('next')}}]);
  assert.equal((await get(other,1,{catalog:hash('next')})).value,null);
  await assert.rejects(get(other),{status:412});
});

test('grouped calls require a stable call ID before delivery routing',async()=>{
  const api=fixture().restart();
  const id='b'.repeat(48);
  const report=(i,key,more={})=>api.report(members[i].owner,{
    patient:members[i].profile,sharedProfile:group.id,sharedEpoch:group.epoch,
    ...approved(i),kind:'call',id:key,to:['one@example.invalid'],...more
  });
  const a=await report(0,'call-final-'+id);
  const b=await report(1,'missed-'+id+'-012345abcdef');
  // Waiting drafts stay a mail of this tablet; anything else of this kind is still refused.
  const drafts='proposal-12345678-1234-1234-1234-123456789012-0123456789ab',own=await report(0,drafts);
  assert.equal(own.owner,members[0].owner);assert.equal(own.body.id,drafts);
  await assert.rejects(report(0,'proposal-call'),{status:409});
  assert.equal(a.owner,b.owner);
  assert.equal(a.body.id,b.body.id);
  for(const key of [undefined,null,12,['missed-'+id],'other','call-final-'+id.slice(1),'missed-'+id+'-extra']){
    await assert.rejects(report(0,key),{status:409});
  }
  await assert.rejects(report(1,'call-final-'+id,{sharedEpoch:2}),{status:409});
  await assert.rejects(report(1,'call-final-'+id,{inventory:hash('changed')}),{status:412});
  const local={patient:'solo',kind:'call',id:'legacy'};
  assert.deepEqual(await api.report('solo-owner',local),{owner:'solo-owner',body:local});
});

test('HTTP grouped mail survives lost provider and client replies across server restarts',async t=>{
  const storage=new Map(),fixtureStore=fixture();
  let deliveries=0;
  const config={now:()=>180000,env:{MAIL_PROVIDER:'gmail',GMAIL_CLIENT_ID:'synthetic',
    GMAIL_CLIENT_SECRET:'synthetic',GMAIL_REFRESH_TOKEN:'synthetic',REPORT_FROM:'sender@example.invalid'},
    storage:{async get(k){return structuredClone(storage.get(k));},async put(k,v,onlyNew){
      if(onlyNew&&storage.has(k))return false;
      storage.set(k,structuredClone(v));return true;
    }},
    fetcher:async url=>{
      if(url.includes('oauth2'))return {ok:true,json:async()=>({access_token:'synthetic',expires_in:3600})};
      deliveries++;
      if(deliveries===1)throw Error('response lost after dispatch');
      return {ok:true,json:async()=>({id:'synthetic-accepted'})};
    }};
  async function boot(){
    const server=createBackend({deviceHashes:members.map(m=>m.owner),apiKey:'',
      profiles:fixtureStore.restart(),delivery:createDelivery(config)});
    await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
    const stop=async()=>{if(server.listening){server.closeAllConnections();await new Promise(r=>server.close(r));}};
    t.after(stop);
    const send=(i,id,extra={})=>fetch('http://127.0.0.1:'+server.address().port+'/v1/delivery/report',{
      method:'POST',headers:{Authorization:'Bearer '+tokens[i],'Content-Type':'application/json'},
      body:JSON.stringify({patient:members[i].profile,sharedProfile:group.id,sharedEpoch:group.epoch,
        ...approved(i),kind:'call',id,to:['one@example.invalid'],language:'sl',text:'Synthetic',createdAt:180000,...extra})
    });
    return {send,stop};
  }
  const first=await boot(),uncertain='a'.repeat(48),accepted='b'.repeat(48);
  assert.equal((await first.send(0,['missed-'+uncertain])).status,409);
  assert.equal(deliveries,0);
  assert.equal((await first.send(0,'call-final-'+uncertain)).status,502);
  assert.equal(deliveries,1);
  // Discard the successful response as if the client lost connectivity after dispatch.
  const dispatched=await first.send(0,'call-final-'+accepted+'-0123456789ab');
  assert.equal(dispatched.status,200);await dispatched.arrayBuffer();
  await first.stop();
  const next=await boot();
  // Unknown delivery requires review. It cannot safely be retried on the other tablet.
  assert.equal((await next.send(1,'missed-'+uncertain+'-fedcba987654')).status,409);
  const retry=await next.send(1,'call-final-'+accepted+'-fedcba987654');
  assert.equal(retry.status,200);assert.equal((await retry.json()).duplicate,true);
  assert.equal((await next.send(1,'missed-'+accepted,{text:'Other content'})).status,409);
  assert.equal(deliveries,2);
  assert.equal((await next.send(1,'call-final-'+accepted,{to:['two@example.invalid']})).status,200);
  assert.equal(deliveries,3);
  assert.ok(!JSON.stringify([...storage]).includes('one@example.invalid'));
});

function reviewedGroup(){
  return {...group,review:{...review,exchangeVersion:2,approvals:Object.fromEntries(members.map((m,i)=>
    [m.owner,{...approved(i),profile:m.profile,epoch:1,start:100,end:500}]))}};
}
test('Reviewed activity grants are bound to each device, approved inventory, epoch and validity window',async()=>{
  let clock=99;
  const g=reviewedGroup(),opts={groups:[g],now:()=>clock,store:{cutoff:fakeCutoff}};
  const api=createProfileSync(opts);
  const binding=(i,extra={})=>api.handle(members[i].owner,'binding',body(i,{exchangeVersion:2,...extra}));
  await assert.rejects(binding(0),{status:403});
  clock=100;
  assert.equal((await binding(1)).exchangeVersion,2);
  await assert.rejects(binding(1,{exchangeVersion:1}),{status:412});
  const bad=structuredClone(g);
  bad.review.approvals[members[1].owner].profile=members[0].profile;
  assert.throws(()=>createProfileSync({...opts,groups:[bad]}));
  for(const field of ['inventory','catalog','epoch','start','end']){
    const bad=structuredClone(g);delete bad.review.approvals[members[0].owner][field];
    assert.throws(()=>createProfileSync({...opts,groups:[bad]}));
  }
  clock=500;
  await assert.rejects(binding(0),{status:403});
});
test('Retirement withholds in-flight pages, blocks both grant holders and survives configured restart',async()=>{
  const g=reviewedGroup();
  const gate=Promise.withResolvers();
  const opts={groups:[g],now:()=>200,store:{cutoff:fakeCutoff,changes:()=>gate.promise}};
  const api=createProfileSync(opts);
  const req=body(0,{exchangeVersion:2,after:0,limit:10});
  const pending=api.handle(members[0].owner,'changes',req);
  await api.retire(group.id,1);
  gate.resolve({records:[],next:0,more:false});
  await assert.rejects(pending,{status:403});
  for(const service of [api,createProfileSync({...opts,groups:[{...g,retiredThrough:1}]})]){
    for(const [i,m] of members.entries()){
      await assert.rejects(service.handle(m.owner,'binding',body(i,{exchangeVersion:2})),{status:403});
      await assert.rejects(service.report(m.owner,{kind:'events',patient:m.profile}),{status:403});
    }
  }
});
test('Reviewed activity protocol rejects unsupported writes before they can block a receiving tablet',async()=>{
  let writes=0;
  const api=createProfileSync({groups:[reviewedGroup()],now:()=>200,store:{cutoff:fakeCutoff,push:async()=>++writes}});
  const send=event=>api.handle(members[0].owner,'push',body(0,{exchangeVersion:2,event}));
  for(const kind of ['aiMemory','learning','progress','statistics']){
    const value=row('choice',0,kind);
    await assert.rejects(send(value),{status:409});
    value.id=value.eventId;
    await send(value);
    await assert.rejects(send({...value,expected:1}),{status:409});
  }
  await assert.rejects(send(row('test',0,'profile')),{status:412});
  assert.equal(writes,4);
});

test('Offline activation requires distinct sealed packages approved for every tablet in this epoch',async()=>{
  const g=reviewedGroup();
  const pin=i=>hash('synthetic-package-'+i);
  const approval=i=>g.review.approvals[members[i].owner];
  approval(0).enrollment=pin(0);
  assert.throws(()=>createProfileSync({groups:[g]}));
  approval(1).enrollment=pin(0);
  assert.throws(()=>createProfileSync({groups:[g]}));
  approval(1).enrollment=pin(1);
  let clock=200;
  const api=createProfileSync({groups:[g],now:()=>clock,store:{cutoff:fakeCutoff}});
  const bind=(i,extra={})=>api.handle(members[i].owner,'binding',body(i,{exchangeVersion:2,enrollment:pin(i),...extra}));
  for(const i of [0,1]){
    assert.deepEqual(await bind(i),{accepted:true,epoch:1,start:100,end:500});
    await assert.rejects(bind(i,{enrollment:pin(1-i)}),{status:403});
    for(const field of ['inventory','catalog','epoch','shared']){
      await assert.rejects(bind(i,{[field]:'other'}),{status:412});
    }
    await assert.rejects(api.handle(members[i].owner,'binding',body(i,{exchangeVersion:2})),{status:403});
    await assert.rejects(api.handle(members[i].owner,'changes',body(i,{exchangeVersion:2,approvalHash:pin(1-i)})),{status:403});
    const status=await api.handle(members[i].owner,'binding',body(i,{exchangeVersion:2,approvalHash:pin(i)}));
    assert.ok(!JSON.stringify(status).includes(pin(i)));
  }
  clock=500;
  await assert.rejects(bind(0),{status:403});
  clock=300;
  await api.retire(group.id,1);
  await assert.rejects(bind(1),{status:403});
  await assert.rejects(createProfileSync({groups:[reviewedGroup()],now:()=>200})
      .handle(members[0].owner,'binding',body(0,{exchangeVersion:2,enrollment:pin(0)})),{status:403});
});

test('A replacement generation requires a durable prior cutoff, exact roster and reviewed binding',async()=>{
  const g=reviewedGroup();
  g.epoch=g.review.epoch=2;
  for(const a of Object.values(g.review.approvals))a.epoch=2;
  const start=()=>createProfileSync({groups:[g],now:()=>200,store:{cutoff:fakeCutoff}});
  assert.throws(start);
  g.retiredThrough=1;
  const stale=hash('retired');
  g.review.inventories[stale]=hash('unused');
  assert.throws(start);
  delete g.review.inventories[stale];
  g.review.publisher=stale;
  assert.throws(start);
  delete g.review.publisher;
  const bind=(api,i,extra={})=>api.handle(members[i].owner,'binding',body(i,{exchangeVersion:2,epoch:2,...extra}));
  const api=start();
  await assert.rejects(bind(api,0,{epoch:1}),{status:412});
  await assert.rejects(bind(api,0,{inventory:hash('changed')}),{status:412});
  assert.equal((await bind(api,1)).devices[0].lastSeen,0);
  assert.equal((await bind(api,0)).epoch,2);
  g.retiredThrough=2;
  await api.retire(g.id,2);
  for(const server of [api,start()])await assert.rejects(bind(server,1),{status:403});
});

test('Corrections require a new approved v3 group and cannot be pushed to or fetched through v2',async()=>{
  const groupFor=version=>{
    const g=reviewedGroup();
    g.review.exchangeVersion=version;
    for(const m of members)g.review.approvals[m.owner].enrollment=hash('package-'+version+m.owner);
    return g;
  };
  const make=(g,store={})=>createProfileSync({groups:[g],now:()=>200,store:{cutoff:fakeCutoff,...store}});
  const partial=groupFor(3);
  delete partial.review.approvals[members[1].owner].enrollment;
  assert.throws(()=>make(partial));
  assert.throws(()=>make(groupFor(4)));
  const areas=[];
  for(const version of [2,3]){
    const api=make(groupFor(version),{push:async area=>{areas.push(area);return {revision:1}}});
    const owner=members[0].owner;
    const pin=hash('package-'+version+owner);
    const invoke=(action,extra={})=>api.handle(owner,action,body(0,{exchangeVersion:version,approvalHash:pin,...extra}));
    const event=row('selection',0,'progress');event.id=event.eventId;
    for(const action of ['binding','changes','push'])
      await assert.rejects(invoke(action,{exchangeVersion:5-version,event,after:0,limit:10}),{status:412});
    assert.equal((await invoke('binding')).exchangeVersion,version);
    assert.equal((await invoke('binding',{enrollment:pin})).exchangeVersion??2,version);
    await assert.rejects(invoke('push',{event,approvalHash:hash('package-'+(5-version)+owner)}),{status:403});
    assert.equal((await invoke('push',{event})).revision,1);
  }
  assert.equal(areas.length,2);
  assert.notEqual(areas[0],areas[1]);
});

test('An unavailable first, middle or final correction never advances the v3 cursor over missing data',async()=>{
  for(const gap of [1,2,3]){
    const f=fixture(),g=reviewedGroup();
    g.review.exchangeVersion=3;
    members.forEach(m=>Object.assign(g.review.approvals[m.owner],{start:1,end:8e15,enrollment:hash('v3'+m.owner)}));
    const api=f.restart([g]);
    const call=(i,action,extra)=>api.handle(members[i].owner,action,body(i,{
      exchangeVersion:3,approvalHash:hash('v3'+members[i].owner),...extra}));
    for(let i=0;i<3;i++){
      const event=row('selection',0,i===1?'progress':'aiMemory');event.id=event.eventId;
      await call(i%2,'push',{event});
    }
    const read=()=>call(1,'changes',{after:0,limit:8});
    assert.equal((await read()).next,3);
    f.omit(gap);
    await assert.rejects(read(),{status:503});
  }
});

test('Retirement is monotone across stale hosts, simultaneous commits, retries and restart',async()=>{
  const f=fixture(),stale=f.restart(),admin=f.restart();
  const g=channel(stale,0);
  const event=row('cancelled');
  const routed=await stale.report(members[0].owner,{patient:'local0',sharedProfile:'shared',sharedEpoch:1,
    ...approved(0),kind:'events',stream:'events'});
  await routed.check();
  f.beforeCommit(async()=>assert.equal(await admin.retire('shared',1),1));
  await assert.rejects(g.push(event),{status:403});
  await assert.rejects(routed.check(),{status:403});
  for(const api of [stale,f.restart()]){
    await assert.rejects(channel(api,1).changes(),{status:403});
    await assert.rejects(api.handle(members[0].owner,'binding',body(0)),{status:403});
    await assert.rejects(api.report(members[1].owner,{patient:'local1',kind:'call'}),{status:403});
  }
  await Promise.all([f.restart().retire('shared',2),f.restart().retire('shared',3)]);
  assert.equal(await f.restart().retire('shared',1),3);
  const next={...group,epoch:4,review:{...review,epoch:4},retiredThrough:3};
  const api=f.restart([next]);
  await api.persistCutoffs();
  assert.equal((await api.handle(members[0].owner,'binding',body(0,{epoch:4}))).epoch,4);
  f.offline(true);
  await assert.rejects(api.handle(members[0].owner,'binding',body(0,{epoch:4})),/offline/);
  f.offline(false);
  f.lose();
  await assert.rejects(api.retire('shared',4),/lost/);
  await assert.rejects(f.restart([next]).handle(members[1].owner,'binding',body(1,{epoch:4})),{status:403});
  assert.equal(await api.retire('shared',4),4);
});

test('Configured retirement persists even without an incoming profile request',async()=>{
  const f=fixture();
  const old=f.restart();
  await f.restart([{...group,retiredThrough:1}]).persistCutoffs();
  await assert.rejects(channel(old,0).push(row('never')),{status:403});
  await assert.rejects(channel(f.restart(),1).changes(),{status:403});
  const bad=createProfileSync({groups:[group],store:{cutoff:async()=>-1}});
  await assert.rejects(bad.handle(members[1].owner,'binding',body(1)),{status:503});
});

test('Recheck group authorization after obtaining provider access and immediately before delivery',async()=>{
  for(const pause of ['token','reservation']){
    const f=fixture(),api=f.restart(),ledger=new Map();
    const routed=await api.report(members[0].owner,{patient:'local0',kind:'events',stream:'events',
      id:'test-123456',to:['one@example.invalid'],text:'synthetic',createdAt:180000,
      sharedProfile:'shared',sharedEpoch:1,...approved(0)});
    let sent=0;
    const deliver=createDelivery({now:()=>180000,env:{MAIL_PROVIDER:'gmail',GMAIL_CLIENT_ID:'test',
      GMAIL_CLIENT_SECRET:'test',GMAIL_REFRESH_TOKEN:'test',REPORT_FROM:'sender@example.invalid'},
      storage:{async get(k){return ledger.get(k);},async put(k,v){
        ledger.set(k,v);
        if(k.endsWith('gmail-attempt.json') && pause==='reservation')await f.restart().retire('shared',1);
        return true;
      }},
      fetcher:async url=>{
        if(url.includes('oauth2')){
          if(pause==='token')await f.restart().retire('shared',1);
          return {ok:true,json:async()=>({access_token:'test',expires_in:3600})};
        }
        sent++;throw Error('unexpected delivery');
      }});
    await assert.rejects(deliver('/v1/delivery/report','POST',routed.body,routed.owner,routed.check),{status:403});
    assert.equal(sent,0);
  }
});

test('TV bookmarks require explicit v4 review, scoped enrollment and an independent immutable feed',async()=>{
  function config(v){
    const g=reviewedGroup();
    g.review.exchangeVersion=v;
    if(v===4)g.review.tvBookmarks=true;
    for(const m of members)g.review.approvals[m.owner].enrollment=hash('package-'+v+m.owner);
    return g;
  }
  const pushes=[],reads=[];
  const make=g=>createProfileSync({groups:[g],now:()=>200,store:{cutoff:fakeCutoff,
    async push(area){ pushes.push(area);return {revision:1}; },
    async changes(area,start,n,strict){ reads.push([area,strict]);return {records:[],next:0,more:false}; }}});
  for(const [v,flag] of [[4,false],[4,'true'],[3,true],[2,true]]){
    const g=config(v);g.review.tvBookmarks=flag;
    assert.throws(()=>make(g));
  }
  const missing=config(4);delete missing.review.approvals[members[0].owner].enrollment;
  assert.throws(()=>make(missing));
  for(const v of [2,3,4]){
    const api=make(config(v));
    const owner=members[0].owner,approvalHash=hash('package-'+v+owner);
    const send=(action,extra={})=>api.handle(owner,action,body(0,{exchangeVersion:v,approvalHash,...extra}));
    const event=row('selection',0,'favorite');event.id=event.eventId;
    if(v<4){await assert.rejects(send('push',{event}),{status:412});}
    else{
      assert.equal((await send('binding',{enrollment:approvalHash})).exchangeVersion,4);
      await assert.rejects(send('push',{event,exchangeVersion:3}),{status:412});
      await assert.rejects(send('push',{event,approvalHash:hash('wrong')}),{status:403});
      await assert.rejects(send('push',{event:{...event,kind:'contact'}}),{status:412});
      await assert.rejects(send('push',{event:{...event,expected:1}}),{status:409});
      assert.equal((await send('push',{event})).revision,1);
    }
    await send('changes',{after:0,limit:10});
  }
  assert.equal(new Set(reads.map(([area])=>area)).size,3);
  assert.deepEqual(reads.map(([,strict])=>strict),[false,true,true]);
  assert.deepEqual(pushes,[reads[2][0]]);
});

test('music and television approvals cannot imply one another or reuse a previous encrypted stream',async()=>{
  const areas=new Set();
  for(const v of [3,4,5,6]){
    const g=reviewedGroup(),owner=members[0].owner;
    g.review.exchangeVersion=v;
    if([4,6].includes(v))g.review.tvBookmarks=true;
    if([5,6].includes(v))g.review.musicBookmarks=true;
    for(const m of members)g.review.approvals[m.owner].enrollment=hash('package-'+v+m.owner);
    const make=group=>createProfileSync({groups:[group],now:()=>200,store:{cutoff:fakeCutoff,
      async changes(area,start,n,strict){assert.equal(strict,true);areas.add(area);return {records:[],next:0,more:false};}}});
    for(const key of ['tvBookmarks','musicBookmarks']){
      const bad=structuredClone(g);
      if(g.review[key])delete bad.review[key];else bad.review[key]=true;
      assert.throws(()=>make(bad));
      bad.review[key]='true';assert.throws(()=>make(bad));
    }
    const api=make(g),approvalHash=hash('package-'+v+owner);
    const pull=(version,proof)=>api.handle(owner,'changes',body(0,{exchangeVersion:version,approvalHash:proof,after:0,limit:10}));
    await pull(v,approvalHash);
    await assert.rejects(pull(v,hash('package-'+(v-1)+owner)),{status:403});
    await assert.rejects(pull(v===6?5:6,approvalHash),{status:412});
  }
  assert.equal(areas.size,4);
});

test('all 1024 scope combinations require exact review, enrollment and immutable field writes',async()=>{
  const flags=["tvBookmarks","musicBookmarks","contactDirectory","profilePreferences","reportSchedule","proposalText","patientLanguages","reportLanguages","learningPlan","lessonResets"],areas=new Set();
  for(let mask=0;mask<1024;mask++){
    const g=reviewedGroup(),v=mask+3;
    g.review.exchangeVersion=v;
    flags.forEach((f,i)=>{if(mask & (1<<i))g.review[f]=true;});
    for(const m of members)g.review.approvals[m.owner].enrollment=hash(v+m.owner);
    const make=group=>createProfileSync({groups:[group],now:()=>200,store:{cutoff:fakeCutoff,
      async push(area){areas.add(area);return {revision:1};}}});
    for(const f of flags){
      const bad=structuredClone(g);
      if(g.review[f])delete bad.review[f];else bad.review[f]=true;
      assert.throws(()=>make(bad));
    }
    const api=make(g);
    for(const [kind,bits] of Object.entries({contact:4,profile:8,reporting:16,favorite:3,proposal:32,language:64,reportLocale:128,plan:256,lessonReset:512,statistics:0})){
      const event=row('selection',0,kind);event.id=event.eventId;
      const push=extra=>api.handle(members[0].owner,'push',body(0,{event,exchangeVersion:v,approvalHash:hash(v+members[0].owner),...extra}));
      if(bits===0 || (mask & bits)){
        assert.equal((await push()).revision,1);
        await assert.rejects(push({event:{...event,expected:1}}),{status:409});
        await assert.rejects(push({approvalHash:hash(v+members[1].owner)}),{status:403});
      }else await assert.rejects(push(),{status:412});
    }
  }
  assert.equal(areas.size,1024);
});

test('unavailable first retirement cannot prevent later profiles from being retired',async()=>{
  const keys=[],floors=new Map();
  let outage=true;
  const store={async cutoff(scope,minimum){
    if(!keys.includes(scope))keys.push(scope);
    if(outage && keys[0]===scope)throw new Error('test partition unavailable');
    floors.set(scope,Math.max(floors.get(scope)??0,minimum));
    return floors.get(scope);
  }};
  const other={...group,id:'second',members:members.map((m,i)=>({...m,profile:'next'+i}))};
  const svc=createProfileSync({groups:[group,other].map(g=>({...g,retiredThrough:1})),store});
  await assert.rejects(svc.persistCutoffs(),{status:503});
  assert.equal(keys.length,2);
  assert.equal(floors.get(keys[1]),1);
  outage=false;
  await svc.persistCutoffs();
  assert.equal(floors.get(keys[0]),1);
  await assert.rejects(channel(createProfileSync({groups:[group],store}),0).changes(),{status:403});
});

test('retry a configured cutoff without a device request, including lost ack and shutdown',async()=>{
  const f=fixture(),old=f.restart(),api=f.restart([{...group,retiredThrough:1}]);
  const pending=new Map(),reports=[],delays=[];
  const opts={report:v=>reports.push(v),cancel:k=>pending.delete(k),schedule:(cb,ms)=>{
    assert.equal(pending.size,0);delays.push(ms);pending.set(1,cb);return 1;
  }};
  const tick=async()=>{const fn=pending.get(1);pending.clear();await fn();};
  f.offline(true);
  const stop=confirmRetirements(api,opts);
  await new Promise(resolve=>setImmediate(resolve));
  await assert.rejects(channel(api,0).changes(),{status:403});
  for(let i=0;i<7;i++)await tick();
  assert.deepEqual(delays,[1000,2000,4000,8000,16000,32000,60000,60000]);
  f.offline(false);f.lose();await tick();
  await assert.rejects(channel(old,0).changes(),{status:403});
  await tick();stop();
  assert.equal(pending.size,0);
  assert.deepEqual(reports,['PROFILE_RETIREMENT_NOT_CONFIRMED','PROFILE_RETIREMENT_CONFIRMED']);
  await assert.rejects(channel(f.restart(),1).changes(),{status:403});
  f.offline(true);
  const close=confirmRetirements(api,opts);
  await new Promise(resolve=>setImmediate(resolve));
  assert.equal(pending.size,1);
  close();assert.equal(pending.size,0);
});

test('Larger approved rosters retain one self and deny unlisted devices',async()=>{
  const all=Array.from({length:20},(_,i)=>({owner:hash('synthetic-'+i),role:'tablet',profile:'local'+i}));
  const api=createProfileSync({groups:[{id:'room',epoch:1,members:all}],store:{cutoff:async()=>0}});
  const req={profile:'local19',shared:'room',epoch:1};
  const r=await api.handle(all[19].owner,'binding',req);
  assert.equal(r.devices.length,20);
  assert.equal(r.devices.filter(d=>d.self).length,1);
  assert.equal(r.ready,false);
  await assert.rejects(api.handle(hash('not-enrolled'),'binding',req),{status:403});
});
