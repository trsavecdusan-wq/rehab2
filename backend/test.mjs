// HTTP contract tests. Provider responses below are explicitly simulated, not an AI/camera validation.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {createHash} from 'node:crypto';
import {createBackend} from './server.mjs';
import './ai-usage.test.mjs';
import './delivery.test.mjs';
import './profile-sync.test.mjs';
import './cleanup.test.mjs';
import './gmail.test.mjs';
import './mail-ledger.test.mjs';
const token='a'.repeat(64), other='b'.repeat(64), hash=x=>createHash('sha256').update(x).digest('hex');
test('public pages use a single requested language and never loosen API authentication',async()=>{
 const server=createBackend({deviceHashes:[],apiKey:''});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const base=`http://127.0.0.1:${server.address().port}`;
 try{
  for(const path of ['/','/privacy','/terms','/call'])for(const language of ['sl','uk']){
   const r=await fetch(base+path+'?lang='+language,{headers:{'accept-language':language==='sl'?'uk':'sl'}});
   assert.equal(r.status,200);assert.equal(r.headers.get('content-language'),language);
   assert.equal(r.headers.get('referrer-policy'),'no-referrer');assert.equal(r.headers.get('vary'),'Accept-Language');
   const html=await r.text();assert.match(html,new RegExp('<html lang="'+language+'">'));assert.doesNotMatch(html,/undefined|MISSING_TRANSLATION/);
   const body=html.replace(/<nav[\s\S]*?<\/nav>/g,'').replace(/<script>[\s\S]*?<\/script>/g,'');
   if(language==='sl')assert.doesNotMatch(body,/[А-Яа-яІіЇїЄєҐґ]/);
   else {assert.match(body,/[А-Яа-яІіЇїЄєҐґ]/);assert.doesNotMatch(body,/Skrbnik|Zasebnost|POVEŽI|Povabilo/);}
  }
  const implicit=await fetch(base+'/call',{headers:{'accept-language':'uk-UA,sl;q=0.8'}});assert.equal(implicit.headers.get('content-language'),'uk');
  for(const path of ['/v1/health?lang=uk','/v1/delivery/report?lang=sl','/privacy/../v1/sessions?lang=uk'])assert.equal((await fetch(base+path)).status,401);
  assert.equal((await fetch(base+'/call?lang=uk',{method:'POST'})).status,401);
 }finally{await new Promise(r=>server.close(r));}
});
test('public OAuth pages expose only static information; APIs remain authenticated',async()=>{
 const server=createBackend({deviceHashes:[],apiKey:''});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const base=`http://127.0.0.1:${server.address().port}`;
 try{
  for(const path of ['/','/privacy','/terms']){
   const r=await fetch(base+path);assert.equal(r.status,200);assert.match(r.headers.get('content-type'),/text\/html/);
   assert.match(await r.text(),/NovaRehab/);assert.match(r.headers.get('content-security-policy'),/default-src 'none'/);
  }
  for(const path of ['/v1/delivery/status','/v1/delivery/report','/v1/health','/privacy/../v1/sessions']){
   for(const method of ['GET','POST'])assert.equal((await fetch(base+path,{method})).status,401);
  }
  assert.equal((await fetch(base+'/privacy',{method:'POST'})).status,401);
 }finally{await new Promise(r=>server.close(r));}
});
test('authenticated session contract, consent, privacy, limits, failure and deletion',async()=>{
 let requests=[];let failure=false;let time=100000;
 const server=createBackend({deviceHashes:[hash(token),hash(other)],apiKey:'TEST-ONLY',now:()=>time,
  fetcher:async(url,options)=>{requests.push({url,options});if(failure)return{ok:false};return{ok:true,json:async()=>url.includes('/audio/')?{text:'voda'}:url.endsWith('/responses')?{output:[{content:[{type:'output_text',text:'{"event":"head_turn","uncertainty":true}'}]}]}:{id:'fixture'}}}});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const base=`http://127.0.0.1:${server.address().port}`;
 const call=async(path,body={},key=token,method='POST')=>{const r=await fetch(base+path,{method,headers:{Authorization:`Bearer ${key}`,'Content-Type':'application/json'},body:method==='DELETE'?undefined:JSON.stringify(body)});return{status:r.status,json:await r.json()};};
 try{
  assert.equal((await call('/v1/health',{},'invalid')).status,401);
  assert.equal((await call('/v1/health')).json.ready,true);
  assert.equal((await call('/v1/health')).status,200);
  assert.equal((await call('/v1/sessions',{language:'sl'})).status,400);
  assert.equal((await call('/v1/sessions',{consent:true,language:'zz',microphone:true})).status,400);
  const s=await call('/v1/sessions',{consent:true,language:'sl',microphone:true,camera:false});assert.equal(s.status,201);
  const path='/v1/sessions/'+s.json.id;
  assert.equal((await call('/v1/sessions',{consent:true,language:'sl'})).status,409);
  assert.equal((await call(path+'/camera',{startMs:0,endMs:1000},s.json.token)).status,403);
  assert.equal((await call(path+'/audio',{startMs:-1,endMs:1000},s.json.token)).status,400);
  const wav=Buffer.alloc(48);wav.write('RIFF');wav.write('WAVE',8);wav.writeUInt16LE(1,20);wav.writeUInt16LE(1,22);wav.writeUInt32LE(16000,24);wav.writeUInt16LE(16,34);
  const body={startMs:0,endMs:12000,appSpeechOverlap:false,wav:wav.toString('base64')};
  assert.equal((await call(path+'/audio',{...body,appSpeechOverlap:true},s.json.token)).status,400);
  const transcript=await call(path+'/audio',body,s.json.token);
  assert.equal(transcript.json.text,'voda');assert.equal(transcript.json.speaker,'unknown');assert.equal(transcript.json.uncertain,true);assert.equal(transcript.json.confirmation,'pending');
  assert.equal(requests.at(-1).options.body.get('model'),'gpt-transcribe');
  assert.deepEqual(requests.at(-1).options.body.getAll('languages[]'),['sl','uk']);
  assert.equal((await call(path,{},other,'DELETE')).status,403);
  failure=true;assert.equal((await call(path+'/audio',body,s.json.token)).status,502);failure=false;
  assert.equal((await call(path,{},s.json.token,'DELETE')).json.rawStored,false);
  assert.equal((await call(path+'/audio',body,s.json.token)).status,401);
  const c=await call('/v1/sessions',{consent:true,language:'uk',camera:true,microphone:true});
  const cp='/v1/sessions/'+c.json.id;
  const ukTranscript=await call(cp+'/audio',body,c.json.token);assert.equal(ukTranscript.json.text,'voda');
  assert.deepEqual(requests.at(-1).options.body.getAll('languages[]'),['uk','sl']);
  assert(!requests.at(-1).options.body.get('prompt').includes('Slovenian and Ukrainian'));
  const jpg=Buffer.from([255,216,255,217]).toString('base64');
  const vision=await call(cp+'/camera',{startMs:0,endMs:1000,frames:[jpg,jpg,jpg]},c.json.token);
  assert.equal(vision.json.text,'head_turn');assert.equal(vision.json.uncertain,true);
  const providerBody=JSON.parse(requests.at(-1).options.body);assert.equal(providerBody.store,false);assert.equal(providerBody.input[0].content.length,4);
  const replaced=await call('/v1/sessions',{consent:true,language:'uk',camera:true,replace:true});assert.equal(replaced.status,201);
  assert.equal((await call(cp+'/camera',{},c.json.token)).status,401);
  time+=1800001;assert.equal((await call(cp+'/camera',{},c.json.token)).status,401);
 }finally{await new Promise(r=>server.close(r));}
});
test('no configured provider never reports ready',async()=>{
 const server=createBackend({deviceHashes:[hash(token)],apiKey:''});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 try{const r=await fetch(`http://127.0.0.1:${server.address().port}/v1/health`,{method:'POST',headers:{Authorization:`Bearer ${token}`}});assert.equal(r.status,503);}
 finally{await new Promise(r=>server.close(r));}
});
test('stop aborts an in-flight provider request and invalidates the session token',async()=>{
 let observed;const started=new Promise(r=>observed=r);let aborted=false;
 const server=createBackend({deviceHashes:[hash(token)],apiKey:'TEST-ONLY',fetcher:async(_,options)=>{
  observed();return new Promise((resolve,reject)=>{options.signal.addEventListener('abort',()=>{aborted=true;reject(new Error('aborted'));},{once:true});});
 }});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));const base=`http://127.0.0.1:${server.address().port}`;
 const call=(path,key,body,method='POST')=>fetch(base+path,{method,headers:{Authorization:`Bearer ${key}`,'Content-Type':'application/json'},body:method==='DELETE'?undefined:JSON.stringify(body)});
 try{
  const s=await(await call('/v1/sessions',token,{consent:true,language:'sl',camera:true})).json();const path='/v1/sessions/'+s.id;
  const jpg=Buffer.from([255,216,255,217]).toString('base64');
  const pending=call(path+'/camera',s.token,{startMs:0,endMs:1000,frames:[jpg,jpg,jpg]});
  await started;assert.equal((await call(path,s.token,null,'DELETE')).status,200);
  assert.equal((await pending).status,502);assert.equal(aborted,true);
  assert.equal((await call(path+'/camera',s.token,{})).status,401);
 }finally{await new Promise(r=>server.close(r));}
});

