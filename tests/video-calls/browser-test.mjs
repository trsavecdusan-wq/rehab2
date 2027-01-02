import {pathToFileURL} from 'node:url';
const {chromium}=await import(process.env.PLAYWRIGHT_MODULE?pathToFileURL(process.env.PLAYWRIGHT_MODULE).href:'playwright');
import http from 'node:http';
import {readFile,mkdir,writeFile} from 'node:fs/promises';
import {createCalls} from '../../backend/call-test-fixture.mjs';
import {createHash} from 'node:crypto';
const records=new Map(),api=createCalls({store:{get:async k=>structuredClone(records.get(k)||{contacts:{}}),put:async(k,v)=>records.set(k,structuredClone(v))},transcribe:async()=> 'Synthetic transcript fixture',review:async()=>[]});
const token='synthetic-test-owner-'.repeat(3),owner=createHash('sha256').update(token).digest('hex'),secret='c'.repeat(64),peer=owner+'.'+secret;
const patient=(a,b={})=>api(a,b,token,true);
await patient('configure',{contact:'synthetic',outgoing:true,incoming:true});
const {invite}=await patient('invite',{contact:'synthetic'}),claim=await api('claim',{invite,secret},peer,false);
await patient('approve',{contact:'synthetic',confirmation:claim.confirmation});
const caller=process.env.TEST_CALLER==='peer'?'peer':'patient',transcription=process.env.TEST_TRANSCRIPTION!=='0';
const call=caller==='patient'?await patient('start',{contact:'synthetic'}):await api('start',{},peer,false);
if(caller==='patient')await api('accept',{id:call.id},peer,false);else await patient('accept',{id:call.id,contact:'synthetic'});
const server=http.createServer(async(req,res)=>{const file=['/call.js','/call-l10n.js','/play-engine.js','/play-ui.js','/play.css'].includes(req.url)?req.url.slice(1):'call.html';res.setHeader('Content-Type',(file.endsWith('.js')?'application/javascript':file.endsWith('.css')?'text/css':'text/html')+'; charset=utf-8');res.end(await readFile(new URL('../../app/src/main/assets/calls/'+file,import.meta.url)));});
await new Promise(r=>server.listen(0,'127.0.0.1',r));
const relay=process.env.TEST_RELAY==='1';const browser=await chromium.launch({...(process.env.TEST_BROWSER_PATH?{executablePath:process.env.TEST_BROWSER_PATH}:{}),args:['--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required']});
if(relay&&!process.env.CALL_TURN_URLS)throw Error('Private TURN configuration is required for a relay test');
const evidence={mode:(relay?'required-private-TURN':'direct-loopback')+'-'+caller+'-transcript-'+transcription,caller,transcription,connected:false,oneWay:false,iceRestart:false};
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
    await page.addInitScript(()=>{window.testDiagnostics=[];window.NativeCall={request:(...args)=>window.nativeRequest(...args),ended:()=>{window.testEnded=true;},peerLanguage:(language,epoch)=>{window.remoteHeard={language,epoch};},diagnostic:(event,raw)=>window.testDiagnostics.push({event,details:JSON.parse(raw)})};});
    await page.goto('http://127.0.0.1:'+server.address().port+'/call.html');
    await page.evaluate(config=>boot(config),{id:call.id,pairing:owner,role,caller,name:'Synthetic contact',uiLanguage:role==='patient'?'sl':'uk',language:role==='patient'?'sl':'uk',leftControls:caller==='patient',microphone:true,camera:true,transcription});
    if(role==='patient'){
      if(!await page.locator('#portrait').isVisible())throw Error('Missing pre-video portrait fallback');
      await page.evaluate(()=>chooseLanguage('uk'));
      if(await page.evaluate(()=>cfg.language)!=='uk')throw Error('Preconnection language switch failed');
      evidence.preconnectionPortraitAndLanguage=true;
    }
  }
  for(const page of pages)await page.waitForFunction(()=>typeof pc!=='undefined'&&pc?.connectionState==='connected',null,{timeout:55000});
  evidence.connected=true;
  for(const page of pages)await page.waitForFunction(async()=>{const s=[...(await pc.getStats()).values()];return s.some(x=>x.type==='inbound-rtp'&&x.kind==='video'&&x.framesDecoded>0)&&s.some(x=>x.type==='inbound-rtp'&&x.kind==='audio'&&x.bytesReceived>0);},null,{timeout:15000});
  evidence.bidirectionalAudioAndVideoFrames=true;
  for(const page of pages)await page.waitForFunction(()=>document.getElementById('portrait').hidden,null,{timeout:10000});
  evidence.portraitWaitsForDecodedFrame=true;
  const [tablet,phone]=pages;
  await tablet.evaluate(()=>{window.beforeSwitch=pc;window.beforeStream=stream;});
  for(const lang of ['sl','uk','sl','uk']){
    await tablet.locator('#language').click({timeout:5000});
    const valid=await tablet.evaluate(expected=>{
      const flag=document.getElementById('language'),box=flag.getBoundingClientRect();
      const bounds=document.getElementById('videos').getBoundingClientRect();
      return cfg.language===expected&&flag.textContent===REHAB_CALL_I18N.languages[expected]&&
        box.width>=48&&box.height>=48&&box.top>=bounds.top&&box.top<=bounds.top+8&&
        (cfg.leftControls?box.left-bounds.left:bounds.right-box.right)<=8&&
        beforeSwitch===pc&&beforeStream===stream&&pc.connectionState==='connected';
    },lang);
    if(!valid||await phone.evaluate(()=>cfg.language)!=='uk')throw Error('Flag changed wrong role or video');
  }
  evidence.manualFlag=true;
  await tablet.evaluate(()=>{
    NativeCall.invitation=(_,token)=>{window.spokenInvite=true;RehabPlay.voiceDone(token);};
    RehabPlay.allow(true,true,true);
  });
  for(const p of pages){
    await p.locator('#playToggle').waitFor({timeout:10000});
    await p.evaluate(()=>{
      window.playPC=pc;window.playStream=stream;
      for(const id of ['end','playToggle','camToggle','micToggle']){
        const b=document.getElementById(id).getBoundingClientRect();
        if(b.width<40||b.height<40||b.bottom>innerHeight+1||b.left<0||b.right>innerWidth+1||b.top<innerHeight/2)throw Error('Control unreachable: '+id);
      }
    });
  }
  for(const [sender,recipient] of [[phone,tablet],[tablet,phone]]){
    await sender.locator('#playToggle').click();
    await sender.locator('#playBoard button').nth(2).click();
    await recipient.locator('#playBoard .yes').click();
    for(const p of pages)await p.evaluate(()=>{
      const r=document.getElementById('remote').getBoundingClientRect();
      if(r.width<60||r.height<60||r.top<0||r.bottom>innerHeight+1)throw Error('Peer hidden during play');
    });
    await tablet.locator('.tiles .possible').first().click();
    await tablet.waitForFunction(()=>document.querySelectorAll('.tiles .possible').length===7);
    await tablet.locator('.tiles .possible').first().click();
    await phone.waitForFunction(()=>[...document.querySelectorAll('.tiles button')].filter(n=>n.textContent!=='？').length===2);
    await phone.locator('#playToggle').click();
    await phone.locator('#playToggle').click();
    await phone.locator('#playBoard .no').click();
    for(const p of pages){
      await p.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
      if(!await p.evaluate(()=>pc===playPC&&stream===playStream&&pc.connectionState==='connected'&&stream.getTracks().every(t=>t.readyState==='live')))throw Error('Game interrupted media');
    }
  }
  if(!await tablet.evaluate(()=>window.spokenInvite))throw Error('Missing local invitation prompt');
  evidence.gameBothDirections=true;
  for(const [sender,recipient] of [[phone,tablet],[tablet,phone]]){
    await sender.locator('#playToggle').click();
    await sender.locator('#playBoard button').nth(2).click();
    await recipient.locator('#playBoard .yes').waitFor();
    await recipient.locator('#playBoard .no').click();
    for(const p of pages){
      await p.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
      await p.evaluate(()=>{
        if(pc!==playPC||stream!==playStream||pc.connectionState!=='connected')throw Error('Declining stopped the call');
        const click=id=>document.getElementById(id).click();
        click('micToggle');
        const id=window.gateFixture=(window.gateFixture||0)+1;microphoneGate.hold('fixture',id);microphoneGate.release('fixture',id);
        if(stream.getAudioTracks().some(t=>t.enabled))throw Error('Manual mute lost');
        click('micToggle');
        click('camToggle');
        if(stream.getVideoTracks().some(t=>t.enabled))throw Error('Camera remained active');
        click('camToggle');
        if(!stream.getVideoTracks().every(t=>t.enabled))throw Error('Camera not restored');
      });
    }
  }
  evidence.declineBothDirections=true;
  for(const [sender,recipient] of [[phone,tablet],[tablet,phone]]){
    await sender.locator('#playToggle').click();
    await sender.locator('#playBoard button').nth(8).click();
    await recipient.locator('#playBoard .yes').click();
    await phone.locator('.tiles .possible').first().click();
    await tablet.locator('.tiles .possible').filter({hasText:'🍎'}).click();
    await phone.waitForFunction(()=>document.querySelectorAll('.tiles .possible').length===12);
    await phone.locator('#playBoard button').filter({hasText:/Hrana, oblačila|Їжа, одяг/}).click();
    await phone.locator('.tiles .possible').filter({hasText:'🪥'}).click();
    await tablet.locator('.tiles .possible').filter({hasText:'🪥'}).click();
    await phone.waitForFunction(()=>document.querySelectorAll('.tiles .possible').length===12);
    await tablet.locator('#playBoard .no').click();
    await phone.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
  }
  evidence.guidedLessonBothDirections=true;
  await tablet.locator('#playToggle').click();
  await tablet.locator('#playBoard button').nth(7).click();
  await phone.locator('#playBoard .no').click();
  await tablet.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
  evidence.rejectedGame=true;
  await phone.locator('#playToggle').click();
  await phone.locator('#playBoard button').nth(7).click();
  await tablet.locator('#playBoard .yes').click();
  await phone.locator('.puzzle').waitFor();
  await tablet.evaluate(()=>{
    NativeCall.choosePhoto=id=>{
      // Synthetic image, no real file or camera used. Real Android confirmation is a separate test.
      const canvas=document.createElement('canvas');
      canvas.width=120;canvas.height=80;
      const ctx=canvas.getContext('2d');
      ctx.fillStyle='yellow';ctx.fillRect(0,0,60,80);
      RehabPlay.setPhoto(id,canvas.toDataURL('image/jpeg').split(',')[1]);
    };
  });
  await tablet.locator('#playBoard button').filter({hasText:'📷'}).click();
  await phone.waitForFunction(()=>[...document.querySelectorAll('.puzzle button')].every(b=>b.style.backgroundImage.includes('data:image/jpeg')));
  await tablet.locator('.puzzle .possible').first().click();
  await tablet.locator('.puzzle .possible').nth(1).click();
  await phone.waitForFunction(()=>document.querySelectorAll('.puzzle .possible').length>0||document.querySelectorAll('.puzzle button:disabled').length===6);
  await phone.locator('#playBoard .no').click();
  await tablet.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
  evidence.syntheticPuzzle=true;
  await phone.locator('#playToggle').click();
  await phone.locator('#playBoard button').first().click();
  await tablet.locator('#playBoard .yes').click();
  for(const p of pages)await p.locator('.rowCards').waitFor();
  const first=(await tablet.locator('.tiles .possible').count())?tablet:phone;
  await first.locator('.tiles .possible').first().click();
  for(const p of pages)await p.waitForFunction(()=>document.querySelector('.rowCards')?.textContent!=='—');
  if(await tablet.locator('.rowCards').innerText()!==await phone.locator('.rowCards').innerText())throw Error('Different table');
  await tablet.locator('#playBoard .no').click();
  await phone.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
  evidence.cardsOnBothEnds=true;
  for(const page of pages)await page.evaluate(()=>{window.originalPeer=pc;window.originalVideo=stream.getVideoTracks()[0];});
  for(const page of pages)await page.waitForFunction(()=>speechProtocol===2,null,{timeout:10000});
  await pages[0].evaluate(()=>chooseLanguage('sl'));
  if(await pages[1].evaluate(()=>cfg.language)!=='uk')throw Error('Patient language changed peer listening language');
  await pages[1].evaluate(async()=>{await chooseLanguage('uk');await chooseLanguage('sl');await chooseLanguage('uk');});
  await pages[0].waitForFunction(()=>window.remoteHeard?.language==='uk',null,{timeout:10000});
  if(await pages[0].evaluate(()=>cfg.language)!=='sl')throw Error('Peer language changed patient listening language');
  evidence.languagePairs=[];
  for(const source of ['sl','uk'])for(const heard of ['sl','uk']){
    await pages[0].evaluate(l=>chooseLanguage(l),source);await pages[1].evaluate(l=>chooseLanguage(l),heard);
    await pages[0].waitForFunction(l=>window.remoteHeard?.language===l,heard);
    await pages[0].evaluate(({source,heard})=>{cancelSpeech();sendSpeechMeaning({semantic:'content.starter.water.speech',catalogRevision:'a'.repeat(64),sourceLanguage:source,language:heard,text:heard==='sl'?'Želim vodo.':'Я хочу води.',originalFallback:false,heardEpoch:peerHeardEpoch});},{source,heard});
    await pages[1].waitForFunction(l=>document.getElementById('label').textContent===(l==='sl'?'Želim vodo.':'Я хочу води.'),heard);
    const snapshot=await pages[0].evaluate(()=>({local:cfg.language,ui:cfg.uiLanguage,recognition:cfg.recognitionLanguage}));
    if(snapshot.local!==source||snapshot.ui!=='sl'||snapshot.recognition!=='sl')throw Error('Speech choice altered another language role');
    evidence.languagePairs.push(source+'/'+heard);
  }
  for(const page of pages)if(!await page.evaluate(()=>pc===window.originalPeer&&stream.getVideoTracks()[0]===window.originalVideo&&pc.connectionState==='connected'))throw Error('Language switch replaced camera or connection');
  evidence.uiStates=[];
  for(const [i,page] of pages.entries()){const expected=i===0?'POVEZANO':'З’ЄДНАНО';const state=await page.evaluate(()=>({language:cfg.uiLanguage,text:document.getElementById('status').textContent,key:lastStatus.key}));evidence.uiStates.push(state);if(state.text!==expected)throw Error('UI language changed with speech language');}evidence.independentUiLanguage=true;
  evidence.manualLanguageBothWaysWithoutCameraReset=true;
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
  // Actual browser AAC playback must not mix with incoming microphone audio.
  // Synthetic PCM verifies routing/lifecycle only, never human pronunciation.
  await pages[0].evaluate(()=>{
    const rate=16000,count=rate*2,b=new ArrayBuffer(44+count*2),v=new DataView(b);
    const str=(at,s)=>{for(let i=0;i<s.length;i++)v.setUint8(at+i,s.charCodeAt(i));};
    str(0,'RIFF');v.setUint32(4,36+count*2,true);str(8,'WAVEfmt ');v.setUint32(16,16,true);v.setUint16(20,1,true);v.setUint16(22,1,true);
    v.setUint32(24,rate,true);v.setUint32(28,rate*2,true);v.setUint16(32,2,true);v.setUint16(34,16,true);str(36,'data');v.setUint32(40,count*2,true);
    for(let i=0;i<count;i++)v.setInt16(44+2*i,Math.sin(i*2*Math.PI*440/rate)*4000,true);
    let data='';for(const n of new Uint8Array(b))data+=String.fromCharCode(n);queueAsset('audio',btoa(data));
  });
  await pages[1].waitForFunction(()=>remoteSound&&!remoteSound.paused,null,{timeout:10000});
  if(!await pages[1].evaluate(()=>document.getElementById('remote').muted&&!stream.getAudioTracks()[0].enabled&&stream.getVideoTracks()[0].enabled))throw Error('AAC output/microphone isolation failed');
  await pages[1].waitForFunction(()=>!remoteSound&&!document.getElementById('remote').muted&&stream.getAudioTracks()[0].enabled,null,{timeout:8000});
  if(await pages[1].locator('#aac').isVisible())throw Error('Finished AAC overlay remains visible');
  await pages[1].waitForFunction(()=>window.testDiagnostics.some(d=>d.event==='REMOTE_AAC_PCM'),null,{timeout:5000});
  const level=await pages[1].evaluate(()=>window.testDiagnostics.find(d=>d.event==='REMOTE_AAC_PCM').details);
  if(level.sampleRate!==16000||level.samples!==32000||level.clippedSamples!==0||Math.abs(level.peakPpm-122070)>2)throw Error('Received PCM diagnostic measurement failed');
  evidence.receivedPcmDiagnostics=true;
  evidence.aacOutputIsolationAndOverlayCleanup=true;
  await tablet.locator('#playToggle').click();
  await tablet.locator('#playBoard button').nth(2).click();
  await phone.locator('#playBoard .yes').click();
  await tablet.locator('.tiles .possible').first().click();
  await phone.waitForFunction(()=>[...document.querySelectorAll('.tiles button')].filter(n=>n.textContent!=='？').length===1);
  const known=await phone.locator('.tiles').innerText();
  // Lose the first handover notification: the periodic recovery must retry it.
  const callerPage=pages[caller==='patient'?0:1],calleePage=pages[caller==='patient'?1:0];
  await calleePage.evaluate(()=>{const original=NativeCall.request;let dropped=false;NativeCall.request=(n,a,b)=>{if(a==='signal'&&JSON.parse(b).kind==='restart'&&!dropped){dropped=true;reply(n,null,true);return;}original(n,a,b);};});
  const oldSdp=await callerPage.evaluate(()=>pc.localDescription.sdp);
  await calleePage.evaluate(()=>networkChanged());
  await callerPage.waitForFunction(old=>pc.localDescription.sdp!==old&&pc.signalingState==='stable',oldSdp,{timeout:30000});
  for(const page of pages)await page.waitForFunction(()=>pc.connectionState==='connected'&&pc.signalingState==='stable',null,{timeout:30000});
  if(await phone.locator('.tiles').innerText()!==known)throw Error('Game lost after ICE restart');
  await tablet.locator('.tiles .possible').first().click();
  await phone.waitForFunction(()=>[...document.querySelectorAll('.tiles button')].filter(n=>n.textContent!=='？').length===2);
  await tablet.locator('#playBoard .no').click();
  await phone.locator('#playBoard').waitFor({state:'hidden',timeout:5000});
  evidence.gameAfterIceRestart=true;
  evidence.iceRestart=true; evidence.retriesLostHandoverNotification=true;
  if(await pages[0].evaluate(()=>cfg.language)!=='uk'||await pages[1].evaluate(()=>cfg.language)!=='uk')throw Error('Reconnection reset local heard preferences');
  evidence.reconnectionPreservesHeardPreferences=true;
  evidence.candidates=await pages[0].evaluate(async()=>{const stats=await pc.getStats();const pair=[...stats.values()].find(x=>x.type==='candidate-pair'&&x.nominated&&x.state==='succeeded');return pair?{local:stats.get(pair.localCandidateId)?.candidateType,remote:stats.get(pair.remoteCandidateId)?.candidateType}:null;});
  if(relay&&evidence.candidates?.local!=='relay')throw Error('Relay not used');
  // Actual WebAudio tap with synthetic browser microphone; this does not validate human recognition.
  // Defaults activate transcription without a confirmation dialog.
  if(transcription){
  for(const page of pages)await page.waitForFunction(()=>captureEnabled&&!!audioContext,null,{timeout:15000});
  await pages[0].waitForFunction(()=>transcriptAfter>0,null,{timeout:25000});
  evidence.microphoneTap=true;
  await pages[1].evaluate(async()=>{cfg.transcription=false;preferenceSent=false;await captureState({consent:{patient:true,peer:true}});});
  for(const page of pages)await page.waitForFunction(()=>!captureEnabled&&!audioContext,null,{timeout:10000});
  for(const page of pages)if(!await page.evaluate(()=>stream.getAudioTracks()[0].readyState==='live'&&pc.connectionState==='connected'))throw Error('Transcription stop interrupted call');
  evidence.consentStopsCaptureWithoutEndingCall=true;
  }else{for(const page of pages)if(!await page.evaluate(()=>!captureEnabled&&!audioContext&&stream.getAudioTracks()[0].readyState==='live'&&pc.connectionState==='connected'))throw Error('Call without transcription failed');evidence.callWithoutTranscription=true;}
  for(const page of pages){for(const size of [{width:360,height:800},{width:800,height:360}]){await page.setViewportSize(size);const layout=await page.evaluate(()=>{const a=document.getElementById('remote').getBoundingClientRect(),b=document.getElementById('local').getBoundingClientRect(),e=document.getElementById('end').getBoundingClientRect();return a.width>b.width&&a.height>b.height&&e.height>=48&&e.bottom<=innerHeight+1&&getComputedStyle(document.getElementById('remote')).objectFit==='contain';});if(!layout)throw Error('Video layout clipped');}}
  evidence.portraitLandscapeLayout=true;
  await pages[0].evaluate(()=>document.getElementById('end').click());
  await patient('end',{id:call.id,contact:'synthetic'});
  await pages[1].waitForFunction(()=>stopped&&window.testEnded===true,null,{timeout:10000});
  if(!await pages[0].evaluate(()=>stream.getTracks().every(t=>t.readyState==='ended')&&pc.connectionState==='closed'))throw Error('Tracks not released');
  evidence.hangupReleasesMedia=true;
  await pages[0].screenshot({path:'build/call-test-'+evidence.mode+'.png'});
  console.log('PASS',JSON.stringify(evidence));
}catch(e){evidence.error=e.message;console.error('FAIL',JSON.stringify(evidence));process.exitCode=1;}
finally{await mkdir('build',{recursive:true});await writeFile('build/call-test-'+evidence.mode+'.json',JSON.stringify(evidence,null,2));await browser.close();server.close();}
