// Three real browser contexts, synthetic cameras and the real call server module.
import {pathToFileURL} from 'node:url';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE?pathToFileURL(process.env.PLAYWRIGHT_MODULE).href:'playwright');
import http from 'node:http';
import assert from 'node:assert/strict';
import {readFile,mkdir} from 'node:fs/promises';
import {createHash} from 'node:crypto';
import {createCalls} from '../../backend/call-test-fixture.mjs';
const rows=new Map(),api=createCalls({push:async()=>({sent:true}),transcribe:async()=>'Synthetic words',review:async()=>[],
  store:{get:async k=>structuredClone(rows.get(k)||{contacts:{}}),put:async(k,v)=>rows.set(k,structuredClone(v))}});
const token='synthetic-test-owner-'.repeat(3),owner=createHash('sha256').update(token).digest('hex');
const tablet=(a,b={})=>api(a,b,token,true),cred={},names=['ana','bor','cene'];
for(const [i,contact] of names.entries()){
  await tablet('configure',{contact,outgoing:true,incoming:true});
  const {invite}=await tablet('invite',{contact}),secret=String(i+1).repeat(64);cred[contact]=owner+'.'+secret;
  await api('claim',{invite,secret},cred[contact],false);
}
const phone=(n,a,b={})=>api(a,b,cred[n],false);
const server=http.createServer(async(req,res)=>{
  const file=['call.js','group.js','call-l10n.js','play-engine.js','play-ui.js','play.css'].find(f=>req.url==='/'+f)||'call.html';
  res.setHeader('Content-Type',(file.endsWith('.js')?'application/javascript':file.endsWith('.css')?'text/css':'text/html')+'; charset=utf-8');
  res.end(await readFile(new URL('../../app/src/main/assets/calls/'+file,import.meta.url)));});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const browser=await chromium.launch({...(process.env.TEST_BROWSER_PATH?{executablePath:process.env.TEST_BROWSER_PATH}:{}),args:['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required']});
