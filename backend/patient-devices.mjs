import { randomBytes, randomUUID, createHash, timingSafeEqual } from 'node:crypto';

// Package D foundation, deliberately not mounted in the production router.
// transaction(fn) MUST provide serializable durable read/modify/write before enabling real endpoints.
const digest = value => createHash('sha256').update(value).digest('hex');
const equal = (a,b) => typeof a==='string' && typeof b==='string' && a.length===b.length && timingSafeEqual(Buffer.from(a),Buffer.from(b));
const requireValue = (ok, code) => {if(!ok) throw new Error(code);};
export const safeId = v => typeof v==='string' && !Object.hasOwn(Object.prototype,v) && /^(?!__|constructor$|prototype$)[a-zA-Z0-9][a-zA-Z0-9_-]{0,95}$/.test(v);
const allowedRoles = new Set(['patient','contact','caregiver','therapist']);
// Opaque record IDs. Files are immutable encrypted chunks referenced by a versioned manifest.
// No invitation, PIN, access key, local OS preference or hardware settings namespace.
const synchronizedKinds = new Set([
  'layout','contentManifest','imageChunk','speechChunk','translation','contact',
  'callHistory','profile','learning','statistics','progress','aiMemory',
  'proposal','favorite','reporting','language','reportLocale','plan','lessonReset'
]);
export const immutable = new Set(['statistics','learning','callHistory','imageChunk','speechChunk']);
const exactKeys = (obj,keys) => obj && typeof obj==='object' && !Array.isArray(obj) &&
  Object.keys(obj).length===keys.length && keys.every(k=>Object.hasOwn(obj,k));
const encoded = (v,min,max) => {
  if(typeof v!=='string'||v.length>max*2)return false;
  const bytes=Buffer.from(v,'base64url');
  return bytes.length>=min && bytes.length<=max && bytes.toString('base64url')===v;
};
// Caller seals content on the device. Bind patient, kind, id, eventId, expected and deleted
// as authenticated metadata. A tombstone is authenticated too, and retains its revision.
export function normalize(event){
  const {kind,id,eventId,expected,value,deleted=false}=event;
  requireValue(synchronizedKinds.has(kind),'DEVICE_LOCAL_OR_UNSUPPORTED');
  requireValue(safeId(id)&&safeId(eventId),'INVALID_ID');
  requireValue(Number.isSafeInteger(expected)&&expected>=0&&expected<Number.MAX_SAFE_INTEGER,'INVALID_REVISION');
  requireValue(exactKeys(event,['kind','id','eventId','expected','value',...(Object.hasOwn(event,'deleted')?['deleted']:[])]) &&
    typeof deleted==='boolean' && exactKeys(value,['v','nonce','ciphertext']) && value.v===1 &&
    encoded(value.nonce,12,12) && encoded(value.ciphertext,17,192*1024),'SEALED_RECORD_REQUIRED');
  const normalized={kind,id,eventId,expected,deleted,value:{v:1,nonce:value.nonce,ciphertext:value.ciphertext}};
  requireValue(Buffer.byteLength(JSON.stringify(normalized))<=256*1024,'EVENT_TOO_LARGE');
  return normalized;
}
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
  async rename(patient,principal,id,name){
    return this.tx(s=>{
      const p=this.patient(s,patient);this.role(p,principal,['caregiver']);
      requireValue(safeId(id)&&p.devices[id]&&!p.devices[id].revoked,'UNKNOWN_DEVICE');
      requireValue(typeof name==='string' && name.trim() && name.length<=80 && !/[\x00-\x1f\x7f]/.test(name),'INVALID_NAME');
      p.devices[id].name=name.trim();
      return {id,name:p.devices[id].name};
    });
  }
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
  async read(patient,principal,kind) {
    return this.tx(s=>{
      const p=this.patient(s,patient);
      this.role(p,principal,['caregiver','patient']);
      requireValue(synchronizedKinds.has(kind),'UNSUPPORTED_KIND');
      return structuredClone(p.records[kind]??{});
    });
  }
  async sync(patient,credential,event) {
    return this.tx(s=>{
      const p=this.patient(s,patient);
      this.device(p,credential);
      const row=normalize(event);
      const {kind,id,eventId,expected,deleted}=row;
      const hash=digest(JSON.stringify(row)),prior=p.events[eventId];
      if(prior){
        requireValue(prior.hash===hash,'EVENT_ID_CONFLICT');
        return {revision:prior.revision,repeated:true};
      }
      const records=p.records[kind]??={},old=records[id];
      requireValue((old?.revision??0)===expected,'REVISION_CONFLICT');
      requireValue(!deleted||old&&!old.deleted,'INVALID_DELETE');
      requireValue(!old||deleted||!immutable.has(kind),'IMMUTABLE_EVENT');
      const revision=expected+1, sequence=(p.syncSequence??0)+1;
      requireValue(Number.isSafeInteger(sequence),'SEQUENCE_EXHAUSTED');
      p.syncSequence=sequence;
      records[id]={...row,revision,sequence};
      p.events[eventId]={hash,revision};
      return {revision,repeated:false};
    });
  }
  // Current records, not an unbounded history of each photo. If a record changes during
  // pagination it acquires a new sequence and will arrive again. Keep the cursor local to
  // this patient and apply a page atomically before persisting its next cursor.
  async changes(patient,credential,after=0,limit=32){
    return this.tx(s=>{
      const p=this.patient(s,patient);
      this.device(p,credential);
      requireValue(Number.isSafeInteger(after)&&after>=0&&after<=(p.syncSequence??0),'INVALID_CURSOR');
      requireValue(Number.isSafeInteger(limit)&&limit>0&&limit<=64,'INVALID_LIMIT');
      const rows=[];
      for(const kind of synchronizedKinds){
        for(const row of Object.values(p.records[kind]??{})){
          requireValue(Number.isSafeInteger(row.sequence),'REVIEW_LEGACY_RECORDS');
          if(row.sequence>after)rows.push(row);
        }
      }
      rows.sort((a,b)=>a.sequence-b.sequence);
      const records=[];
      let bytes=0;
      for(const row of rows){
        bytes+=Buffer.byteLength(JSON.stringify(row));
        if(records.length===limit||bytes>768*1024)break;
        records.push(structuredClone(row));
      }
      return {records,next:records.at(-1)?.sequence??after,more:records.length<rows.length};
    });
  }
}
