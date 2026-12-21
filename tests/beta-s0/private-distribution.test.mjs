import {test} from 'node:test';
import {execFileSync} from 'node:child_process';
import {mkdtempSync,readFileSync,rmSync,writeFileSync,mkdirSync} from 'node:fs';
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

import {xiaomiHandler} from '../../tools/private-xiaomi.mjs';

// Exercise the actual Python -> JS boundary with disposable synthetic receipts.
function inspectRemote(inspection,subject,installationBinding,originVersion){
  const root=mkdtempSync(join(tmpdir(),'rehab-intake-'));
  try{
    const device='Xiaomi 11T Pro', dir=join(root,device);
    mkdirSync(dir);
    const save=(name,value)=>{
      const data=JSON.stringify(value);
      writeFileSync(join(dir,name+'.json'),data);
      return hash(data);
    };
    const file='12345678-1234-4567-8123-123456789abc.rhb';
    const backup=hash('test only'),reader=hash('reader');
    writeFileSync(join(dir,file),'test only');
    const {signedSha256:candidate,recoverySha256:recovery,recoveryDifference,installedSha256:original}=inspection;
    const time=Math.floor(Date.now()/1000);
    const review=save('rehearsal',{device,subject,installationBinding,backup,candidate,original,recovery,recoveryDifference,
      packageReceipt:save('package',{...inspection,restored:false,approvedForInstall:false,staged:hash('stage')}),
      backupReceipt:save('result',{file,status:'VERIFIED_ENCRYPTED_BACKUP',sourceVersionCode:String(inspection.installed[2]),
        candidateHash:candidate,readerHash:reader,sha256:backup,bytes:'9',files:'1'}),
      observedApk:original,observedCode:inspection.installed[2],observedSigner:inspection.certificate,
      liveCheckedAt:time-2,verifiedAt:time-1,expiresAt:time+60,
      stationVerified:true,authorizedSession:true,recoveryPayloadVerified:true,settingsCompared:true,
      offDeviceCopy:true,sourceRechecked:true,storageSufficient:true,privateChannel:true,noUsb:true,
      remoteConfirmation:true,protectedRemoteRunner:true,codeReservationChecked:true,privateSigningApproved:true,
      contentRightsVerified:true,noIdentityReplacement:true,noLocalWorkstation:true,keyAvailable:true,
      liveBindingAfterUpgrade:true,liveBindingAfterRecovery:true,legacyDataComparedAfterRecovery:true,
      restoredSeparately:true,externalVerified:true,interruptionSafe:true,outOfSpaceSafe:true,
      contentCompared:true,identityChecked:true});
    save('expected',{subject,installationBinding,candidate,recovery,recoveryDifference,review,reader});
    return JSON.parse(execFileSync('python3',['tools/check_beta_evidence.py','--candidate','1100',
      '--reviewed-source',inspection.source,'remote-'+originVersion,join(dir,'expected.json'),root],{encoding:'utf8'}));
  }finally{rmSync(root,{recursive:true,force:true})}
}

