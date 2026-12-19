import test from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createBackend} from './server.mjs';
import {createCallReviewer,createCallTranscriber,createDraftIllustrator} from './call-transcript.mjs';

const token='synthetic-observation-'.repeat(3),owner=createHash('sha256').update(token).digest('hex');
const jpeg=Buffer.from([255,216,255,217]).toString('base64');
const wav=Buffer.alloc(364);
wav.write('RIFF');wav.writeUInt32LE(356,4);wav.write('WAVEfmt ',8);
wav.writeUInt32LE(16,16);wav.writeUInt16LE(1,20);wav.writeUInt16LE(1,22);
wav.writeUInt32LE(16000,24);wav.writeUInt32LE(32000,28);wav.writeUInt16LE(2,32);
wav.writeUInt16LE(16,34);wav.write('data',36);wav.writeUInt32LE(320,40);
const inputs={
 audio:{startMs:0,endMs:10,wav:wav.toString('base64'),appSpeechOverlap:false},
 camera:{startMs:0,endMs:1000,frames:[jpeg,jpeg,jpeg]}
};

for(const kind of Object.keys(inputs))for(const stop of ['stop','replace','expiry','late result']){
 test('Observation '+kind+' discards work after '+stop,{timeout:6000},async t=>{
  let time=100000,dispatched=0,reserved=0;
  const entered=Promise.withResolvers(),resume=Promise.withResolvers();
  const usage={reserve:async()=>{
   reserved++;
   if(stop!=='late result'){entered.resolve();await resume.promise;}
  }};
  const server=createBackend({deviceHashes:[owner],apiKey:'synthetic',now:()=>time,usage,fetcher:async()=>{
   dispatched++;entered.resolve();await resume.promise;
   return {ok:true,json:async()=>({text:'fictional',output:[{content:[{type:'output_text',text:'{"event":"no_clear_event","uncertainty":true}'}]}]})};
  }});
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  t.after(()=>{resume.resolve();server.closeAllConnections();server.close();});
  const base='http://127.0.0.1:'+server.address().port+'/v1/sessions';
  const send=(suffix,key,data)=>fetch(base+suffix,{method:data?'POST':'DELETE',
    headers:{authorization:'Bearer '+key,'content-type':'application/json'},body:JSON.stringify(data)});
  const open=()=>send('',token,{consent:true,microphone:true,camera:true,language:'uk',replace:true});
  const session=await (await open()).json();
  const path='/'+session.id;
  const result=send(path+'/'+kind,session.token,inputs[kind]);
  await Promise.race([entered.promise,result.then(r=>{throw Error('premature return '+r.status)})]);
  if(stop==='stop')assert.equal((await send(path,session.token)).status,200);
  else if(stop==='replace')assert.equal((await open()).status,201);
  else time+=1800000;
  resume.resolve();
  const response=await result;
  assert.equal(response.status,410);
  assert.deepEqual(await response.json(),{error:'Session stopped'});
  assert.equal(reserved,1);
  assert.equal(dispatched,stop==='late result'?1:0);
  assert.equal((await send(path+'/'+kind,session.token,inputs[kind])).status,401);
 });
}

for(const kind of ['audio','image','review'])test('Call '+kind+' checks cancellation before and after cost reservation',async()=>{
 for(const when of ['before','during']){
  const controller=new AbortController(),signal=controller.signal;
  let reserved=0,sent=0;
  const options={apiKey:'synthetic',usage:{reserve:async()=>{reserved++;controller.abort();}},fetcher:async()=>{sent++;throw Error('unexpected dispatch')}};
  if(when==='before')controller.abort();
  const action=kind==='audio'?createCallTranscriber(options)({owner,wav,language:'sl',signal}):
   kind==='image'?createDraftIllustrator(options)('synthetic',signal,owner):
   createCallReviewer(options)({owner,rows:[{text:'synthetic'}],catalog:[],signal});
  await assert.rejects(action,{name:'AbortError'});
  assert.equal(sent,0);
  assert.equal(reserved,when==='before'?0:1);
 }
});