test('microphone-only health does not depend on camera model; combined health still does',async()=>{
 const requested=[];
 const server=createBackend({deviceHashes:[hash(token)],apiKey:'TEST-ONLY',now:()=>100000,fetcher:async(url)=>{
  requested.push(url);return {ok:!url.endsWith('gpt-4.1-mini'),json:async()=>({id:'fixture'})};
 }});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const call=async(body)=>fetch(`http://127.0.0.1:${server.address().port}/v1/health`,{method:'POST',headers:{Authorization:`Bearer ${token}`,'Content-Type':'application/json'},body:JSON.stringify(body)});
 try{
  const r=await call({camera:false});assert.equal(r.status,200);assert.deepEqual((await r.json()).checked,{audio:true,camera:false});
  assert.equal(requested.length,1);assert.ok(requested[0].endsWith('gpt-transcribe'));
  assert.equal((await call({camera:true})).status,502);
  assert.equal((await call({camera:false})).status,200);
  assert.equal((await call(null)).status,400);
 }finally{await new Promise(r=>server.close(r));}
});


test('HTTP call route registers push tokens and still rejects unauthorized peers',async()=>{
 const {createCalls}=await import('./call-test-fixture.mjs');let record={contacts:{profile_test:{incoming:true,outgoing:true}}};
 const calls=createCalls({store:{get:async()=>structuredClone(record),put:async(k,v)=>{record=structuredClone(v)}}});
 const server=createBackend({deviceHashes:[hash(token)],apiKey:'TEST',calls});await new Promise(r=>server.listen(0,'127.0.0.1',r));
 const base='http://127.0.0.1:'+server.address().port;
 const register=key=>fetch(base+'/v1/calls/registerPush',{method:'POST',headers:{Authorization:'Bearer '+key,'Content-Type':'application/json'},body:JSON.stringify({profile:'profile',token:'synthetic-push-token-123456'})});
 try{
  assert.equal((await register('unpaired')).status,401);
  const r=await register(token);assert.equal(r.status,200);assert.equal((await r.json()).registered,true);
  assert.equal(record.contacts.profile_test.patientPush,'synthetic-push-token-123456');
 }finally{await new Promise(r=>server.close(r));}
});

