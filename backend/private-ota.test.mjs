import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';
import {createBackend} from './server.mjs';
import {privateOta} from './private-ota.mjs';
const hash=v=>createHash('sha256').update(v).digest('hex');
const original=hash('original'), apk='fake regular payload', secret='fixture'.repeat(6);
const repo='trsavecdusan-wq/novarehab-trial', tag='beta-11290-from-11288';
const proof=JSON.stringify({installed:['com.rehab2','1.2.1100',11288],installedSha256:original,
  target:['com.rehab2','1.2.1102',11290],recovery:['com.rehab2','1.2.1100',11291],
  signed:true,certificate:'b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b',
  recoveryMetadata:true,signedSha256:hash(apk),recoverySha256:hash('undo')});
const input={version:'1.2.1100',from:11288,profile:'fixture',original}, receipt=hash(proof);
const feed=JSON.stringify([{tag_name:'v1.2.1102',draft:false,prerelease:false,
  body:'VERSION_NAME=1.2.1102\nVERSION_CODE=11290\nORIGIN_CODE=11288',
  assets:[{name:'rehab-release.apk',browser_download_url:'https://github.com/'+repo+'/releases/download/'+tag+'/rehab-release.apk',digest:'sha256:'+hash(apk)}]}]);
test('pilot current state requires the exact source, device and digest and never grants bytes',async()=>{
  const s=setup(),id=hash(secret),key=hash('rehab-ota-v1:'+id);
  const request={...input,version:'1.2.1108',from:11296};
  s.cfg.NR_OTA_GRANTS=JSON.stringify({[key]:{mode:'current',from:11296,original}});
  assert.deepEqual(await s.updates(id,request,false),{status:'current',from:11296,original});
  for(const delta of [{from:11294},{original:hash('wrong')},{version:'1.2.1106'},{mode:'recovery'}])
    await assert.rejects(s.updates(id,{...request,...delta},false),{status:403});
  await assert.rejects(s.updates(id,request,true),{status:403});
  await assert.rejects(s.updates(hash('other-device'),request,false),{status:403});
  assert.equal(s.addresses.length,0);
});
test('after installation only verified regular bytes receive current and no replay',async()=>{
  const s=setup(),id=hash(secret),req={...input,from:11290,version:'1.2.1102',original:hash(apk)};
  assert.deepEqual(await s.updates(id,req,false),{status:'current',from:req.from,original:req.original});
  await assert.rejects(s.updates(id,{...req,receipt},true),{status:403});
  await assert.rejects(s.updates(id,{...req,original},false));
  s.rel.draft=true;
  await assert.rejects(s.updates(id,req,false));
});
function setup(){
  const target={full_name:repo,owner:{id:275805248},id:1504841338,private:true,visibility:'private'};
  const rel={tag_name:tag,draft:false,prerelease:true,published_at:'2026-01-01',assets:
    [['package.json',proof],['private-ota.json',feed],['rehab-release.apk',apk],['recovery-only.apk','undo']]
     .map(([name,v],i)=>({id:i+1,name,state:'uploaded',digest:'sha256:'+hash(v),size:v.length}))};
  const cfg={NR_OTA_READ:'test-read'.repeat(5)}, addresses=[];
  function allow(...tokens){cfg.NR_OTA_GRANTS=JSON.stringify(Object.fromEntries(tokens.map(t=>
    [hash('rehab-ota-v1:'+hash(t)),{from:11288,to:11290,receipt}])));}
  allow(secret);
  const state={cfg,rel,target,allow,addresses,host:'release-assets.githubusercontent.com'};
  const fetcher=async(url,o)=>{
    addresses.push(String(url));
    if(url instanceof URL){
      assert.equal(o.headers,undefined);assert.equal(url.host,'release-assets.githubusercontent.com');
      return new Response(apk);
    }
    assert.equal(o.headers.Authorization,'Bearer '+cfg.NR_OTA_READ);
    assert.equal(o.redirect,'manual');
    if(url.endsWith(repo))return Response.json(target);
    if(url.endsWith('/tags/'+tag))return Response.json(rel);
    if(url.endsWith('/assets/1'))return new Response(proof);
    if(url.endsWith('/assets/4'))return new Response('undo');
    if(url.endsWith('/assets/3'))return new Response(null,{status:302,headers:{location:'https://'+state.host+'/temporary'}});
    throw Error('unexpected asset');
  };
  state.updates=privateOta({config:cfg,fetcher});return state;
}
test('only the authorized, approved, exact-origin pair can reach the regular installer',async t=>{
  const state=setup(),store={get:async()=>({contacts:{}}),put:async()=>{}};
  const calls=createCalls({store,updates:state.updates});
  const server=createBackend({deviceHashes:[hash(secret)],calls});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));t.after(()=>server.close());
  const post=async(path,data)=>fetch('http://127.0.0.1:'+server.address().port+'/v1/calls/'+path,
    {method:'POST',headers:{Authorization:'Bearer '+secret},body:JSON.stringify(data)});
  const r=await post('privateUpdate',input);
  assert.deepEqual(await r.json(),{from:11288,to:11290,version:'1.2.1102',original,sha256:hash(apk),size:apk.length,receipt});
  assert.equal((await post('privateApk',input)).status,403);
  const delivered=await post('privateApk',{...input,receipt});
  assert.equal(await delivered.text(),apk);assert.equal(delivered.headers.get('cache-control'),'private, no-store');
  assert.ok(!state.addresses.some(a=>a.endsWith('/assets/4')));
  state.allow();assert.equal((await post('privateApk',{...input,receipt})).status,403);
});
test('four independent grants, approved phone, revoke and foreign device isolation',async()=>{
  const {updates,allow}=setup(),records=new Map(),api=createCalls({updates,store:{
    get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))}});
  await api('configure',{contact:'c',outgoing:true,incoming:true},secret,true);
  const {invite}=await api('invite',{contact:'c'},secret,true);
  const phone=hash(secret)+'.'+'a'.repeat(64);
  await api('claim',{invite,secret:'a'.repeat(64)},phone,false);
  await assert.rejects(api('privateUpdate',input,phone,false),{status:403});
  const devices=[secret,phone,'extra1','extra2'];allow(...devices);
  for(const d of devices)assert.equal((await updates(hash(d),input,false)).to,11290);
  assert.equal((await api('privateUpdate',input,phone,false)).to,11290);
  await api('revoke',{contact:'c'},secret,true);
  await assert.rejects(api('privateApk',{...input,receipt},phone,false),{status:401});
});
test('fail closed on changed baseline, unpublished or public release, wrong receipt, missing recovery, CDN substitution',async()=>{
  for(const change of [s=>s.target.private=false,s=>s.rel.draft=true,s=>s.rel.assets.pop(),
    s=>s.rel.assets[2].digest='sha256:'+hash('undo'),s=>s.rel.assets[1].size++,
    s=>s.rel.assets[0].digest='sha256:'+hash('foreign'),s=>s.host='untrusted.invalid']){
    const s=setup();change(s);await assert.rejects(s.updates(hash(secret),{...input,receipt},true));
    assert.ok(!s.addresses.some(x=>x.startsWith('https://untrusted.invalid/')));
  }
  for(const change of [{original:hash('changed')},{from:11289},{version:'1.2.858'},{receipt:hash('other')}]){
    await assert.rejects(setup().updates(hash(secret),{...input,receipt,...change},true));
  }
});