await mkdir('build',{recursive:true});
const errors=[];
async function open(who,call,config,viewport){
  const context=await browser.newContext({permissions:['camera','microphone'],viewport});const page=await context.newPage();
  page.on('pageerror',e=>errors.push(who+': '+e.message));
  let guest=null;
  await page.exposeFunction('nativeRequest',async(n,action,raw)=>{
    const reply=(value,error=false)=>page.evaluate(({n,value,error})=>window.reply(n,value,error),{n,value,error}).catch(()=>{});
    try{
      const b=JSON.parse(raw);let value;
      if(action==='ice')value={iceServers:[],iceTransportPolicy:'all'};
      else if(who!=='tablet')value=await phone(who,action,{...b,id:call.id});
      else if(action==='guestContacts')value={contacts:names.filter(k=>k!=='ana').map(key=>({key,name:key.toUpperCase()}))};
      else if(action==='guestStart'){value=await tablet('start',{contact:b.contact,join:call.id});guest={id:value.id,contact:b.contact};}
      else if(b.guestCall){assert.equal(b.guestCall,guest?.id);value=await tablet(action,{...b,id:guest.id,contact:guest.contact});}
      else value=await tablet(action,{...b,id:call.id,contact:'ana'});
      await reply(value);
    }catch(e){await reply(null,{code:e.status?'HTTP_'+e.status:'BACKEND_FAILURE'});}
  });
  await page.addInitScript(()=>{window.events=[];if(window.parent===window)window.NativeCall={request:(...a)=>window.nativeRequest(...a),ended:()=>{window.testEnded=true;},peerLanguage(){},question(){},language(){},speechGateReady(){},
    diagnostic:(event,raw)=>window.events.push(event+' '+raw)};});
  await page.goto('http://127.0.0.1:'+server.address().port+'/call.html');
  await page.evaluate(c=>boot(c),{id:call.id,pairing:owner,role:who==='tablet'?'patient':'peer',caller:'patient',name:who==='tablet'?'ANA':'PACIENTKA',uiLanguage:'sl',language:'sl',leftControls:false,microphone:true,camera:true,transcription:true,groupCalls:true,...config});
  return page;
}
const live=async(target,label)=>{
  await target.waitForFunction(async()=>{if(typeof pc==='undefined'||pc?.connectionState!=='connected')return false;const s=[...(await pc.getStats()).values()];
    return s.some(x=>x.type==='inbound-rtp'&&x.kind==='video'&&x.framesDecoded>2)&&s.some(x=>x.type==='inbound-rtp'&&x.kind==='audio'&&x.bytesReceived>0);},null,{timeout:45000}).catch(e=>{throw Error('No media: '+label+' '+e.message.split('\n')[0]);});
};
const inner=async page=>{const h=await page.waitForSelector('#groupTile iframe',{timeout:20000});return h.contentFrame();};
const step=s=>console.log('ok '+s);
try{
  const first=await tablet('start',{contact:'ana'});await phone('ana','accept',{id:first.id});
  const T=await open('tablet',first,{},{width:600,height:900}),A=await open('ana',first,{},{width:390,height:780});
  await live(T,'tablet');await live(A,'ana');
  await T.locator('#groupAdd').waitFor({timeout:15000});await A.locator('#groupAdd').waitFor({timeout:15000});
  await T.locator('#groupAdd').click();await T.screenshot({path:'build/group-choice.png'});
  await T.locator('#groupChoice .no').click();step('two-person call unchanged, picture chooser opens and closes');
  // The contact proposes; nobody is called before the tablet confirms.
  await A.locator('#groupAdd').click();await A.locator('#groupChoice .people button').first().click();
  await T.locator('#groupChoice .yes').waitFor({timeout:8000});await T.screenshot({path:'build/group-ask.png'});
  assert.equal((await phone('bor','poll')).state,'idle');
  await T.locator('#groupChoice .yes').click();step('proposal by a contact needs the tablet');
  let ring;for(let i=0;i<40&&ring?.state!=='ringing';i++){ring=await phone('bor','poll');await new Promise(r=>setTimeout(r,250));}
  assert.equal(ring.state,'ringing');await phone('bor','accept',{id:ring.id});
  const B=await open('bor',{id:ring.id},{},{width:390,height:780});
  await live(B,'bor');const tb=await inner(T);await live(tb,'tablet tile');
  const ab=await inner(A),ba=await inner(B);await live(ab,'ana-bor');await live(ba,'bor-ana');
  await live(T,'tablet main still live');step('all three see and hear each other over six media directions');
  await new Promise(r=>setTimeout(r,1500));
  await T.screenshot({path:'build/group-tablet.png'});await A.screenshot({path:'build/group-phone.png'});
  // Everyone's own setting is on, so the shared transcript opens and marks the third person.
  let heard=[];for(let i=0;i<80&&!(heard.some(x=>x.speaker==='guest')&&heard.some(x=>x.source==='peer_microphone'&&!x.speaker)&&heard.some(x=>x.source==='patient_microphone'));i++){
    heard=(await tablet('poll',{id:first.id,contact:'ana'})).transcripts;await new Promise(r=>setTimeout(r,500));}
  assert.ok(heard.some(x=>x.speaker==='guest'),'guest words');assert.ok(heard.some(x=>x.source==='patient_microphone'),'tablet words');
  for(const p of [T,A,B])assert.equal(await p.locator('#capture').isVisible(),true);
  step('shared transcript has all three speakers and a visible stop on every device');
  // One memory game with three seats, started by the guest.
  await T.evaluate(()=>RehabPlay.allow(true,true,false));
  await B.locator('#playToggle').click({timeout:15000});await B.locator('#playBoard button').nth(2).click();
  await T.locator('#playBoard .yes').click({timeout:10000});
  for(const p of [T,A,B])await p.locator('.tiles.memory').waitFor({timeout:10000});
  const order=[];
  for(let i=0;i<40&&new Set(order).size<3;i++){
    let turn=null;for(const [n,p] of [['tablet',T],['ana',A],['bor',B]])if(await p.locator('.tiles .possible').count())turn=[n,p];
    if(!turn){await new Promise(r=>setTimeout(r,200));continue;}
    order.push(turn[0]);const n=await turn[1].locator('.tiles .possible').count();
    await turn[1].locator('.tiles .possible').nth(Math.floor(Math.random()*n)).click();await new Promise(r=>setTimeout(r,350));
  }
  assert.equal(new Set(order).size,3);await T.screenshot({path:'build/group-game.png'});await A.screenshot({path:'build/group-game-phone.png'});
  await B.locator('#playBoard .no').click();await B.locator('#playBoard').waitFor({state:'hidden',timeout:8000});
  assert.equal(await A.locator('.tiles.memory').isVisible(),true);assert.equal(await T.locator('.tiles.memory').isVisible(),true);
  await T.locator('#playBoard .no').click();await A.locator('#playBoard').waitFor({state:'hidden',timeout:8000});
  step('a game for three, started by the guest, continues for two after the guest leaves it');
  // One captured microphone, muted everywhere while the tablet speaks.
  const muted=()=>T.evaluate(()=>stream.getAudioTracks()[0].enabled),copy=()=>tb.evaluate(()=>stream.getAudioTracks()[0].enabled);
  assert.deepEqual([await muted(),await copy()],[true,true]);
  await T.evaluate(()=>prepareNativeSpeech(1));assert.deepEqual([await muted(),await copy()],[false,false]);
  await T.evaluate(()=>releaseNativeSpeech(1));await new Promise(r=>setTimeout(r,500));assert.deepEqual([await muted(),await copy()],[true,true]);
  step('microphone gate covers the copy');
  // The selected word reaches both contacts exactly once.
  const wav=()=>{const n=8000,b=new Uint8Array(44+n*2),v=new DataView(b.buffer),t=(p,s)=>[...s].forEach((c,i)=>b[p+i]=c.charCodeAt(0));
    t(0,'RIFF');v.setUint32(4,36+n*2,true);t(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);v.setUint32(24,16000,true);v.setUint32(28,32000,true);v.setUint16(32,2,true);v.setUint16(34,16,true);t(36,'data');v.setUint32(40,n*2,true);
    for(let i=0;i<n;i++)v.setInt16(44+i*2,6000*Math.sin(i/8),true);return [...b];};
  await T.route('**/asset/word',r=>r.fulfill({body:Buffer.from(wav()),contentType:'application/octet-stream'}));
  await T.evaluate(()=>{sendSpeechMeaning({semantic:'water',catalogRevision:'a'.repeat(64),sourceLanguage:'sl',language:'sl',text:'VODA',originalFallback:false,heardEpoch:peerHeardEpoch,showSymbols:true});
    queueNativeAsset('audio','/asset/word',peerHeardEpoch,1);});
  for(const [p,n] of [[A,'ana'],[B,'bor']])await p.waitForFunction(()=>events.some(e=>e.startsWith('REMOTE_AAC_FINISHED')),null,{timeout:15000}).catch(()=>{throw Error('Word not heard: '+n);});
  for(const p of [A,B])assert.equal(await p.evaluate(()=>events.filter(e=>e.startsWith('REMOTE_AAC_STARTED')).length),1);
  step('spoken word is heard by both contacts');
  // Any one person ends the transcript for everyone.
  await A.locator('#capture').click();
  for(const p of [T,B])await p.waitForFunction(()=>captureEnabled===false,null,{timeout:12000});
  assert.deepEqual((await tablet('poll',{id:first.id,contact:'ana'})).transcripts,[]);step('one contact stops the transcript for all three');
  await B.locator('#end').click();await phone('bor','end',{id:ring.id});
  await T.locator('#groupTile').waitFor({state:'detached',timeout:20000});await A.locator('#groupTile').waitFor({state:'detached',timeout:20000});
  await live(T,'after guest left');assert.equal(await A.evaluate(()=>window.testEnded),undefined);
  assert.equal(await T.evaluate(()=>stream.getTracks().every(t=>t.readyState==='live'&&t.enabled)),true);step('guest leaves, first call continues');
  // A frame that cannot load ends only the third link and leaves room for another try.
  await T.evaluate(()=>{GroupCall.frameLimit=2500;});
  await T.route('**/call.html',r=>r.request().frame()===T.mainFrame()?r.fallback():r.fulfill({contentType:'text/html',body:'<p></p>'}));
  await T.locator('#groupAdd').click();await T.locator('#groupChoice .people button').nth(1).click();
  await T.waitForFunction(()=>events.some(e=>e.startsWith('GROUP_FAILED')),null,{timeout:15000});
  await T.locator('#groupTile').waitFor({state:'detached',timeout:15000});await live(T,'after a broken frame');
  await T.unroute('**/call.html');await T.evaluate(()=>{delete GroupCall.frameLimit;});
  step('a broken third window leaves the first call running');
  await T.locator('#groupAdd').click();await T.locator('#groupChoice .people button').nth(1).click();
  let again;for(let i=0;i<40&&again?.state!=='ringing';i++){again=await phone('cene','poll');await new Promise(r=>setTimeout(r,250));}
  await phone('cene','accept',{id:again.id});
  // An older phone without this feature still talks with the tablet.
  const C=await open('cene',{id:again.id},{groupCalls:false},{width:390,height:780});await live(C,'cene');await live(await inner(T),'second guest');
  step('another guest and an older phone version can join the tablet');
  await T.locator('#end').click();await tablet('end',{id:first.id,contact:'ana'});
  for(const p of [A,C])await p.waitForFunction(()=>window.testEnded===true,null,{timeout:20000});
  step('ending on the tablet closes everyone');
  assert.deepEqual(errors,[]);
}catch(e){console.error('not ok',e.message,errors);process.exitCode=1;}
finally{await browser.close();server.close();}
