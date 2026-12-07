import {chromium} from 'playwright';
import http from 'node:http';
import {readFile,mkdir,writeFile} from 'node:fs/promises';
import {createCalls} from '../../backend/calls.mjs';
import {createHash} from 'node:crypto';
const records=new Map(),api=createCalls({store:{get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))},transcribe:async()=> 'Synthetic transcript fixture',review:async()=>[]});
const token='synthetic-test-owner-'.repeat(3),owner=createHash('sha256').update(token).digest('hex'),secret='c'.repeat(64),peer=owner+'.'+secret;
const patient=(a,b={})=>api(a,b,token,true);
await patient('configure',{contact:'synthetic',outgoing:true,incoming:true});
const {invite}=await patient('invite',{contact:'synthetic'}),claim=await api('claim',{invite,secret},peer,false);
await patient('approve',{contact:'synthetic',confirmation:claim.confirmation});
const call=await patient('start',{contact:'synthetic'});await api('accept',{id:call.id},peer,false);
const server=http.createServer(async(req,res)=>{const file=req.url==='/call.js'?'call.js':'call.html';res.setHeader('Content-Type',file.endsWith('.js')?'application/javascript':'text/html');res.end(await readFile(new URL('../../app/src/main/assets/calls/'+file,import.meta.url)));});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const relay=process.env.TEST_RELAY==='1';const browser=await chromium.launch({args:['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required']});
const evidence={mode:relay?'required-public-TURN':'direct-loopback',connected:false,oneWay:false,iceRestart:false};
try{
  const pages=[];
  for(const role of ['patient','peer']){
    const context=await browser.newContext({permissions:['camera','microphone']});const page=await context.newPage();pages.push(page);
    await page.exposeFunction('nativeRequest',async(n,action,raw)=>{
      try{const b={...JSON.parse(raw),id:call.id,contact:'synthetic'};
        const value=action==='ice'&&!relay?{iceServers:[],iceTransportPolicy:'all'}:await api(action,b,role==='patient'?token:peer,role==='patient');
        await page.evaluate(({n,value})=>reply(n,value,false),{n,value});
      }catch{await page.evaluate(n=>reply(n,null,true),n);}
    });
    await page.addInitScript(()=>{window.NativeCall={request:(...args)=>window.nativeRequest(...args),ended:()=>{window.testEnded=true;}};});
    await page.goto('http://127.0.0.1:'+server.address().port+'/call.html');
    await page.evaluate(config=>boot(config),{id:call.id,pairing:owner,role,caller:'patient',microphone:true,camera:true,transcription:true});
  }
  for(const page of pages)await page.waitForFunction(()=>typeof pc!=='undefined'&&pc?.connectionState==='connected',null,{timeout:55000});
  evidence.connected=true;
  await pages[0].evaluate(()=>sendLabel('Test — samo iz tablice'));
  await pages[1].waitForFunction(()=>document.getElementById('label').textContent==='Test — samo iz tablice');
  await pages[1].evaluate(()=>sendLabel('REVERSE MUST NOT TRANSFER'));
  if(await pages[0].locator('#label').textContent())throw Error('Reverse transfer');evidence.oneWay=true;
  const png='iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mP8/x8AAwMCAO+a0yQAAAAASUVORK5CYII=';
  await pages[0].evaluate(data=>{window.chunkCount=0;const original=channel.send.bind(channel);channel.send=m=>{if(JSON.parse(m).type==='chunk')window.chunkCount++;return original(m);};queueAsset('image',data);},png);
  await pages[1].waitForFunction(()=>document.getElementById('symbol').src.startsWith('blob:'));
  const chunks=await pages[0].evaluate(()=>window.chunkCount);
  await pages[0].evaluate(async data=>{queueAsset('image',data);await assetQueue;},png);
  if(await pages[0].evaluate(()=>window.chunkCount)!==chunks)throw Error('Cached asset retransmitted');evidence.verifiedPersistentCache=true;
  // Lose the first handover notification: the periodic recovery must retry it.
  await pages[1].evaluate(()=>{const original=NativeCall.request;let dropped=false;NativeCall.request=(n,a,b)=>{if(a==='signal'&&JSON.parse(b).kind==='restart'&&!dropped){dropped=true;reply(n,null,true);return;}original(n,a,b);};});
  const oldSdp=await pages[0].evaluate(()=>pc.localDescription.sdp);
  await pages[1].evaluate(()=>networkChanged());
  await pages[0].waitForFunction(old=>pc.localDescription.sdp!==old&&pc.signalingState==='stable',oldSdp,{timeout:30000});
  for(const page of pages)await page.waitForFunction(()=>pc.connectionState==='connected'&&pc.signalingState==='stable',null,{timeout:30000});
  evidence.iceRestart=true; evidence.retriesLostHandoverNotification=true;
  evidence.candidates=await pages[0].evaluate(async()=>{const stats=await pc.getStats();const pair=[...stats.values()].find(x=>x.type==='candidate-pair'&&x.nominated&&x.state==='succeeded');return pair?{local:stats.get(pair.localCandidateId)?.candidateType,remote:stats.get(pair.remoteCandidateId)?.candidateType}:null;});
  if(relay&&evidence.candidates?.local!=='relay')throw Error('Relay not used');
  // Actual WebAudio tap with synthetic browser microphone; this does not validate human recognition.
  // Defaults activate transcription without a confirmation dialog.
  for(const page of pages)await page.waitForFunction(()=>captureEnabled&&!!audioContext,null,{timeout:15000});
  await pages[0].waitForFunction(()=>transcriptAfter>0,null,{timeout:25000});
  evidence.microphoneTap=true;
  await pages[1].evaluate(async()=>{cfg.transcription=false;preferenceSent=false;await captureState({consent:{patient:true,peer:true}});});
  for(const page of pages)await page.waitForFunction(()=>!captureEnabled&&!audioContext,null,{timeout:10000});
  for(const page of pages)if(!await page.evaluate(()=>stream.getAudioTracks()[0].readyState==='live'&&pc.connectionState==='connected'))throw Error('Transcription stop interrupted call');
  evidence.consentStopsCaptureWithoutEndingCall=true;
  await pages[0].screenshot({path:'build/call-test-'+evidence.mode+'.png'});
  console.log('PASS',JSON.stringify(evidence));
}catch(e){evidence.error=e.message;console.error('FAIL',JSON.stringify(evidence));process.exitCode=1;}
finally{await mkdir('build',{recursive:true});await writeFile('build/call-test-'+evidence.mode+'.json',JSON.stringify(evidence,null,2));await browser.close();server.close();}
