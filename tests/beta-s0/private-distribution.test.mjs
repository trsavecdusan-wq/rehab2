import {test} from 'node:test';
import {execFileSync} from 'node:child_process';
import {mkdtempSync,readFileSync,rmSync} from 'node:fs';
import {join} from 'node:path';
import {tmpdir} from 'node:os';
import {createServer,request} from 'node:https';
import {once} from 'node:events';
import assert from 'node:assert/strict';
import {generateKeyPairSync,sign,createHash} from 'node:crypto';
import {renderPrivateOffer as render,privateHandler,verifyInternalTransition} from '../../tools/private-distribution.mjs';

const hash=v=>createHash('sha256').update(v).digest('hex');
const approvalKey=generateKeyPairSync('ed25519'),rightsKey=generateKeyPairSync('ed25519');
function packet(data,context,key){
  const payload=JSON.stringify(data);
  const signature=sign(null,Buffer.from('NovaRehab/'+context+'/v1\n'+payload),key.privateKey).toString('base64url');
  return {payload,signature};
}
const bytes=Buffer.from('synthetic sample only'),artifact=hash(bytes),source='a'.repeat(40),
      certificate='b'.repeat(64),version='1.2.1098',code=11286;
const file={id:hash('fixture'),sha256:hash('example'),personal:false,modified:true};
const row={...file,owner:'example',source:'fixture',version:'1',territory:'example',proof:hash('receipt'),
  attribution:'example',attributionComplete:true,privateDistribution:true,reproduce:true,commercial:false,
  adapt:true,checkedAt:1,until:20};
function data(change={},rows=[row]){
  const rights=packet({artifact,rows},'rights',rightsKey);
  const offer={prior:hash('prior'),recovery:hash('undo'),from:1,until:20,channel:'private',approved:true,package:'com.rehab2',version,code,
    source,certificate,size:bytes.length,minSdk:21,sha256:artifact,rights:hash(rights.payload),...change};
  return {proofs:new Map([[hash('receipt'),Buffer.from('receipt')]]),rights,approval:packet(offer,'private-offer',approvalKey),approver:approvalKey.publicKey,
    reviewer:rightsKey.publicKey,inventory:[file],inspection:{certificate,signed:true,source,
      recoveryMetadata:true,minSdk:21,payloadCount:1,payloadDigest:hash(file.id+':'+file.sha256+'\n'),
      installed:['com.rehab2','1.2.1096',11284],installedSha256:hash('prior'),
      recovery:['com.rehab2','1.2.1096',11287],recoverySha256:hash('undo'),target:['com.rehab2',version,code],signedSha256:artifact},
      bytes,source,certificate,version,code,minSdk:21,lastCode:11284,now:10};
}
test('isolated SL and UK private page, no public address, keys, automatic install or publication',()=>{
  const output=render(data());
  assert.equal(output.published,false);assert.equal(output.approvedForInstall,false);
  assert.equal(output.html.split('href="'+output.link+'"').length,3);
  assert.match(output.html,/Завантажити/);assert.match(output.html,/Prenesi/);
  assert.doesNotMatch(output.html,/https?:|example|fixture|script|refresh|disabled/i);
});
test('hold on altered bytes, wrong pin, signature, public channel, replay, stale or insufficient rights',()=>{
  for(const change of [{approved:false},{channel:'public'},{code:11287},{size:0},{until:10},
      {certificate:hash('other')},{rights:hash('other')},{version:'1.2.1094'}])assert.throws(()=>render(data(change)));
  for(const change of [{bytes:Buffer.alloc(bytes.length)},{lastCode:11286},{source:'c'.repeat(40)},
      {reviewer:approvalKey.publicKey},{inventory:[]},{inventory:[file,file]},{inspection:{signed:false}},
      {approval:{...data().approval,payload:'{}'}}])assert.throws(()=>render({...data(),...change}));
  for(const change of [{personal:true},{privateDistribution:false},{reproduce:false},{until:19},
      {proof:''},{adapt:false},{attributionComplete:false},{sha256:hash('other')}])
    assert.throws(()=>render(data({},[{...row,...change}])));
});
test('rights cover every verified entry including modification state and SDK',()=>{
  const input=data();
  for(const change of [{payloadCount:2},{payloadDigest:hash('subset')},{minSdk:30},
      {recovery:['com.rehab2','1.2.1094',11287]},{installedSha256:artifact}])
    assert.throws(()=>render({...input,inspection:{...input.inspection,...change}}));
  assert.throws(()=>render({...input,inventory:[{...file,modified:false}]}));
});
test('private route checks authorization separately on HTTPS page and file and after expiry',async()=>{
  let authorized=true,now=10;
  const deviceReview=hash('individual-rehearsal');
  const input={...data({deviceReview}),deviceReview};
  assert.throws(()=>privateHandler({...input,deviceReview:hash("different")},()=>true,()=>10));
  const handler=privateHandler(input,(req,scope)=>{
    assert.equal(scope.deviceReview,deviceReview);
    assert.equal(scope.artifact,artifact);assert.equal(scope.prior,hash('prior'));
    if(req.expire)now=20;
    return authorized;
  },()=>now);
  const get=async(url,params={})=>{
    const headers={},res={statusCode:200,setHeader(k,v){headers[k]=v},end(body){this.body=body}};
    await handler({method:'GET',socket:{encrypted:true},url,...params},res);
    assert.equal(headers['Cache-Control'],'private, no-store');
    return res;
  };
  const path='/'+render(input).link;
  assert.match((await get('/')).body,/Prenesi/);
  assert.deepEqual((await get(path)).body,bytes);
  authorized=false;
  assert.equal((await get(path)).statusCode,404);
  authorized=true;
  for(const req of [{socket:{}},{url:path+'?ticket=wrong'},{method:'POST'},{expire:true}])
    assert.equal((await get(path,req)).statusCode,404);
  assert.equal((await get('/')).statusCode,404);
});
test('internal migration separates upload, delivered signer, code and authorization',()=>{
  const upload=hash('upload');
  function verify(mods={}){
    const from={package:'com.rehab2',certificate,artifact,code,signed:true,debug:false,channel:'private'};
    const to={...from,code:code+2,artifact:hash('next'),channel:'internal',upload,policyChecked:true,recoveryChecked:true,...mods};
    const privateInstall=packet(from,'installed-inspection',rightsKey);
    const delivery=packet(to,'delivered-inspection',rightsKey);
    const review=packet({from:1,until:20,channel:'internal',approved:true,privateSource:true,certificate,upload,
      origin:hash(privateInstall.payload),target:hash(delivery.payload)},'internal-transition',approvalKey);
    return verifyInternalTransition({review,privateInstall,delivery,now:10,
      sourceKey:rightsKey.publicKey,releaseKey:approvalKey.publicKey});
  }
  assert.equal(verify().compatible,true);
  for(const change of [{certificate:upload},{code},{code:code+1},{artifact},{signed:false},{debug:true},
      {policyChecked:false},{channel:'public'},{recoveryChecked:false}])assert.throws(()=>verify(change));
});

