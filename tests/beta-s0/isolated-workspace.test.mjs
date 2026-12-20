// Hosted regression. The client and service know only an ephemeral loopback
// address and a temporary certificate. No production config or device I/O.
import {test} from 'node:test';
import assert from 'node:assert/strict';
import {generateKeyPairSync,randomBytes,randomUUID} from 'node:crypto';
import {execFileSync} from 'node:child_process';
import {mkdtempSync,readFileSync,rmSync,copyFileSync} from 'node:fs';
import {join} from 'node:path';
import {tmpdir} from 'node:os';
import {createServer,request} from 'node:https';
import {once} from 'node:events';
import {createBackend} from '../../backend/server.mjs';
import {openWorkspaceHost} from '../../backend/workspace-host.mjs';
import {fingerprint} from '../../backend/workspace-link.mjs';
import {DatabaseSync} from 'node:sqlite';

test('private TLS service, typed picture requests, restart, restore and rollback isolation',async t=>{
  const dir=mkdtempSync(join(tmpdir(),'rehab-isolated-'));
  const key=randomBytes(32),cert=join(dir,'cert.pem'),tlsKey=join(dir,'tls.pem');
  let host,endpoint,adapter;
  async function stop(){
    if(endpoint?.listening){
      const ended=once(endpoint,'close');endpoint.close();await ended;
    }
    adapter?.close();host?.close();host=null;
  }
  t.after(async()=>{await stop();key.fill(0);rmSync(dir,{recursive:true,force:true})});
  execFileSync('openssl',['req','-x509','-newkey','ec','-pkeyopt','ec_paramgen_curve:prime256v1',
    '-nodes','-days','1','-subj','/CN=localhost','-addext','subjectAltName=IP:127.0.0.1',
    '-keyout',tlsKey,'-out',cert],{stdio:'ignore'});
  const ca=readFileSync(cert);
  const input={key,issuer:generateKeyPairSync('ed25519').publicKey,now:()=>1000,
    alarm:()=>{},push:async()=>({sent:true}),ice:()=>({iceServers:[]})};
  const forbidden=()=>{throw Error('No external service')};
  async function start(path){
    host=openWorkspaceHost({...input,path});
    await host.start();
    adapter=createBackend({deviceHashes:[],apiKey:'',now:input.now,fetcher:forbidden,delivery:forbidden,
      profiles:forbidden,usage:forbidden,calls:forbidden,workspace:host.request});
    endpoint=createServer({key:readFileSync(tlsKey),cert:ca,minVersion:'TLSv1.2'},(req,res)=>{
      if(req.method!=='POST'||!/^\/v1\/workspace\/[a-zA-Z]+$/.test(req.url))return res.writeHead(404).end();
      adapter.emit('request',req,res);
    });
    endpoint.listen(0,'127.0.0.1');await once(endpoint,'listening');
  }
  const post=(token,op,b={},expected=200)=>new Promise((resolve,reject)=>{
    const req=request({host:'127.0.0.1',port:endpoint.address().port,agent:false,ca,
      method:'POST',path:'/v1/workspace/'+op,headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'}},res=>{
      let value='';res.setEncoding('utf8');res.on('data',part=>value+=part);
      res.on('end',()=>{try{
        assert.equal(res.statusCode,expected);assert.equal(res.headers['cache-control'],'no-store');
        resolve(JSON.parse(value));
      }catch(e){reject(e)}});
    });
    req.setTimeout(3000,()=>req.destroy(Error('timeout')));req.on('error',reject);
    req.end(JSON.stringify({scope:'one',localProfile:'fixture',...b}));
  });
  const primary=join(dir,'initial.db'),snapshot=join(dir,'before.db'),upgrade=join(dir,'upgrade.db');
  await start(primary);
  const role=(role,extra)=>({key:'one',role,approved:true,localProfile:'fixture',...extra});
  async function enroll(device,principal,scopes,more={}){
    const token=randomUUID();
    await host.approve(fingerprint(token),{device,principal,scopes,revoked:false,expiresAt:90000,adminUntil:5000,...more});
    return token;
  }
  await host.access.provision('p','c',['caregiver']);
  const unit=['org','ward','admin'];
  await host.desk.provision(...unit);
  await host.desk.authorizePlacement('org','ward','p','c',3000);
  await host.desk.place(...unit,'p','bed');
  await host.desk.schedule(...unit,'n',{from:1,until:50000});
  await host.desk.assign(...unit,'n','station');
  const employee=await enroll('station','n',[role('employee',{org:'org',ward:'ward'})]);
  const c=await enroll('owner','c',[role('caregiver',{profile:'p'})]);
  const patient=await enroll('tablet','me',[],{joinProfile:'p',joinUntil:8000,localProfile:'fixture'});
  const {code}=await post(c,'issueLink',{name:'Tablet'});
  await post(patient,'joinLink',{code});
  const {scope}=(await post(patient,'profiles')).choices[0];
  await post(employee,'dashboard');
  await post(patient,'request',{scope,id:'need',symbol:'water'});
  await post(patient,'dashboard',{scope},403);
  await post(employee,'respond',{id:'need',op:'received',generation:0});
  await stop();
  // Quiescent, encrypted snapshot only. No replacement of the original.
  copyFileSync(primary,snapshot);copyFileSync(snapshot,upgrade);
  const trusted=readFileSync(snapshot);
  assert.ok(!trusted.includes(Buffer.from('water')));
  assert.throws(()=>openWorkspaceHost({...input,path:upgrade,key:randomBytes(32)}));
  const invalid=new DatabaseSync(upgrade);
  invalid.exec('UPDATE workspace_v1 SET ver=2');invalid.close();
  assert.throws(()=>openWorkspaceHost({...input,path:upgrade}));
  const restored=join(dir,'restored.db');copyFileSync(snapshot,restored);
  await start(restored);
  assert.equal((await post(patient,'status',{scope,id:'need'})).received,true);
  const rows=(await post(employee,'dashboard')).requests;
  assert.equal(rows.length,1);assert.equal(rows[0].symbol,'water');
  await post(employee,'respond',{op:'accept',id:'need',generation:0});
  await post(employee,'ice',{id:'need',generation:1},403);
  await post(employee,'respond',{op:'end',id:'need',generation:1});
  assert.equal((await post(employee,'dashboard')).requests.length,0);
  assert.deepEqual(readFileSync(primary),trusted);
  assert.deepEqual(readFileSync(snapshot),trusted);
});
