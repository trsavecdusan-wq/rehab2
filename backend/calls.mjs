import {randomBytes,createHash,createHmac} from 'node:crypto';
import {createCallStore} from './call-store.mjs';
const hash=s=>createHash('sha256').update(s).digest('hex');
const id=()=>randomBytes(24).toString('hex');
const valid=s=>typeof s==='string' && /^[A-Za-z0-9_-]{1,160}$/.test(s);
const fail=(status,message)=>{throw Object.assign(new Error(message),{status});};
export function createCalls({store=createCallStore(),now=Date.now}={}){
  const calls=new Map(), cache=new Map(), limits=new Map();let queue=Promise.resolve();
  async function record(owner,force=false){let c=cache.get(owner);if(!force && c && c.until>now())return structuredClone(c.value);const value=await store.get(owner);cache.set(owner,{value,until:now()+30000});return structuredClone(value);}
  async function save(owner,r){await store.put(owner,r);cache.delete(owner);}
  function reap(){for(const [k,c] of calls)if(c.expires<=now())calls.delete(k);for(const [k,c] of cache)if(c.until<=now())cache.delete(k);for(const [k,c] of limits)if(c.until<=now())limits.delete(k);}
  async function execute(action,b,token,device){
    reap();const owner=device?hash(token):String(token).split('.')[0];
    if(!/^[a-f0-9]{64}$/.test(owner))fail(401,'Unauthorized');
    const bucket=limits.get(owner)||{count:0,until:now()+60000};if(++bucket.count>180)fail(429,'Slow down');limits.set(owner,bucket);
    const r=await record(owner, ['configure','invite','claim','approve','revoke'].includes(action));
    r.contacts=Object.assign(Object.create(null),r.contacts);
    const entry=device?null:Object.entries(r.contacts).find(([,v])=>v.peerHash===hash(token));
    const contact=device?b.contact:entry?.[0], role=device?'patient':'peer';
    if(!device && action!=='claim' && !entry)fail(401,'Unauthorized');
    if(action==='claim'){
      if(device || typeof b.invite!=='string' || b.invite.length>180 || typeof b.secret!=='string' || !/^[a-f0-9]{64}$/.test(b.secret))fail(400,'Invalid claim');
      const found=Object.entries(r.contacts).find(([,v])=>v.inviteHash===hash(b.invite)&&v.inviteExpires>now());
      if(!found)fail(410,'Invitation expired or used');
      const [key,c]=found; const credential=owner+'.'+b.secret;
      c.peerHash=hash(credential);c.approved=c.inviteApproved===true;delete c.inviteApproved;c.confirmation=hash(credential).slice(0,8).toUpperCase();delete c.inviteHash;delete c.inviteExpires;
      await save(owner,r);for(const [callId,v] of calls)if(v.owner===owner&&v.contact===key)calls.delete(callId);
      return {contact:key,confirmation:c.confirmation,pending:!c.approved,approved:c.approved};
    }
    if(action==='configure'){
      if(!device || !valid(contact))fail(403,'Caregiver required');
      if(!r.contacts[contact]&&Object.keys(r.contacts).length>=50)fail(429,'Contact limit');
      r.contacts[contact]={...r.contacts[contact],outgoing:b.outgoing===true,incoming:b.incoming===true};
      await save(owner,r);
      for(const [key,c] of calls)if(c.owner===owner&&c.contact===contact && !(c.caller==='patient'?b.outgoing:b.incoming))calls.delete(key);
      return {saved:true};
    }
    const c=r.contacts[contact] || (device && action==='poll'?{}:null);
    if(action==='status' && device)return {contacts:Object.entries(r.contacts).map(([contact,c])=>({contact,approved:c.approved===true,pending:!!c.peerHash&&!c.approved,confirmation:c.confirmation||'',outgoing:c.outgoing,incoming:c.incoming}))};
    if(!c)fail(404,'Contact missing');
    if(action==='invite'){
      if(!device)fail(403,'Caregiver required');
      const code=owner+'.'+id();c.inviteHash=hash(code);c.inviteExpires=now()+900000;c.inviteApproved=true;
      await save(owner,r);return {invite:code,expiresIn:900};
    }
    if(action==='approve' || action==='revoke'){
      if(!device)fail(403,'Caregiver required');
      if(action==='approve') {if(!c.peerHash || b.confirmation!==c.confirmation)fail(409,'Confirm the phone code');c.approved=true;}
      else {delete c.peerHash;delete c.confirmation;delete c.inviteHash;delete c.inviteApproved;delete c.inviteExpires;c.approved=false;for(const [key,v] of calls)if(v.owner===owner&&v.contact===contact)calls.delete(key);}
      await save(owner,r);return {saved:true};
    }
    if(action==='status')return {approved:c.approved===true,confirmation:c.confirmation||'',canCall:c.incoming===true,canReceive:c.outgoing===true};
    if(!c.approved && !(device && action==='poll'))fail(403,'Caregiver approval required');
    if(action==='ice'){
      // Public Open Relay shared-auth service, explicitly documented for free use.
      // Operators can replace URLs/secret server-side without an APK update.
      const username=process.env.CALL_TURN_USERNAME||String(Math.floor(now()/1000)+3600);
      const credential=process.env.CALL_TURN_PASSWORD||createHmac('sha1',process.env.CALL_TURN_SECRET||'openrelayprojectsecret').update(username).digest('base64');
      return {iceServers:[{urls:(process.env.CALL_TURN_URLS||'turn:staticauth.openrelay.metered.ca:443?transport=tcp,turn:staticauth.openrelay.metered.ca:80?transport=udp').split(','),username,credential}],iceTransportPolicy:'relay'};
    }
    const allowed=call=>call.caller==='patient'?c.outgoing:c.incoming;
    if(action==='start'){
      if(!(device?c.outgoing:c.incoming))fail(403,'Call direction denied');
      if([...calls.values()].some(x=>x.owner===owner))fail(409,'Busy');
      if(calls.size>=100)fail(429,'Capacity');
      const key=id();calls.set(key,{owner,contact,caller:role,state:'ringing',expires:now()+45000,events:[],seq:0});return {id:key,caller:role};
    }
    if(action==='poll'){
      const found=b.id? [b.id,calls.get(b.id)]:[...calls].find(([,v])=>v.owner===owner && (device||v.contact===contact));
      const v=found?.[1];if(!v)return {state:'idle'};
      if(v.owner!==owner || (!device&&v.contact!==contact))fail(403,'Forbidden');
      const policy=r.contacts[v.contact];if(!policy?.approved || !(v.caller==='patient'?policy.outgoing:policy.incoming)){calls.delete(found[0]);return {state:'idle'};}
      return {id:found[0],contact:v.contact,state:v.state,caller:v.caller,events:v.events.filter(e=>e.from!==role&&e.seq>Number(b.after||0))};
    }
    const v=calls.get(b.id);if(!v)return {state:'idle'};
    if(v.owner!==owner || v.contact!==contact || !allowed(v))fail(403,'Forbidden');
    if(action==='end'){calls.delete(b.id);return {state:'idle'};}
    if(action==='accept'){
      if(v.state!=='ringing'||v.caller===role)fail(409,'Not an incoming call');v.state='accepted';v.expires=now()+7200000;return {accepted:true};
    }
    if(action==='signal'){
      if(v.state!=='accepted')fail(409,'Call not accepted');
      if(!['offer','answer','ice','restart'].includes(b.kind) || JSON.stringify(b.payload).length>60000 || v.events.length>=2000)fail(400,'Invalid signal');
      if((b.kind==='offer')!==(v.caller===role) && !['ice','restart'].includes(b.kind))fail(403,'Wrong signaling role');
      v.events.push({seq:++v.seq,from:role,kind:b.kind,payload:b.payload});return {sent:true};
    }
    fail(404,'Unknown call action');
  }
  return (action,body,token,device)=>{const job=queue.then(()=>execute(action,body,token,device));queue=job.catch(()=>{});return job;};
}