test('proof bytes and both ends of a recovery path must match independent approvals',()=>{
  for(const proofs of [undefined,new Map(),new Map([[hash('receipt'),Buffer.from('other')]])]){
    assert.throws(()=>render({...data(),proofs}));
  }
  const deviceReview=hash('rehearsal');
  for(const change of [{prior:hash('other')},{recovery:hash('another')}]){
    const input={...data({deviceReview,...change}),deviceReview};
    assert.throws(()=>privateHandler(input,()=>true,()=>10));
  }
});

test('loopback TLS: a page is not a grant to fetch the package after revocation',async t=>{
  const dir=mkdtempSync(join(tmpdir(),'rehab-dist-'));
  t.after(()=>rmSync(dir,{recursive:true,force:true}));
  const key=join(dir,'tls.key'), cert=join(dir,'tls.pem');
  execFileSync('openssl',['req','-x509','-newkey','ec','-pkeyopt','ec_paramgen_curve:prime256v1',
    '-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=IP:127.0.0.1',
    '-keyout',key,'-out',cert],{stdio:'ignore'});
  const deviceReview=hash('rehearsal'),recoveryDifference=hash('reviewed diff');
  const version='1.2.1100',code=11288;
  const input={...data({deviceReview,recoveryDifference,version,code}),deviceReview,version,code};
  input.inspection.target=['com.rehab2',version,code];
  input.inspection.recovery[2]=code+1;
  assert.throws(()=>privateHandler(input,()=>true,()=>10));
  input.inspection.recoveryDifference=recoveryDifference;
  let active=true;
  const handler=privateHandler(input,(req,scope)=>active&&req.headers.authorization==='Bearer fixture' &&
    scope.deviceReview===deviceReview,()=>10);
  const server=createServer({key:readFileSync(key),cert:readFileSync(cert)},handler);
  server.listen(0,'127.0.0.1');await once(server,'listening');
  t.after(async()=>{const end=once(server,'close');server.close();await end});
  const get=(path,auth=true)=>new Promise((resolve,reject)=>{
    const req=request({hostname:'127.0.0.1',port:server.address().port,path,ca:readFileSync(cert),
        agent:false,headers:auth?{authorization:'Bearer fixture'}:{}},res=>{
      const parts=[];res.on('data',v=>parts.push(v));res.on('error',reject);
      res.on('end',()=>resolve([res.statusCode,Buffer.concat(parts),res.headers]));
    });
    req.on('error',reject);req.end();
  });
  assert.equal((await get('/',false))[0],404);
  const [status,page]=await get('/');
  assert.equal(status,200);
  const path='/'+page.toString().match(/href="(artifacts\/[^"]+)"/)[1];
  const [downloadStatus,apk,headers]=await get(path);
  assert.equal(downloadStatus,200);assert.equal(hash(apk),artifact);assert.match(headers['cache-control'],/no-store/);
  active=false;
  assert.equal((await get(path))[0],404);
});
