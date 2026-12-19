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
 const title=k=>icons[E.kinds.indexOf(k)]+' '+name(k);
 function send(data){
  if(local||stopped||channel?.readyState!=='open'||channel.bufferedAmount>131072)return false;
  try{channel.send(JSON.stringify({...data,call:cfg.id,type:'playV1'}));return true;}catch{return false;}
 }
 function opened(){
  if(!enabled)return;
  photoSent=false;send({op:'hello',...capability()});
  if(owner)sync();
 }
 function allow(games=true,lesson=true,photos=false,policy={}){
  modes={games,lesson,photos};levels=policy;enabled=games||lesson;if(channel?.readyState==='open')opened();}
 function connection(on){
  ready=on;clock(measuring());
  toggle.hidden=!other&&!state;
  toggle.disabled=!on&&!state;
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
 function create(kind,by){
  if(!permitted(kind)||!E.kinds.includes(kind))return;
  photo=null;
  if(local){reported=false;localHints=0;resumed=false;spent=0;started=performance.now();solo=E.start(kind,E.approvedLevel(levels[kind],()=>SoloGame.mayAdapt()));save();render();return;}
  if(!owner){send({op:'offer',kind,serial});return;}
  if(!host){host=E.session(++serial,kind,by,levels[kind],()=>NativeCall.mayAdapt());sync();}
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
  local=owner=visible=ready=true;soloLang=lang;
  try{const parsed=JSON.parse(json);if(parsed&&E.cards(parsed)&&!parsed.done&&E.legal(parsed).length)saved=parsed;}catch{}
  render();
 }
 function show(on){
  visible=on;clock(measuring());clearTimeout(tipTimer);board.hidden=!on;
  toggle.textContent=on?'↩ '+name('back'):'🎮 '+name('menu');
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
  if(!ready){line(name('offline'));return;}
  const g=local?(solo?E.view(solo,0):null):state?.game;
  if(!g&&!state){
   line(name('menu'),'lead');
   if(local&&saved)btn('▶ '+name('resume'),()=>{solo=saved;reported=false;localHints=0;resumed=true;spent=0;started=performance.now();render();});
   for(const k of E.kinds.filter(permitted))btn(title(k),()=>create(k));
   return;
  }
  if(!g){
   const incoming=actor()!==state.inviter;
   line(name(incoming?'invite':'waiting'),'lead');line(title(state.kind),'big');
   if(incoming)btn('✓ '+name('accept'),()=>act('accept')).className='yes';
   btn('✕ '+name(incoming?'no':'exit'),()=>act('exit')).className='no';
   return;
  }
  const mine=g.turn===actor();
  const result=g.done&&E.cards(g)?(g.hand.length?'lost':g.other?'won':'draw'):'done';
  line(title(g.kind)+' · '+name(g.done?result:mine?'turn':'wait'),'lead');
  if(g.kind==='lesson'&&!g.done){
   if(!g.paused||g.pausedBy===actor())btn(g.paused?'▶ '+name('resume'):'Ⅱ '+name('pause'),()=>act('pause'));
   if(g.paused){line(name('pause'));btn('✕ '+name('exit'),()=>act('exit'));return;}
   if(g.turn===1&&mine&&Number.isInteger(g.page))btn(name(g.page?'firstPage':'secondPage'),()=>act('page'));
   if(g.turn===1)line((g.correct?'✓ ':'')+name('guide'));
  }
  const area=line('','tiles');
  function option(x,label){
   const ok=g.moves.includes(x);
   const position=state?.rev;
   const b=btn(label,ok?()=>{if(local||position===state?.rev)act('move',x);}:null,area);
   if(ok)b.className='possible';return b;
  }
  if(E.cards(g)){
   const info=line('🂠 '+g.stock+' · '+name('trump')+' '+E.card(g.trump)+' · 👤 '+g.other);
   board.insertBefore(info,area);
   const table=line(g.board.map(E.card).join('  ')||'—','rowCards');board.insertBefore(table,area);
   g.hand.forEach(x=>option(x,E.card(x)));
   if(g.moves.includes(-2))option(-2,name('take'));
   if(g.moves.includes(-1))option(-1,name('pass'));
   line(name(g.taking?'taking':g.turn===g.attack?'attack':'defend'));
  }else if(g.kind==='memory'){
   area.classList.add('memory');
   g.tiles.forEach((v,i)=>option(i,v||'？'));line('👤 '+g.score[actor()]+'  ·  👥 '+g.score[1-actor()]);
  }else if(g.kind==='puzzle'){
   area.classList.add('puzzle');
   g.tiles.forEach((v,i)=>{
    const b=option(i,photo?'':String(v+1));
    if(photo){b.style.backgroundImage='url("data:image/jpeg;base64,'+photo+'")';b.style.backgroundPosition=(v%3)*50+'% '+Math.floor(v/3)*100+'%';}
    if(g.open.includes(i))b.classList.add('selected');
   });
   line(name('swap'));
   if(!local&&owner&&modes.photos&&!photo&&!g.done)btn('📷 '+name('choose'),()=>NativeCall.choosePhoto(state.id));
  }else{
   const q=line(g.prompt,'big');board.insertBefore(q,area);
   for(const [x,pic] of g.options){
    const b=option(x,pic);
    if(g.kind==='lesson'&&g.turn===0&&g.helped&&pic===g.prompt)b.classList.add('selected');
   }
   if(g.kind==='lesson'&&g.turn===0&&!g.helped)btn('? '+name('help'),()=>act('help'));
   line((g.correct===false?name('again')+' ':'')+g.round+' / 6');
  }
  const hint=(requested=false)=>{
   if(requested&&owner&&measuring())localHints++;
   area.classList.add('hint');
   if(E.cards(g)&&g.moves.length){
    const cards=[...area.querySelectorAll('.possible')];
    const suggested=cards.find(b=>b.textContent===E.card(g.moves.find(x=>x>=0)))||cards[0];
    suggested?.classList.add('selected');
   }
   if(E.cards(g)&&!el('rules'))line(name('rules')).id='rules';};
  if(!g.done&&mine&&g.kind!=='lesson'){btn('? '+name('help'),()=>{hint(true);});tipTimer=setTimeout(hint,20000);}
  btn('✕ '+name('exit'),()=>act('exit')).className='no';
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
  owner=cfg.role==='patient';toggle.textContent='🎮 '+name('menu');toggle.onclick=()=>show(!visible);
  if(!owner)allow();
  let drag;
  video.onpointerdown=e=>{
   if(!visible)return;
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
 return {boot,init,opened,receive,allow,close,voiceDone,setPhoto,connection};
})();
