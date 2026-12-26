'use strict';
// Shared call with at most two contacts. The two-person page stays in charge.
// The third person is an unchanged call page in a frame: on the tablet it is a
// second ordinary call, on a contact's phone it is the direct contact link.
globalThis.GroupCall=(()=>{
 const videos=$('videos'),head=$('callHead');
 let tile=null,people=[],microphoneOn=true,greeted=false,listed=false,asked=0,choice=null,failed='',heard='',agreed='',agreeing=false,retryAt=0;const tries=new Map();
 const tablet=()=>cfg.role==='patient';
 const make=(tag,props={},parent)=>{const e=Object.assign(document.createElement(tag),props);parent?.append(e);return e;};
 const add=make('button',{id:'groupAdd',type:'button',textContent:'➕',hidden:true});
 function say(m){if(stopped||channel?.readyState!=='open')return false;
  try{channel.send(JSON.stringify({call:cfg.id,type:'groupV1',...m}));return true;}catch{return false;}}
 function face(person,parent){
  if(typeof person.image==='string'&&/^data:image\/(jpeg|png);base64,[A-Za-z0-9+\/=]+$/.test(person.image))make('img',{src:person.image,alt:''},parent);
  else make('span',{className:'face',textContent:'👤'},parent);
 }
 function refresh(){add.hidden=stopped||!!tile||!people.length||pc?.connectionState!=='connected';}
 function dismiss(){clearTimeout(asked);choice?.remove();choice=null;}
 function panel(){dismiss();choice=make('div',{id:'groupChoice'},document.body);return choice;}
 function choose(){
  if(tile||stopped)return;
  const list=make('div',{className:'people'},panel());
  people.forEach((person,n)=>{const b=make('button',{type:'button',onclick:()=>{dismiss();if(tablet())invite(n);else say({op:'ask',n});}},list);
   face(person,b);b.append(person.name);b.setAttribute('aria-label',person.name);});
  make('button',{type:'button',className:'no',textContent:'✕',onclick:dismiss},choice);
 }
 // A contact may only propose. The picture and the decision stay on the tablet.
 function confirmPerson(n){
  const person=people[n];if(!person||tile||choice||stopped)return;
  const body=make('div',{className:'ask'},panel());face(person,body);make('span',{textContent:person.name},body);
  const row=make('div',{className:'answer'},choice);
  const no=()=>{dismiss();say({op:'closed'});};
  make('button',{type:'button',className:'yes',textContent:'✓',onclick:()=>{dismiss();invite(n);}},row).setAttribute('aria-label',person.name);
  make('button',{type:'button',className:'no',textContent:'✕',onclick:no},row);
  asked=setTimeout(no,45000);
 }
 async function invite(n){
  const person=people[n];if(!tablet()||!person||tile||stopped)return;
  const opened=open({person});say({op:'busy'});
  try{
   const r=await api('guestStart',{contact:person.key});
   if(tile!==opened){if(r?.id)api('end',{guestCall:r.id}).catch(()=>{});return;}
   if(!/^[a-f0-9]{48}$/.test(r?.id||''))throw Error('guest');
   opened.id=r.id;frame(opened,{id:r.id,role:'patient',caller:'patient',name:person.name});
  }catch(e){diag('GROUP_FAILED',{error:errorCode(e)});if(tile===opened)close();}
 }
 function open(value){
  const box=make('div',{id:'groupTile'});videos.append(box);videos.classList.add('group');
  const wait=make('div',{id:'groupWait'},box);if(value.person)face(value.person,wait);wait.append('⏳');
  tile={...value,box,wait};
  if(tablet())make('button',{id:'groupLeave',type:'button',textContent:'✕',onclick:()=>close()},box);
  refresh();return tile;
 }
 // Every request of the frame is mapped here. It never reaches the native bridge.
 function bridge(owner,child){
  const answer=(n,value,error)=>{if(tile===owner)child.reply(n,value,error||false);};
  return {
   request(n,action,raw){
    const body=JSON.parse(raw);let work;
    if(action==='consent')work=Promise.resolve({consent:{patient:false,peer:false}});
    else if(action==='ice')work=api('ice');
    else if(!['poll','signal','end'].includes(action))work=Promise.reject(Error('unavailable'));
    else if(owner.link)work=action==='end'?Promise.resolve({state:'idle'}):api('mesh',{...body,op:action,link:owner.link});
    else work=api(action,{...body,guestCall:owner.id});
    // Once media flows, a slow loop is enough for reconnects and hang-up.
    const pause=action==='poll'&&owner.connected?3000:0;
    work.then(v=>setTimeout(()=>answer(n,v),pause),e=>answer(n,null,{code:e?.code||'BACKEND_FAILURE'}));
   },
   ended(){if(tile===owner){if(owner.link)failed=owner.link;close(false);}},
   peerLanguage(language){if(tile===owner)heard=language;},
   diagnostic(event,raw){
    if(tile!==owner)return;
    if(event==='PEER_STATE'){const {state}=JSON.parse(raw);owner.connected=state==='connected';owner.wait.hidden=owner.connected;owner.wait.style.display=owner.connected?'none':'';}
    if(['PEER_STATE','TERMINAL_ERROR','RECONNECT'].includes(event))diag('GROUP_'+event,JSON.parse(raw));
   },
   question(){},language(){},speechGateReady(){},observeLocal(){},playArea(){},stopTranscription(){}
  };
 }
 function frame(owner,config){
  const f=make('iframe',{allow:'camera; microphone; autoplay',title:config.name||'REHAB'});
  // A frame that does not load or cannot be isolated ends only the third link.
  const broken=()=>{
   clearTimeout(limit);if(tile!==owner||stopped||owner.child)return;
   diag('GROUP_FAILED',{error:'FRAME'});
   if(owner.link){const n=(tries.get(owner.link)||0)+1;tries.set(owner.link,n);retryAt=Date.now()+3000;if(n>=3)failed=owner.link;}
   close(!owner.link);
  };
  const limit=setTimeout(broken,GroupCall.frameLimit||20000);
  f.onerror=broken;
  f.onload=()=>{try{load();}catch{owner.child=null;broken();}};
  const load=()=>{
   const child=f.contentWindow;if(tile!==owner||stopped)return;
   if(typeof child?.boot!=='function'){broken();return;}
   Object.defineProperty(child,'NativeCall',{value:bridge(owner,child),configurable:true,writable:true});
   // One camera and one microphone. The frame gets copies, never a second capture.
   Object.defineProperty(child.navigator.mediaDevices,'getUserMedia',{configurable:true,value:async()=>{
    if(!stream)throw new child.DOMException('','NotReadableError');
    return new child.MediaStream(stream.getTracks().map(t=>t.clone()));}});
   if(child.NativeCall===globalThis.NativeCall)throw Error('bridge');
   child.document.body.classList.add('embedded');owner.child=child;clearTimeout(limit);
   // The frame has no game of its own. On the tablet it only carries the guest's moves.
   const play=config.role==='patient';
   child.RehabPlay={boot(){},connection(){},close(){},opened(){if(play&&tile===owner)RehabPlay.setGuest(m=>child.groupPlay(m));},
    receive(m){if(play&&tile===owner)RehabPlay.fromGuest(m);}};
   child.boot({id:config.id,role:config.role,caller:config.caller,name:config.name||'REHAB',pairing:config.role==='patient'?cfg.pairing:'',
    uiLanguage:cfg.uiLanguage,language:cfg.language,leftControls:cfg.leftControls,microphone:!!stream?.getAudioTracks().length,
    camera:!!stream?.getVideoTracks().length,transcription:false,showSymbols:cfg.showSymbols,groupCalls:false});
   child.groupMicrophone(microphoneOn);
  };
  f.src='call.html';owner.box.prepend(f);
 }
 function close(tell=true){
  const old=tile;if(!old)return;
  tile=null;heard='';
  if(tablet())RehabPlay.setGuest(null);
  try{old.child?.shutdown();}catch{}
  if(tell&&old.id)api('end',{guestCall:old.id}).catch(()=>{});
  old.box.remove();videos.classList.remove('group');
  if(tablet())say({op:'closed'});
  refresh();
 }
 // A choice for two people does not cover a third. Each device states its own
 // caregiver-approved setting again for this exact link; one missing answer means no transcript.
 function agree(link){
  if(!link||link===agreed||agreeing||!preferenceSent)return;
  agreeing=true;
  api('consent',{enabled:cfg.transcription===true&&!stopRequested,shared:link}).then(()=>{agreed=link;},()=>{}).finally(()=>{agreeing=false;});
 }
 function observe(r){
  if(stopped)return;
  agree(tablet()?r.shared:r.mesh?.id);
  if(tablet()){
   if(!listed&&pc?.connectionState==='connected'){
    listed=true;
    api('guestContacts').then(v=>{people=(Array.isArray(v?.contacts)?v.contacts:[]).filter(p=>typeof p.key==='string'&&typeof p.name==='string').slice(0,12);refresh();offerList();})
     .catch(e=>{listed=false;diag('GROUP_FAILED',{error:errorCode(e)});});
   }
  }else{
   if(!greeted)greeted=say({op:'hello'});
   const link=r.mesh?.id;
   if(tile&&tile.link!==link)close(false);
   if(!tile&&link&&link!==failed&&started&&Date.now()>=retryAt){
    dismiss();const opened=open({link});
    frame(opened,{id:link,role:'peer',caller:r.mesh.offer?'peer':'patient'});
   }
  }
  refresh();
 }
 function offerList(){if(greeted&&people.length)say({op:'list',list:people.map(p=>p.name.slice(0,100))});}
 function receive(m){
  if(stopped)return;
  if(tablet()){
   if(m.op==='hello'){greeted=true;offerList();}
   if(m.op==='ask'&&Number.isSafeInteger(m.n))confirmPerson(m.n);
  }else{
   if(m.op==='list'&&Array.isArray(m.list))people=m.list.filter(x=>typeof x==='string'&&x&&x.length<=100).slice(0,12).map(name=>({name}));
   if(m.op==='busy')add.disabled=true;
   if(m.op==='closed')add.disabled=false;
   refresh();
  }
 }
 function microphone(on){microphoneOn=on;try{tile?.child?.groupMicrophone(on);}catch{}}
 // The patient's selected word goes to both contacts. The words are prepared once,
 // in the first contact's language; the other hears the same recording.
 function mirror(name,copy){const base=globalThis[name];globalThis[name]=(...args)=>{const result=base(...args);const child=tablet()&&tile?.connected?tile.child:null;if(child)try{copy(child,...args);}catch{}return result;};}
 function boot(){
  head.append(add);add.onclick=choose;
  const request=globalThis.api;
  globalThis.api=async(action,body)=>{const r=await request(action,body);if(action==='poll'&&!body?.guestCall&&r?.state==='accepted')setTimeout(()=>observe(r),0);return r;};
  mirror('cancelSpeech',child=>child.cancelSpeech());
  mirror('queueNativeAsset',(child,kind,url,version,rate)=>child.queueNativeAsset(kind,url,undefined,rate));
  mirror('sendSpeechMeaning',(child,m)=>child.groupSpeech(heard&&heard!==m.language?{...m,sourceLanguage:m.language,originalFallback:true}:m));
 }
 return {boot,receive,microphone,close:()=>{dismiss();close();add.hidden=true;}};
})();
