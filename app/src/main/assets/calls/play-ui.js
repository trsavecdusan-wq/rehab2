'use strict';
globalThis.RehabPlay=(()=>{
 const E=PlayEngine, el=id=>document.getElementById(id);
 const board=el('playBoard'),toggle=el('playToggle'),video=el('videos');
 const icons=['🂡','🃏','🧠','🍎','🧺','🔷','🧼','🧩','📚'];
 let spent=0,localHints=0,resumed=false;
 function clock(on){
  if(started)spent+=performance.now()-started;
  started=on?performance.now():0;
 }
 function measuring(){return visible&&ready&&!document.hidden&&!reported&&(local?solo:state?.game)&&!state?.game?.paused;}
 document.addEventListener('visibilitychange',()=>clock(measuring()));
 let modes={games:true,lesson:false,photos:false},remote={games:true},levels={},spoken='',started=0,reported=false;
 const permitted=k=>k==='lesson'?(!local&&modes.lesson&&remote.lesson):modes.games&&remote.games;
 const capability=()=>({games:modes.games,lesson:modes.lesson});
 function report(g,declined=false){
  if(!owner||reported||(!g&&!declined))return;
  reported=true;clock(false);
  const outcome=declined?'DECLINED':!g.done?'STOPPED':E.cards(g)?(g.hand.length?'LOST':g.other?'WON':'DRAW'):'COMPLETED';
  const event={kind:g?.kind||state.kind,outcome,level:g?.level||2,ms:Math.round(spent),
   ...E.contribution(g,localHints),resumed:local&&resumed};
  (local?SoloGame:NativeCall).practice?.(JSON.stringify(event));
 }
 let local=false,owner=false,enabled=false,ready=false,visible=false,other=false;
 let photoSent=false,retryTimer;
 function retry(){
  if(!owner||retryTimer||stopped)return;
  retryTimer=setTimeout(()=>{retryTimer=null;if(!stopped&&channel?.readyState==='open')sync();},600);
 }
 let host,state,solo,saved,photo=null,serial=0,soloLang,tipTimer,botTimer,invited,voiceToken=0;
 const name=k=>globalThis.REHAB_CALL_I18N.packs[local?soloLang:cfg.uiLanguage]['web.play.'+k];
 const actor=()=>owner?0:1;
 const title=k=>icons[E.kinds.indexOf(k)]+(owner?'':' '+name(k));
 // The patient does not read, alone or in a call. Contacts keep the words.
 // Words remain as accessible names.
 const say=(symbol,key)=>owner?symbol:symbol+' '+name(key);
 const words=(symbol,key)=>owner?symbol:name(key);
 function send(data){
  if(local||stopped||channel?.readyState!=='open'||channel.bufferedAmount>131072)return false;
  try{channel.send(JSON.stringify({...data,call:cfg.id,type:'playV1'}));return true;}catch{return false;}
 }
 // The tablet runs the game. A guest has its own channel and gets only its own view.
 let guest=null,guestReady=false;
 function sendGuest(m){return !!guest&&!stopped&&guest(m)===true;}
 function setGuest(link){
  guest=link||null;
  if(!guest){guestReady=false;if(host?.leave())sync();}
  else if(enabled)sendGuest({op:'hello',...capability()});
 }
 function fromGuest(m){
  if(!owner||local||!enabled||stopped||!guest)return;
  if(m.op==='hello'||m.op==='ok'){
   guestReady=true;if(m.op==='hello')sendGuest({op:'ok',...capability()});syncGuest();return;
  }
  if(!guestReady)return;
  if(m.op==='offer'&&E.kinds.includes(m.kind)&&!E.cards({kind:m.kind})&&!host&&m.serial===serial)create(m.kind,2);
  else if(m.op==='act'&&host){host.act(2,m);sync();}
  else syncGuest();
 }
 function syncGuest(){if(guestReady)sendGuest({op:'state',serial,s:host?.state(2)??null});}
 function opened(){
  if(!enabled)return;
  photoSent=false;send({op:'hello',...capability()});if(owner)sendGuest({op:'hello',...capability()});
  if(owner)sync();
 }
 function allow(games=true,lesson=true,photos=false,policy={}){
  modes={games,lesson,photos};levels=policy;enabled=games||lesson;if(channel?.readyState==='open')opened();}
 function connection(on){
  ready=on&&enabled&&E.kinds.some(permitted)&&(local||typeof pc==='undefined'||pc?.connectionState==='connected');clock(measuring());
  toggle.hidden=(!other||!ready)&&!state;
  toggle.disabled=!ready&&!state;
  if(visible)render();
 }
 function receive(m){
  if(!enabled||stopped)return;
  if(m.op==='hello'||m.op==='ok'){
   remote={games:m.games!==false,lesson:m.lesson===true};other=true;connection(true);
   if(m.op==='hello'){send({op:'ok',...capability()});if(owner)sync();}
   return;
  }
  if(!other)return;
  if(owner){
   if(m.op==='offer'&&E.kinds.includes(m.kind)&&!host&&m.serial===serial)create(m.kind,1);
   else if(m.op==='act'&&host){host.act(1,m);sync();}
   else if(m.op==='sync'||m.op==='offer')sync();
  }else if(m.op==='state'&&Number.isSafeInteger(m.serial)&&m.serial>=serial){
   const s=m.s;
   if(s&&(!permitted(s.kind)||!E.kinds.includes(s.kind)||s.id!==m.serial||!Number.isSafeInteger(s.rev)))return;
   if(s&&state?.id===s.id&&s.rev<state.rev)return;
   serial=m.serial;
   receiveState(s);
  }else if(!owner&&m.op==='photo'&&state?.game?.kind==='puzzle'&&m.id===state.id&&!photo&&
           typeof m.jpeg==='string'&&/^\/9j\/[A-Za-z0-9+/=]{1,19000}$/.test(m.jpeg)){
   photo=m.jpeg;if(visible)render();
  }
 }
 function sync(){
  const s=host?.state(0);
  if(!send({op:'state',serial,s:host?.state(1)??null}))retry();
  syncGuest();
  if(!photoSent&&photo&&s?.game?.kind==='puzzle'){photoSent=send({op:'photo',id:s.id,jpeg:photo});if(!photoSent)retry();}
  if(s?.ended)host=null;
  receiveState(s);
 }
 function receiveState(s){
  const fresh=s&&state?.id!==s.id,had=!!state;
  if(s?.ended&&state?.game)report(s.game);
  if(fresh){reported=false;localHints=0;started=spent=0;spoken='';}
  state=s&&!s.ended?s:null;
  clock(measuring());
  if(state?.game?.done)report(state.game);
  if(!state){stopVoice();photoSent=false;photo=null;if(had)show(false);return;}
  if(fresh){
   show(true);
   if(owner&&s.inviter===1&&!s.game&&invited!==s.id){
    invited=s.id;
    const token=++voiceToken;
    if(microphoneGate.hold('invite',token)){
     try{NativeCall.invitation(s.kind,token);}catch{voiceDone(token);}
    }else microphoneGate.release('invite',token);
   }
  }else if(visible)render();
  if(owner&&state.game){
   const g=state.game;
   const key=g.kind==='lesson'&&!g.paused&&g.turn===0&&visible?state.id+'-'+g.round:'';
   if(key!==spoken||!key){
    stopVoice();spoken=key;
    if(key){
     const token=++voiceToken;
     if(microphoneGate.hold('invite',token)){
      try{NativeCall.invitation('item'+g.options.find(([i,s])=>s===g.prompt)[0],token);}catch{voiceDone(token);}
     }else microphoneGate.release('invite',token);
    }
   }
  }
 }
 function voiceDone(token){microphoneGate.releaseAfter('invite',token,SPEECH_OUTPUT_TAIL_MS);}
 function stopVoice(){if(!local&&voiceToken)NativeCall.cancelInvitation?.();}
 function create(kind,by=0){
  if(!permitted(kind)||!E.kinds.includes(kind))return;
  photo=null;
  if(local){reported=false;localHints=0;resumed=false;spent=0;started=performance.now();solo=E.start(kind,E.approvedLevel(levels[kind],()=>SoloGame.mayAdapt()));save();render();return;}
  if(!owner){send({op:'offer',kind,serial});return;}
  if(!host){host=E.session(++serial,kind,by,levels[kind],()=>NativeCall.mayAdapt(),()=>guestReady?3:2);sync();}
 }
 function act(action,x){
  if(local){
   if(action==='exit'){report(solo);solo=null;clearTimeout(botTimer);}
   else if(!E.move(solo,0,x))return;
   if(solo&&!E.cards(solo))solo.turn=0;
   save();render();return;
  }
  if(!state)return;
  if(owner&&action==='exit'&&!state.game&&state.inviter===1)report(null,true);
  const m={op:'act',action,x,id:state.id,rev:state.rev};
  if(owner){if(host?.act(0,m))sync();}
  else if(!send(m)){connection(false);setTimeout(opened,800);}
 }
 function save(){
  if(solo?.done)report(E.view(solo,0));
  if(solo&&E.cards(solo)){
   saved=solo.done?null:JSON.parse(JSON.stringify(solo));
   SoloGame.save(JSON.stringify(saved));
  }
 }
 function init(lang,json,policy={}){
  levels=policy;
  local=owner=visible=ready=true;board.classList.add('pictures');soloLang=lang;
  try{const parsed=JSON.parse(json);if(parsed&&E.cards(parsed)&&!parsed.done&&E.legal(parsed).length)saved=parsed;}catch{}
  render();
 }
 function show(on){
  visible=on;clock(measuring());clearTimeout(tipTimer);board.hidden=!on;
  toggle.textContent=on?say('↩','back'):say('🎮','menu');toggle.setAttribute('aria-label',name(on?'back':'menu'));
  document.body.classList.toggle('playing',on);
  video.style.left=video.style.top='';
  if(!on){spoken='';stopVoice();video.classList.remove('mini');}
  NativeCall.playArea?.(on);
  if(on){render();if(owner&&state?.game?.kind==='lesson'&&!spoken)receiveState(state);}
 }
 function line(text,cls=''){
  const n=document.createElement('div');n.textContent=text;n.className=cls;board.append(n);return n;
 }
 function btn(text,f,parent=board){
  const b=document.createElement('button');b.textContent=text;b.onclick=f;b.disabled=!f;parent.append(b);return b;
 }
 function render(){
  clearTimeout(tipTimer);clearTimeout(botTimer);board.textContent='';
  if(!ready){line(words('📵','offline')).setAttribute('aria-label',name('offline'));return;}
  const g=local?(solo?E.view(solo,0):null):state?.game;
  if(!g&&!state){
   if(!owner)line(name('menu'),'lead');
   const menu=owner?line('','menu'):board;
   if(local&&saved)btn('▶ '+title(saved.kind),()=>{solo=saved;reported=false;localHints=0;resumed=true;spent=0;started=performance.now();render();},menu).setAttribute('aria-label',name('resume'));
   for(const k of E.kinds.filter(permitted)){const b=btn(title(k),()=>create(k),menu);if(owner)b.setAttribute('aria-label',name(k));}
   return;
  }
  if(!g){
   const incoming=actor()!==state.inviter;
   line(owner?(incoming?'👤 👉':'⏳'):name(incoming?'invite':'waiting'),'lead').setAttribute('aria-label',name(incoming?'invite':'waiting'));line(title(state.kind),'big');
   if(incoming){const yes=btn(say('✓','accept'),()=>act('accept'));yes.className='yes';yes.setAttribute('aria-label',name('accept'));}
   const no=btn(say('✕',incoming?'no':'exit'),()=>act('exit'));no.className='no';no.setAttribute('aria-label',name(incoming?'no':'exit'));
   return;
  }
  const mine=g.turn===actor();
  const result=g.done&&E.cards(g)?(g.hand.length?'lost':g.other?'won':'draw'):'done';
  const status=g.done?result:mine?'turn':'wait';
  line(owner?({lost:'🔁',won:'🏆',draw:'🤝',done:'🎉',turn:'👉',wait:'⏳'})[status]:title(g.kind)+' · '+name(status),'lead').setAttribute('aria-label',name(status));
  if(g.kind==='lesson'&&!g.done){
   if(!g.paused||g.pausedBy===actor())btn(g.paused?say('▶','resume'):say('Ⅱ','pause'),()=>act('pause')).setAttribute('aria-label',name(g.paused?'resume':'pause'));
   if(g.paused){line(words('⏸','pause'));btn(say('✕','exit'),()=>act('exit')).setAttribute('aria-label',name('exit'));return;}
   if(g.turn===1&&mine&&Number.isInteger(g.page))btn(name(g.page?'firstPage':'secondPage'),()=>act('page'));
   if(g.turn===1)line((g.correct?'✓ ':'')+words('👤','guide'));
  }
  const area=line('','tiles');
  function option(x,label){
   const ok=g.moves.includes(x);
   const position=state?.rev;
   const b=btn(label,ok?()=>{if(local||position===state?.rev)act('move',x);}:null,area);
   if(ok)b.className='possible';return b;
  }
  if(E.cards(g)){
   const info=line('🂠 '+g.stock+' · '+words('★','trump')+' '+E.card(g.trump)+' · 👤 '+g.other);
   board.insertBefore(info,area);
   const table=line(g.board.map(E.card).join('  ')||'—','rowCards');board.insertBefore(table,area);
   g.hand.forEach(x=>{const b=option(x,E.card(x));if(/[♥♦]/.test(b.textContent))b.style.color='#b3142b';});
   if(g.moves.includes(-2))option(-2,words('✋','take')).setAttribute('aria-label',name('take'));
   if(g.moves.includes(-1))option(-1,words('✅','pass')).setAttribute('aria-label',name('pass'));
   if(!owner)line(name(g.taking?'taking':g.turn===g.attack?'attack':'defend'));
  }else if(g.kind==='memory'){
   area.classList.add('memory');
   g.tiles.forEach((v,i)=>option(i,v||'？'));line('👤 '+g.score[actor()]+'  ·  👥 '+g.score.filter((_,i)=>i!==actor()).join('  ·  👥 '));
  }else if(g.kind==='puzzle'){
   area.classList.add('puzzle');
   g.tiles.forEach((v,i)=>{
    const b=option(i,photo?'':String(v+1));
    if(photo){b.style.backgroundImage='url("data:image/jpeg;base64,'+photo+'")';b.style.backgroundPosition=(v%3)*50+'% '+Math.floor(v/3)*100+'%';}
    if(g.open.includes(i))b.classList.add('selected');
   });
   if(!owner)line(name('swap'));
   if(!local&&owner&&modes.photos&&!photo&&!g.done&&g.players!==3)btn('📷 '+name('choose'),()=>NativeCall.choosePhoto(state.id));
  }else{
   const q=line(g.prompt,'big');board.insertBefore(q,area);
   for(const [x,pic] of g.options){
    const b=option(x,pic);
    if(g.kind==='lesson'&&g.turn===0&&g.helped&&pic===g.prompt)b.classList.add('selected');
   }
   if(g.kind==='lesson'&&g.turn===0&&!g.helped)btn('? '+name('help'),()=>act('help'));
   line((g.correct===false?words('↻','again')+' ':'')+g.round+' / 6');
  }
  const hint=(requested=false)=>{
   if(requested&&owner&&measuring())localHints++;
   area.classList.add('hint');
   if(E.cards(g)&&g.moves.length){
    const cards=[...area.querySelectorAll('.possible')];
    const suggested=cards.find(b=>b.textContent===E.card(g.moves.find(x=>x>=0)))||cards[0];
    suggested?.classList.add('selected');
   }
   if(!owner&&E.cards(g)&&!el('rules'))line(name('rules')).id='rules';};
  if(!g.done&&mine&&g.kind!=='lesson'){btn(say(owner?'💡':'?','help'),()=>{hint(true);}).setAttribute('aria-label',name('help'));tipTimer=setTimeout(hint,20000);}
  const leave=btn(local?'🎲':say('✕','exit'),()=>act('exit'));leave.setAttribute('aria-label',name('exit'));if(!local)leave.className='no';
  if(local&&!mine&&!g.done){
   const current=solo;
   botTimer=setTimeout(()=>{
    if(current!==solo)return;
    const x=E.bot(solo);
    if(E.move(solo,1,x)){save();render();}
   },950);
  }
 }
 function setPhoto(id,jpeg){if(owner&&state?.id===id&&state.game?.kind==='puzzle'&&!photo){photo=jpeg;sync();}}
 function boot(){
  owner=cfg.role==='patient';board.classList.toggle('pictures',owner);toggle.textContent=say('🎮','menu');toggle.setAttribute('aria-label',name('menu'));toggle.onclick=()=>show(!visible);
  if(!owner)allow();
  let drag;
  video.onpointerdown=e=>{
   if(!visible||e.target.closest?.('button'))return;
   const box=video.getBoundingClientRect();
   drag={x:e.clientX-box.left,y:e.clientY-box.top,startX:e.clientX,startY:e.clientY};
   video.setPointerCapture(e.pointerId);
  };
  video.onpointermove=e=>{
   if(!drag||!visible)return;
   video.style.left=Math.max(0,Math.min(innerWidth-video.offsetWidth,e.clientX-drag.x))+'px';
   video.style.top=Math.max(52,Math.min(innerHeight-56-video.offsetHeight,e.clientY-drag.y))+'px';
  };
  video.onpointerup=e=>{if(drag&&Math.hypot(e.clientX-drag.startX,e.clientY-drag.startY)<8)video.classList.toggle('mini');drag=null;};
  video.onpointercancel=()=>{drag=null;};
 }
 function close(){if(owner&&state?.game)report(state.game);clearTimeout(retryTimer);clearTimeout(tipTimer);clearTimeout(botTimer);photo=null;state=host=null;stopVoice();}
 return {setGuest,fromGuest,boot,init,opened,receive,allow,close,voiceDone,setPhoto,connection};
})();
