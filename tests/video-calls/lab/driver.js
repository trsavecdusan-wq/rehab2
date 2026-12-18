;(async function dualLab(){
 const note=s=>NativeCall.lab(s), sleep=ms=>new Promise(r=>setTimeout(r,ms)), q=s=>document.querySelector(s);
 let step='INIT';
 async function until(fn,key){
   step=key;
   for(let i=0;i<240;i++){try{if(await fn())return;}catch{}await sleep(250)}
   throw Error(key);
 }
 const waitButton=(sel,key)=>until(()=>q(sel)&&!q(sel).disabled&&q(sel).getBoundingClientRect().width>0,key);
 const click=async(sel,key)=>{await waitButton(sel,key);q(sel).click()};
 try{
  await until(()=>typeof cfg!=='undefined'&&cfg?.role&&pc?.connectionState==='connected','CONNECT');
  const first=pc,phone=cfg.role==='peer';note('CONNECTED');
  await until(async()=>{const r=[...(await pc.getStats()).values()].filter(v=>v.type==='inbound-rtp');
    return r.some(v=>v.kind==='video'&&v.framesDecoded>0)&&r.some(v=>v.kind==='audio'&&v.bytesReceived>0)},'MEDIA');
  note('MEDIA_OK');
  async function begin(i){
    if(phone){
      await click('#playToggle','TOGGLE');
      await until(()=>q('#playBoard')?.querySelectorAll('button').length>i,'MENU');
      q('#playBoard').querySelectorAll('button')[i].click();
    }else await click('#playBoard .yes','INVITATION');
  }
  async function complete(i,kind){
    globalThis.testTurn=null;
    await begin(i);
    await until(()=>globalThis.testTurn?.kind===kind,'START_'+kind.toUpperCase());
    let last=-1, moves=0;
    step='PLAY_'+kind.toUpperCase();
    for(let n=0;n<2000;n++){
      const g=globalThis.testTurn;
      if(stopped||pc!==first)throw Error();
      if(g?.done){
        if(!moves||kind==='lesson'&&g.round!==6)throw Error();
        note(kind==='lesson'?'LESSON_COMPLETE':'DURAK_COMPLETE');
        note('MOVES_'+moves);
        await sleep(1800);
        if(!phone)await click('#playBoard .no','EXIT');
        await until(()=>q('#playBoard').hidden,'CLOSE');
        return;
      }
      if(g?.mine&&g.rev!==last){
        const choices=[...document.querySelectorAll('.tiles .possible')];
        // Hand cards precede the take/pass button. A guide chooses six different items.
        const b=kind==='durak'?choices[0]:phone?choices[g.round]:choices.find(b=>b.textContent===g.prompt);
        if(b){last=g.rev;moves++;b.click();}
      }
      await sleep(110);
    }
    throw Error();
  }
  await complete(0,'durak');
  await sleep(1300);
  await complete(8,'lesson');
  if(first===pc&&pc.connectionState==='connected')note('CONTINUOUS');
 }catch(e){note('FAILED_'+step)}
})()