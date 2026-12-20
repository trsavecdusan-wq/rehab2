// Hosted CI only. Actual bundled call page, fake Chrome capture devices,
// loopback-only broker, no TURN, no live service or media logs.
import http from 'node:http';
import {readFileSync,mkdtempSync,rmSync} from 'node:fs';
import {tmpdir} from 'node:os';
import {join} from 'node:path';
import {spawn} from 'node:child_process';
import {randomUUID} from 'node:crypto';

export async function verifyMedia(t,send){
  const files=new Map(['call.html','call.js','call-l10n.js','play-ui.js','play-engine.js','play.css'].map(name=>
    [name,readFileSync(new URL('../../app/src/main/assets/calls/'+name,import.meta.url))]));
  const prefix='/'+randomUUID()+'/';
  const results=new Map();
  const script=`(()=>{
    const index=Number(location.search.slice(1));
    const send=(op,body)=>fetch('wire/'+index+'/'+op,{method:'POST',body:JSON.stringify(body)});
    window.NativeCall={
      ended(){},
      request(n,op,json){send(op,JSON.parse(json)).then(async r=>{
        if(!r.ok)throw Error();reply(n,await r.json(),null);
      }).catch(()=>reply(n,null,{code:'BACKEND_FAILURE'}))}
    };
    window.onerror=()=>{send('stats',{state:'script-error',a:0,v:0});return true};
    boot({id:'job'+Math.floor(index/2),role:index%2?'peer':'patient',caller:'patient',
      language:'sl',uiLanguage:'sl',camera:true,microphone:true,transcription:false});
    setInterval(async()=>{
      let a=0,v=0;
      if(pc)for(const item of (await pc.getStats()).values()){
        if(item.type!=='inbound-rtp')continue;
        if(item.kind==='audio')a+=item.packetsReceived||0;
        if(item.kind==='video')v+=item.framesDecoded||0;
      }
      send('stats',{state:pc?.connectionState||'pending',a,v});
    },700);
  })();`;
  let done,fail;
  const completed=new Promise((ok,no)=>{done=ok;fail=no});
  const server=http.createServer(async(req,res)=>{
    const path=req.url.split('?')[0];
    if(!path.startsWith(prefix)){res.writeHead(404);res.end();return}
    const name=path.slice(prefix.length);
    if(!name){
      res.setHeader('content-type','text/html');
      res.end(Array.from({length:8},(_,i)=>'<iframe allow="microphone;camera;autoplay" src="call.html?'+i+'"></iframe>').join(''));return;
    }
    if(name==='probe.js'||files.has(name)){
      res.setHeader('content-type',name.endsWith('.html')?'text/html':name.endsWith('.css')?'text/css':'text/javascript');
      res.end(name==='probe.js'?script:name==='call.html'?files.get(name).toString().replace('</body>','<script src="probe.js"></script></body>'):files.get(name));
      return;
    }
    const route=/^wire\/([0-7])\/(\w+)$/.exec(name);
    if(!route||req.method!=='POST'){res.writeHead(404);res.end();return}
    try{
      const data=[];for await(const chunk of req)data.push(chunk);
      const body=JSON.parse(Buffer.concat(data));
      if(route[2]==='stats'){
        const {state,a,v}=body;
        const prior=results.get(route[1]);
        results.set(route[1],{state,a,v,at:Date.now(),flowing:state==='connected'&&prior?.v>0&&prior?.a>0&&v>prior.v&&a>prior.a});
        if(results.size===8&&[...results.values()].every(s=>s.flowing&&Date.now()-s.at<2500))done();
        res.end('{}');return;
      }
      res.end(JSON.stringify(await send(+route[1],route[2],body)));
    }catch{res.writeHead(400);res.end()}
  });
  await new Promise(resolve=>server.listen(0,'127.0.0.1',resolve));
  const folder=mkdtempSync(join(tmpdir(),'rehab-rtc-'));
  const child=spawn('google-chrome',['--headless','--disable-background-networking','--disable-sync',
    '--disable-dev-shm-usage','--no-first-run','--disable-background-timer-throttling',
    '--use-fake-device-for-media-stream','--use-fake-ui-for-media-stream','--autoplay-policy=no-user-gesture-required',
    '--user-data-dir='+folder,'http://127.0.0.1:'+server.address().port+prefix],{stdio:'ignore'});
  child.on('error',()=>fail(Error('Chrome not available')));
  child.on('exit',code=>fail(Error('Chrome exited '+code)));
  const timeout=setTimeout(()=>fail(Error('Missing media '+JSON.stringify([...results.values()]))),70000);
  try{
    await completed;
    t.diagnostic('Eight simultaneous endpoints with increasing audio packets and decoded video frames');
  }finally{
    clearTimeout(timeout);server.close();server.closeAllConnections();
    if(child.exitCode===null&&child.pid)await new Promise(ok=>{child.once('exit',ok);child.kill()});
    rmSync(folder,{recursive:true,force:true,maxRetries:4});
  }
}
