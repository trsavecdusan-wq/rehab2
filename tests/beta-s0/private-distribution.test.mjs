import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,sign,createHash} from 'node:crypto';
import {renderPrivateOffer as render} from '../../tools/private-distribution.mjs';

const hash=v=>createHash('sha256').update(v).digest('hex');
const approvalKey=generateKeyPairSync('ed25519'),rightsKey=generateKeyPairSync('ed25519');
function packet(data,context,key){
  const payload=JSON.stringify(data);
  const signature=sign(null,Buffer.from('NovaRehab/'+context+'/v1\n'+payload),key.privateKey).toString('base64url');
  return {payload,signature};
}
const bytes=Buffer.from('synthetic sample only'),artifact=hash(bytes),source='a'.repeat(40),
      certificate='b'.repeat(64),version='1.2.1098',code=11286;
const file={id:'fixture',sha256:hash('example'),personal:false,modified:true};
const row={...file,owner:'example',source:'fixture',version:'1',territory:'example',proof:hash('receipt'),
  attribution:'example',attributionComplete:true,privateDistribution:true,reproduce:true,commercial:false,
  adapt:true,checkedAt:1,until:20};
function data(change={},rows=[row]){
  const rights=packet({artifact,rows},'rights',rightsKey);
  const offer={from:1,until:20,channel:'private',approved:true,package:'com.rehab2',version,code,
    source,certificate,size:bytes.length,minSdk:21,sha256:artifact,rights:hash(rights.payload),...change};
  return {rights,approval:packet(offer,'private-offer',approvalKey),approver:approvalKey.publicKey,
    reviewer:rightsKey.publicKey,inventory:[file],inspection:{certificate,signed:true,source,
      recoveryMetadata:true,target:['com.rehab2',version,code],signedSha256:artifact},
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