test('bounded PCM survives Android slash escaping at the actual HTTP boundary; oversized requests still fail',async()=>{
 const {pcmWav}=await import('./call-transcript.mjs');
 const count=16000*7,wav=Buffer.alloc(44+count*2);
 wav.write('RIFF',0);wav.writeUInt32LE(wav.length-8,4);wav.write('WAVEfmt ',8);wav.writeUInt32LE(16,16);wav.writeUInt16LE(1,20);wav.writeUInt16LE(1,22);
 wav.writeUInt32LE(16000,24);wav.writeUInt32LE(32000,28);wav.writeUInt16LE(2,32);wav.writeUInt16LE(16,34);wav.write('data',36);wav.writeUInt32LE(count*2,40);
 // Quiet signed PCM followed by audible synthetic signal: no real conversation.
 for(let i=0;i<count;i++)wav.writeInt16LE(i<80000?-1:Math.round(Math.sin(i*2*Math.PI*227/16000)*1600),44+2*i);
 const body=JSON.stringify({id:'a'.repeat(48),audio:wav.toString('base64')}).replaceAll('/','\\/');
 assert(body.length>350500&&body.length<700500);assert.deepEqual(pcmWav(JSON.parse(body).audio),wav);
 let dispatched=0;
 const server=createBackend({deviceHashes:[hash(token)],apiKey:'TEST',calls:async(action,b,key,device)=>{
   assert.equal(action,'transcribe');assert(device);assert.equal(key,token);assert.deepEqual(pcmWav(b.audio),wav);dispatched++;return {processed:true};
 }});
 await new Promise(r=>server.listen(0,'127.0.0.1',r));const base='http://127.0.0.1:'+server.address().port;
 const send=(path,b)=>fetch(base+path,{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:b});
 try{
   assert.equal((await send('/v1/calls/transcribe',body)).status,200);
   assert.equal((await send('/v1/calls/transcribe',JSON.stringify({audio:'a'.repeat(700501)}))).status,413);
   assert.equal((await send('/v1/calls/signal',body)).status,413);
   assert.equal(dispatched,1);
 }finally{await new Promise(r=>server.close(r));}
});