test('recovery requires a distinct expiring grant, installed regular digest and matching receipt',async()=>{
  const s=setup(),id=hash(secret),key=hash('rehab-ota-v1:'+id);
  const rescue={...input,from:11290,version:'1.2.1102',original:hash(apk),mode:'recovery'};
  const authorize=until=>{s.cfg.NR_OTA_GRANTS=JSON.stringify({[key]:{mode:'recovery',from:11288,to:11290,receipt,until}})};
  await assert.rejects(s.updates(id,rescue,false),{status:403});
  for(const time of [Date.now()-1,Date.now()+90000000]){
    authorize(time);await assert.rejects(s.updates(id,rescue,false),{status:403});
  }
  authorize(Date.now()+3600000);
  await assert.rejects(s.updates(id,input,false),{status:403});
  await assert.rejects(s.updates(id,{...rescue,original},false));
  await assert.rejects(s.updates(id,rescue,true),{status:403});
  assert.deepEqual(await s.updates(id,rescue,false),{from:11290,to:11291,version:'1.2.1100',
    original:hash(apk),sha256:hash('undo'),size:4,receipt,recoveryFrom:11288});
  const stream=await s.updates(id,{...rescue,receipt},true);
  await assert.rejects(s.updates(id,rescue,false),{status:429});
  const {PassThrough}=await import('node:stream');
  const response=new PassThrough();response.writeHead=()=>{};let data='';
  response.on('data',x=>{data+=x});await stream(response);assert.equal(data,'undo');
  assert.equal((await s.updates(id,rescue,false)).to,11291);
});