for (const [originVersion,lastCode,prior] of [
  ['858',11046,'4b3316f79443a435db291c885b3d46d2634faec44d29587869d8ff30bcb5f595'],
  ['868',11056,'095fa1d122cb80d7fa91db755b234305792970a165048eeaf1c275493a73279f']
]) test('Xiaomi from '+originVersion+': bind source, user, device, page and download separately',async()=>{
  const old='1.2.'+originVersion;
  const certificate='b253edef6ab6de917e70961c65d4d8b3cbc4727cbab109c6e9319e521583c51b';
  const source='1f3d84f73c22f4e82ffe8f071a0dadab63ce4ab3';
  const version='1.2.1100',code=11288;
  const installationBinding=hash('installation'),subject=hash('recipient');
  const recovery=hash('undo'),recoveryDifference=hash('reviewed-delta');
  const input={...data(),certificate,source,version,code,lastCode};
  Object.assign(input.inspection,{source,certificate,installed:['com.rehab2',old,lastCode],
    installedSha256:prior,target:['com.rehab2',version,code],recovery:['com.rehab2',old,11289],
    recoveryDifference});
  const review=inspectRemote(input.inspection,subject,installationBinding,originVersion);
  assert.equal(review.originSha256,prior);
  assert.equal(review.originCode,lastCode);
  const {deviceReview,checkedAt:base}=review;
  const from=base+1,until=base+20;
  const offer=data({deviceReview,installationBinding,subject,prior,recovery,recoveryDifference,
    certificate,source,version,code,from,until},[{...row,until}]);
  Object.assign(input,{deviceReview,approval:offer.approval,rights:offer.rights});
  const origin='https://private.invalid', token=Buffer.alloc(32,23).toString('base64url');
  const grant={active:true,subject,installationBinding,deviceReview,artifact,prior,recovery,
    audience:origin,validFrom:base+2,expiresAt:base+18,view:true,download:true};
  let current=grant, now=base+10;
  const config={origin,clock:()=>now,review,sessionLookup:async key=>key===hash(token)?current:null};
  assert.throws(()=>xiaomiHandler({...input,lastCode:lastCode===11046?11056:11046},config));
  const handler=xiaomiHandler(input,config);
  for(const delta of [{consistent:false},{originSha256:hash('wrong archive')},{originCode:0},{installationBinding:hash('another phone')},{expiresAt:until-1},
      {candidate:hash('different')},{recovery:hash('other')},{fleetApproved:true},
      {subject:hash('different')},{subject:undefined},{minSdk:23},{payloadCount:2},{expiresAt:base+900001},
      {payloadDigest:hash('other')},{recoveryDifference:hash('other')},{physicallyVerified:true}]){
    assert.throws(()=>xiaomiHandler(input,{...config,review:{...review,...delta}}));
  }
  const cookie='__Host-rehab='+token;
  const ota=xiaomiHandler(input,{...config,privateOta:true});
  let body;
  async function get(url,headers={},serve=handler){
    const res={statusCode:200,setHeader(){},end(body){this.body=body}};
    await serve({method:'GET',socket:{encrypted:true},url,headers:{host:'private.invalid',cookie,...headers}},res);
    body=res.body;
    if(res.statusCode!==200)assert.equal(res.body,undefined);
    return res.statusCode;
  }
  const path='/artifacts/'+artifact+'/rehab.apk';
  assert.equal(await get('/'),200);
  assert.equal(await get(path),200);
  const listing='/private-ota.json';
  assert.equal(await get(listing),404);
  assert.equal(await get(listing,{},ota),200);
  assert.deepEqual(JSON.parse(body),[{tag_name:'v1.2.1100',draft:false,prerelease:false,
    body:'VERSION_NAME=1.2.1100\nVERSION_CODE=11288\nORIGIN_CODE='+lastCode,
    assets:[{name:'rehab-release.apk',browser_download_url:origin+path,digest:'sha256:'+artifact}]}]);
  assert.equal(await get(path,{},ota),200);
  assert.equal(hash(body),artifact);
  assert.equal(await get(listing+'?token=fixture',{},ota),404);
  assert.equal(await get('/recovery-only.apk',{},ota),404);
  assert.equal(await get('/?access=fixture'),404);
  for(const h of [{cookie:''},{cookie:cookie+'; '+cookie},{host:'example.org'},{origin:'https://example.org'},
      {'sec-fetch-site':'cross-site'},{authorization:'Bearer fixture'},{range:'bytes=0-4'}]){
    assert.equal(await get(path,h),404);
    assert.equal(await get(listing,h,ota),404);
  }
  for(const field of ['subject','installationBinding','artifact','prior','recovery','deviceReview','audience']){
    current={...grant,[field]:hash('other')};
    assert.equal(await get(path),404);
  }
  current={...grant,view:false};
  assert.equal(await get(listing,{},ota),404);
  current={...grant,download:false};
  assert.equal(await get(listing,{},ota),200);
  assert.equal(await get(path,{},ota),404);
  assert.equal(await get('/'),200);
  assert.equal(await get(path),404);
  current={...grant,active:false};
  assert.equal(await get(listing,{},ota),404);
  assert.equal(await get(path),404);
  current=grant;now=base+18;
  assert.equal(await get(listing,{},ota),404);
  assert.equal(await get(path),404);
});
