import { randomBytes, randomUUID, createHash, timingSafeEqual } from 'node:crypto';

// Package D foundation, deliberately not mounted in the production router.
// transaction(fn) MUST provide serializable durable read/modify/write before enabling real endpoints.
const digest = value => createHash('sha256').update(value).digest('hex');
const equal = (a,b) => typeof a==='string' && typeof b==='string' && a.length===b.length && timingSafeEqual(Buffer.from(a),Buffer.from(b));
const requireValue = (ok, code) => {if(!ok) throw new Error(code);};
const safeId = v => typeof v==='string' && !Object.hasOwn(Object.prototype,v) && /^(?!__|constructor$|prototype$)[a-zA-Z0-9][a-zA-Z0-9_-]{0,95}$/.test(v);
const allowedRoles = new Set(['patient','contact','caregiver','therapist']);
const synchronizedKinds = new Set(['profile','contact','learning','statistics','progress','callHistory','contentManifest']);
export class PatientDevices {
  constructor(transaction,{now=()=>Date.now()}={}) { this.tx=transaction;this.now=now; }
  // Provisioning is an administrative server operation, never a request body containing its own role.
  async provision(patient,principal,roles) {
    requireValue(safeId(patient)&&safeId(principal),'INVALID_ID');
    requireValue(roles.length>0&&roles.every(r=>allowedRoles.has(r)),'INVALID_ROLE');
    return this.tx(s=> {s.patients??={};requireValue(!s.patients[patient],'ALREADY_EXISTS');
      s.sequence=(s.sequence??0)+1;s.patients[patient]={number:s.sequence,roles:{[principal]:[...new Set(roles)]},devices:{},invites:{},calls:{},records:{},events:{}};return s.sequence;});
  }
  patient(s,id){requireValue(safeId(id),'INVALID_ID');const p=s.patients?.[id];requireValue(p,'UNKNOWN_PATIENT');return p;}
  role(p,principal,roles){requireValue(safeId(principal),'INVALID_ID');requireValue(Object.hasOwn(p.roles,principal)&&p.roles[principal]?.some(r=>roles.includes(r)),'FORBIDDEN');}
  device(p,credential){requireValue(safeId(credential.id),'INVALID_ID');const d=p.devices[credential.id];requireValue(d&&!d.revoked&&equal(d.hash,digest(credential.token??'')),'UNAUTHORIZED_DEVICE');return d;}
  async invitation(patient,principal,name){return this.tx(s=>{const p=this.patient(s,patient);this.role(p,principal,['caregiver']);const secret=randomBytes(32).toString('base64url');
    p.invites[digest(secret)]={expires:this.now()+24*60*60*1000,name:String(name).slice(0,100),used:false};return {code:secret,expires:p.invites[digest(secret)].expires};});}
  async enroll(patient,code){return this.tx(s=>{const p=this.patient(s,patient),i=p.invites[digest(code??'')];requireValue(i&&!i.used&&i.expires>this.now(),'EXPIRED_OR_USED');
    i.used=true;const id=randomUUID(),token=randomBytes(32).toString('base64url');p.devices[id]={hash:digest(token),name:i.name,incoming:true,revoked:false};return {id,token};});}
  async revoke(patient,principal,id){return this.tx(s=>{const p=this.patient(s,patient);this.role(p,principal,['caregiver']);requireValue(safeId(id)&&Object.hasOwn(p.devices,id),'UNKNOWN_DEVICE');p.devices[id].revoked=true;
    for(const c of Object.values(p.calls)) {c.ringing=c.ringing.filter(v=>v!==id);if(c.accepted===id)c.state='ended';}});}
  async incoming(patient,callId,principal){return this.tx(s=>{const p=this.patient(s,patient);this.role(p,principal,['contact','caregiver','therapist']);
    requireValue(safeId(callId),'INVALID_ID');requireValue(!p.calls[callId],'DUPLICATE_CALL');const ringing=Object.entries(p.devices).filter(([,d])=>!d.revoked&&d.incoming).map(([id])=>id);
    requireValue(ringing.length>0,'NO_ALLOWED_DEVICE');p.calls[callId]={state:'ringing',ringing,accepted:null};return ringing;});}
  async accept(patient,callId,credential){return this.tx(s=>{const p=this.patient(s,patient);this.device(p,credential);requireValue(safeId(callId),'INVALID_ID');const c=p.calls[callId];requireValue(c,'UNKNOWN_CALL');
    if(c.state==='active'&&c.accepted===credential.id)return {accepted:true,alreadyAccepted:true,stopRinging:[]};
    requireValue(c.state==='ringing'&&c.ringing.includes(credential.id),'CALL_ALREADY_HANDLED');
    const stopRinging=c.ringing.filter(id=>id!==credential.id);c.state='active';c.accepted=credential.id;c.ringing=[];
    // Losing devices receive handledElsewhere, never a missed-call record.
    return {accepted:true,stopRinging,reason:'handledElsewhere'};});}
  async end(patient,callId,credential){return this.tx(s=>{const p=this.patient(s,patient);this.device(p,credential);requireValue(safeId(callId),'INVALID_ID');const c=p.calls[callId];requireValue(c&&c.accepted===credential.id,'FORBIDDEN');c.state='ended';c.ringing=[];});}
  async grantRoles(patient,principal,target,roles){return this.tx(s=>{const p=this.patient(s,patient);this.role(p,principal,['caregiver']);requireValue(safeId(target),'INVALID_ID');requireValue(roles.every(r=>allowedRoles.has(r)),'INVALID_ROLE');p.roles[target]=[...new Set(roles)];});}
  async read(patient,principal,kind) {return this.tx(s=>{const p=this.patient(s,patient);this.role(p,principal,kind==='contact'?['caregiver','patient']:['caregiver','therapist','patient']);requireValue(synchronizedKinds.has(kind),'UNSUPPORTED_KIND');return structuredClone(p.records[kind]??{});});}
  async sync(patient,credential,event) {return this.tx(s=>{const p=this.patient(s,patient);this.device(p,credential);
    requireValue(synchronizedKinds.has(event.kind),'DEVICE_LOCAL_OR_UNSUPPORTED');
    requireValue(safeId(event.id)&&safeId(event.eventId),'INVALID_ID');
    requireValue(Number.isSafeInteger(event.expected)&&event.expected>=0,'INVALID_REVISION');
    const body=JSON.stringify(event);requireValue(Buffer.byteLength(body)<=256*1024,'EVENT_TOO_LARGE');
    const hash=digest(body),prior=p.events[event.eventId];
    if(prior){requireValue(prior.hash===hash,'EVENT_ID_CONFLICT');return {revision:prior.revision,repeated:true};}
    const records=p.records[event.kind]??={};const old=records[event.id];requireValue((old?.revision??0)===event.expected,'REVISION_CONFLICT');
    const revision=event.expected+1;records[event.id]={revision,value:structuredClone(event.value)};p.events[event.eventId]={hash,revision};return {revision,repeated:false};});}
}
