import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createCalls} from './call-test-fixture.mjs';
import {createBackend} from './server.mjs';
import {privateOta} from './private-ota.mjs';
const hash=v=>createHash('sha256').update(v).digest('hex');
const original=hash('original'), apk='fake regular payload', secret='fixture'.repeat(6);
for(const [from,to,source,version] of [[11296,11298,'1.2.1108','1.2.1110'],[11300,11302,'1.2.1112','1.2.1114']]){
const repo='trsavecdusan-wq/novarehab-trial', tag=`beta-${to}-from-${from}`;
const proof=JSON.stringify({installed:['com.rehab2',source,from],installedSha256:original,
  target:['com.rehab2',version,to],recovery:['com.rehab2',source,to+1],
  signed:true,certificate:'b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b',
  recoveryMetadata:true,signedSha256:hash(apk),recoverySha256:hash('undo')});
const input={version:source,from:from,profile:'fixture',original}, receipt=hash(proof);
const feed=JSON.stringify([{tag_name:'v'+version,draft:false,prerelease:false,
  body:`VERSION_NAME=${version}\nVERSION_CODE=${to}\nORIGIN_CODE=${from}`,
  assets:[{name:'rehab-release.apk',browser_download_url:'https://github.com/'+repo+'/releases/download/'+tag+'/rehab-release.apk',digest:'sha256:'+hash(apk)}]}]);
function setup(){
  const target={full_name:repo,owner:{id:275805248},id:1504841338,private:true,visibility:'private'};
  const rel={tag_name:tag,draft:false,prerelease:true,published_at:'2026-01-01',assets:
    [['package.json',proof],['private-ota.json',feed],['rehab-release.apk',apk],['recovery-only.apk','undo']]
     .map(([name,v],i)=>({id:i+1,name,state:'uploaded',digest:'sha256:'+hash(v),size:v.length}))};
  const cfg={NR_OTA_READ:'test-read'.repeat(5)}, addresses=[];
  function allow(...tokens){cfg.NR_OTA_GRANTS=JSON.stringify(Object.fromEntries(tokens.map(t=>
    [hash('rehab-ota-v1:'+hash(t)),{from,to,receipt}])));}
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
test(`Pilot from ${from} to ${to}, current status and grant withdrawal`,async t=>{
  const state=setup(),store={get:async()=>({contacts:{}}),put:async()=>{}};
  const calls=createCalls({store,updates:state.updates});
  const server=createBackend({deviceHashes:[hash(secret)],calls});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));t.after(()=>server.close());
  const post=async(path,data)=>fetch('http://127.0.0.1:'+server.address().port+'/v1/calls/'+path,
    {method:'POST',headers:{Authorization:'Bearer '+secret},body:JSON.stringify(data)});
  const r=await post('privateUpdate',input);
  assert.deepEqual(await r.json(),{from,to,version,original,sha256:hash(apk),size:apk.length,receipt});
  assert.equal((await post('privateApk',input)).status,403);
  const delivered=await post('privateApk',{...input,receipt});
  assert.equal(await delivered.text(),apk);assert.equal(delivered.headers.get('cache-control'),'private, no-store');
  assert.ok(!state.addresses.some(a=>a.endsWith('/assets/4')));
  const installed=await post('privateUpdate',{...input,from:to,version,original:hash(apk)});
  assert.deepEqual(await installed.json(),{status:'current',from:to,original:hash(apk)});
  const wrong=await post('privateUpdate',{...input,from:11280,version:'1.2.1092'});
  assert.equal(wrong.status,403);
  state.allow();assert.equal((await post('privateApk',{...input,receipt})).status,403);
});
test(`${version} rollback to ${source} requires separate time-limited authorization for ${to+1}`,async()=>{
  const s=setup(),id=hash(secret),key=hash('rehab-ota-v1:'+id);
  const rescue={...input,from:to,version,original:hash(apk),mode:'recovery'};
  const authorize=until=>{s.cfg.NR_OTA_GRANTS=JSON.stringify({[key]:{mode:'recovery',from,to,receipt,until}})};
  await assert.rejects(s.updates(id,rescue,false),{status:403});
  for(const time of [Date.now()-1,Date.now()+90000000]){
    authorize(time);await assert.rejects(s.updates(id,rescue,false),{status:403});
  }
  authorize(Date.now()+3600000);
  await assert.rejects(s.updates(id,input,false),{status:403});
  await assert.rejects(s.updates(id,{...rescue,original},false));
  await assert.rejects(s.updates(id,rescue,true),{status:403});
  assert.deepEqual(await s.updates(id,rescue,false),{from:to,to:to+1,version:source,
    original:hash(apk),sha256:hash('undo'),size:4,receipt,recoveryFrom:from});
  const stream=await s.updates(id,{...rescue,receipt},true);
  await assert.rejects(s.updates(id,rescue,false),{status:429});
  const {PassThrough}=await import('node:stream');
  const response=new PassThrough();response.writeHead=()=>{};let data='';
  response.on('data',x=>{data+=x});await stream(response);assert.equal(data,'undo');
  assert.equal((await s.updates(id,rescue,false)).to,to+1);
});

test(`Approved phone can retry a broken ${version} transfer and is isolated after revocation`,async()=>{
  const {updates,allow}=setup(),records=new Map(),api=createCalls({updates,store:{
    get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))}});
  await api('configure',{contact:'c',outgoing:true,incoming:true},secret,true);
  const {invite}=await api('invite',{contact:'c'},secret,true);
  const phone=hash(secret)+'.'+'a'.repeat(64);
  await api('claim',{invite,secret:'a'.repeat(64)},phone,false);
  await assert.rejects(api('privateUpdate',input,phone,false),{status:403});
  allow(secret,phone);
  assert.equal((await api('privateUpdate',input,phone,false)).to,to);
  const get=()=>api('privateApk',{...input,receipt},phone,false);
  const {Writable,PassThrough}=await import('node:stream');
  const broken=new Writable({write(chunk,enc,next){next(Error('interrupted'));}});
  broken.writeHead=()=>{};
  await assert.rejects((await get())(broken),/interrupted/);
  const retry=new PassThrough();retry.writeHead=()=>{};let data='';
  retry.on('data',x=>{data+=x});await (await get())(retry);
  assert.equal(hash(data),hash(apk));
  await api('revoke',{contact:'c'},secret,true);
  await assert.rejects(get(),{status:401});
  assert.equal((await updates(hash(secret),input,false)).to,to);
});
}
