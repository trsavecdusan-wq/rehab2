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
  await begin(0);
  await until(()=>q('.rowCards'),'CARDS');
  await sleep(900);
  if(q('.tiles .possible')&&q('.rowCards').textContent==='—')q('.tiles .possible').click();
  await until(()=>q('.rowCards')&&q('.rowCards').textContent!=='—','MOVE');
  note('DURAK_OK');
  if(!phone){await sleep(2500);await click('#playBoard .no','EXIT')}
  await until(()=>q('#playBoard').hidden,'CLOSE');
  await sleep(1500);await begin(8);
  if(phone)await click('.tiles .possible','TEACH');
  else {await until(()=>[...document.querySelectorAll('.tiles .possible')].some(b=>b.textContent.includes('🍎')),'APPLE');
    [...document.querySelectorAll('.tiles .possible')].find(b=>b.textContent.includes('🍎')).click();note('ANSWER')}
  if(phone){await until(()=>document.querySelectorAll('.tiles .possible').length===12,'LESSON');note('LESSON_OK')}
  if(first===pc&&pc.connectionState==='connected')note('CONTINUOUS');
  if(phone){await sleep(2500);await click('#playBoard .no','END_LESSON')}
 }catch(e){note('FAILED_'+step)}
})()