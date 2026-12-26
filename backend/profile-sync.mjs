import {createHash} from 'node:crypto';
import {normalize,immutable} from './patient-devices.mjs';
import {firestoreAccess} from './call-store.mjs';

const hash=v=>createHash('sha256').update(v).digest('hex');
const ensure=(ok,status=400)=>{if(!ok)throw Object.assign(new Error('Profile sync rejected'),{status});};
const id=v=>typeof v==='string' && /^[a-zA-Z0-9][a-zA-Z0-9_-]{0,79}$/.test(v);
const number=n=>Number.isSafeInteger(n)&&n>=0;
const key=(owner,profile)=>JSON.stringify([owner,profile]);

// Explicit data grants only. CALL_PATIENT_GROUPS and phone pairing grant no access.
// The operator provisions one stable ID per patient and rotates the key epoch on revocation.
export function createProfileSync({now=Date.now,env=process.env,groups=JSON.parse(env.PROFILE_SYNC_GROUPS||'[]'),store}={}) {
  const members=new Map(),seen=new Set();
  // Trusted operator inputs only. A retired epoch must stay retired across restarts
  // in the operator configuration. There is deliberately no HTTP enrollment route.
  const retired=new Map();
  function requireActive(grant){
    const t=now();
    ensure(grant && grant.epoch>(retired.get(grant.shared)??0) &&
      (!grant.window || (t>=grant.window.start && t<grant.window.end)),403);
  }
  ensure(Array.isArray(groups));
  // Only a trusted operator can raise this floor. A stale environment may
  // never lower the persisted cutoff or learn which other devices are online.
  const gate=shared=>hash(JSON.stringify(['revoked-through-v1',shared]));
  async function checkFloor(shared,minimum=0){
    store??=firestoreProfileStore({env});
    ensure(typeof store.cutoff==='function',503);
    const floor=await store.cutoff(gate(shared),minimum);
    ensure(number(floor)&&floor>=minimum,503);
    retired.set(shared,Math.max(retired.get(shared)??0,floor));
    return retired.get(shared);
  }
  async function verify(grant){
    requireActive(grant);
    await checkFloor(grant.shared,retired.get(grant.shared)??0);
    requireActive(grant);
  }
  for(const g of groups){
    ensure(id(g?.id)&&!seen.has(g.id)&&number(g.epoch)&&g.epoch>0&&Array.isArray(g.members)&&g.members.length>0);
    seen.add(g.id);
    // The operator pins the user's final manifest and both reviewed inventories.
    // A call group or a successful upload cannot elect a source tablet.
    const digest=v=>typeof v==='string'&&/^[a-f0-9]{64}$/.test(v);
    const review=g.review;
    const ready=review?.confirmed===true&&review.epoch===g.epoch&&digest(review.catalog)&&
      g.members.length>=2&&g.members.every(d=>digest(review.inventories?.[d?.owner]));
    const publisher=ready&&digest(review.publisher)&&g.members.some(d=>d.owner===review.publisher)
      ?review.publisher:null;
    const version=review?.exchangeVersion;
    const v2=number(version) && version>=2 && version<=1026;
    // v3 + exact, independently reviewed flags. No ordering of privileges.
    const mask=v2 && version>=3 ? version-3 : 0;
    ["tvBookmarks","musicBookmarks","contactDirectory","profilePreferences","reportSchedule","proposalText","patientLanguages","reportLanguages","learningPlan","lessonResets"].forEach((field,i)=>{
      if(mask & (1<<i))ensure(ready && review?.[field]===true);
      else ensure(review?.[field]===undefined);
    });
    if(review?.exchangeVersion!==undefined)ensure(v2);
    if(v2){
      ensure(g.epoch===1 || (number(g.retiredThrough)&&g.retiredThrough>=g.epoch-1));
      for(const field of ['approvals','inventories']){
        const entries=review[field];
        ensure(entries && !Array.isArray(entries) && Object.keys(entries).length===g.members.length &&
          g.members.every(m=>m && Object.hasOwn(entries,m.owner)));
      }
      if(review.publisher!==undefined)ensure(publisher!==null);
    }
    if(g.retiredThrough!==undefined){
      ensure(number(g.retiredThrough));
      retired.set(g.id,g.retiredThrough);
    }
    const roster=g.members.map((_,i)=>({number:i+1,lastSeen:0}));
    const owners=new Set();
    const pinned=g.members.map(d=>review?.approvals?.[d?.owner]?.enrollment);
    if(version>=3 || pinned.some(v=>v!==undefined)){
      ensure(v2 && pinned.every(digest) && new Set(pinned).size===pinned.length);
    }
    for(const device of g.members){
      ensure(device?.role==='tablet'&&id(device.profile)&&typeof device.owner==='string'&&/^[a-f0-9]{64}$/.test(device.owner));
      const k=key(device.owner,device.profile);
      ensure(!members.has(k));
      ensure(!owners.has(device.owner));
      owners.add(device.owner);
      let window=null,enrollment=null;
      if(v2){
        const approval=review.approvals?.[device.owner];
        ensure(ready && approval?.profile===device.profile && approval.epoch===g.epoch &&
          approval.inventory===review.inventories[device.owner] && approval.catalog===review.catalog &&
          number(approval.start) && number(approval.end) && approval.end>approval.start);
        window={start:approval.start,end:approval.end};
        if(approval.enrollment!==undefined){
          ensure(digest(approval.enrollment));
          enrollment=approval.enrollment;
        }
      }
      members.set(k,{shared:g.id,epoch:g.epoch,ready,roster,publisher,window,v2,version,enrollment,slot:roster[owners.size-1],
        catalog:ready?review.catalog:null,inventory:ready?review.inventories[device.owner]:null});
    }
  }
  return {
    // Operator only. Deny in this instance immediately. Do not acknowledge
    // retirement until it has been committed for all instances and restarts.
    async retire(shared,epoch){
      ensure(seen.has(shared)&&number(epoch)&&epoch>0);
      const next=Math.max(retired.get(shared)??0,epoch);
      retired.set(shared,next);
      return checkFloor(shared,next);
    },
    async persistCutoffs(){
      // One unavailable partition must not suppress unrelated revocations.
      // Snapshot the keys, not floors: an in-process retirement may advance.
      let failed=false;
      for(const shared of [...retired.keys()]){
        const minimum=retired.get(shared);
        if(minimum>0)try{await checkFloor(shared,minimum);}catch{failed=true;}
      }
      ensure(!failed,503);
    },
    async report(owner,body){
      const grant=members.get(key(owner,body.patient));
      if(!grant){
        ensure(!Object.hasOwn(body,'sharedProfile'),403);
        return {owner,body};
      }
      requireActive(grant);
      const check=()=>verify(grant);
      await check();
      const call=body.kind==='call'&&typeof body.id==='string'&&/^(call-final-|missed-)([a-f0-9]{48})(?:-[a-f0-9]{12})?$/.exec(body.id);
      // An invalid grouped call must never fall back to a device-local mail receipt.
      // Drafts waiting for approval belong to this device's caregiver, not to a shared call receipt.
      const drafts=body.kind==='call'&&/^proposal-[a-f0-9-]{36}-[a-f0-9]{12}$/.test(body.id||'');
      if(body.kind==='call'&&!drafts)ensure(call,409);
      else if(body.kind!=='events'){
        const {approvalHash,...standalone}=body;
        return {owner,body:standalone,check};
      }
      // Never reroute a pre-enrollment outbox automatically. A grouped sender must
      // name the same profile and have migrated old uncertain receipts first.
      ensure(grant.ready&&body.catalog===grant.catalog&&body.inventory===grant.inventory,412);
      ensure(body.sharedProfile===grant.shared && body.sharedEpoch===grant.epoch,409);
      if(grant.enrollment || body.approvalHash!==undefined)ensure(grant.enrollment && grant.enrollment===body.approvalHash,403);
      const {inventory,catalog,approvalHash,...report}=body;
      if(!call&&body.summaryKind===undefined){
        ensure(body.stream==='events',409);
        return {owner,body:report,check};
      }
      ensure(Array.isArray(body.to)&&body.to.length===1&&typeof body.to[0]==='string');
      const target=body.to[0].trim().toLowerCase();
      if(!call)ensure(['interim','evening','weekly'].includes(body.summaryKind)&&
        number(body.closedAt)&&body.closedAt>0&&body.closedAt%60000===0&&body.closedAt<=body.createdAt);
      const identity=call?['call',call[2]]:['summary',body.summaryKind,body.closedAt];
      // Epoch, device, creation time, language and text cannot create a second receipt.
      return {check,owner:hash('profile-mail/'+grant.shared),body:{...report,patient:grant.shared,id:hash(JSON.stringify([...identity,target]))}};
    },
    async handle(owner,action,body){
      ensure(id(body.profile),403);
      const grant=members.get(key(owner,body.profile));
      requireActive(grant);
      const checked=async op=>{
        const result=await op;
        await verify(grant);
        return result;
      };
      if(grant.v2){
        ensure(body.exchangeVersion===grant.version,412);
        // Binding is also used for device presence. Reject stale inventory or
        // epoch before it can advance lastSeen or expose a reviewed roster.
        ensure(body.shared===grant.shared && body.epoch===grant.epoch &&
          body.catalog===grant.catalog && body.inventory===grant.inventory,412);
      }
      if(action!=='binding' || body.enrollment===undefined){
        if(grant.enrollment || body.approvalHash!==undefined)ensure(grant.enrollment && grant.enrollment===body.approvalHash,403);
      }
      if(action==='binding' && body.enrollment!==undefined)
        ensure(grant.v2 && grant.enrollment && grant.enrollment===body.enrollment,403);
      await verify(grant);
      const guard={scope:gate(grant.shared),epoch:grant.epoch};
      if(action==='binding'){
        // A pinned offline package is never returned by the service. Only a
        // locally held package for this exact device and review can be approved.
        if(body.enrollment!==undefined){
          requireActive(grant);
          return {accepted:true,epoch:grant.epoch,start:grant.window.start,end:grant.window.end,
            ...(grant.version>=3?{exchangeVersion:grant.version}:{})};
        }
        grant.slot.lastSeen=now();
        return {shared:grant.shared,epoch:grant.epoch,ready:grant.ready,...(grant.v2?{exchangeVersion:grant.version}:{}),
          ...(grant.publisher?{stageCatalog:true,canPublish:grant.publisher===owner}:{}),
          devices:grant.roster.map(slot=>({...slot,self:slot===grant.slot}))};
      }
      ensure(body.shared===grant.shared&&body.epoch===grant.epoch,403);
      ensure(grant.ready&&body.catalog===grant.catalog&&body.inventory===grant.inventory,412);
      grant.slot.lastSeen=now();
      const scope=hash(JSON.stringify(grant.version>=3 ? [grant.shared,grant.epoch,"activity-v"+grant.version] : [grant.shared,grant.epoch]));
      if(action==='catalog'){
        // Separate immutable storage, not the live profile feed. No plaintext,
        // device-local paths or profile layout values in either the key or metadata.
        ensure(grant.publisher,412);
        const area=hash(JSON.stringify(['catalog-v1',grant.shared,grant.epoch,grant.catalog]));
        const valid=(kind,k)=>['contentManifest','layout','translation','imageChunk','speechChunk'].includes(kind)&&
          typeof k==='string'&&/^[a-f0-9]{64}$/.test(k);
        if(body.operation==='read'){
          ensure(valid(body.kind,body.id));
          const value=await checked(store.part(area,body.kind,body.id));
          return {value};
        }
        ensure(body.operation==='publish'&&grant.publisher===owner,403);
        let part;
        try{part=normalize(body.event);}catch{ensure(false);}
        ensure(valid(part.kind,part.id)&&part.expected===0&&!part.deleted&&part.id===part.eventId);
        return checked(store.push(area,part,guard));
      }
      if(action==='changes'){
        ensure(number(body.after)&&number(body.limit)&&body.limit>=1&&body.limit<=32);
        return checked(store.changes(scope,body.after,body.limit,grant.version>=3));
      }
      ensure(action==='push',404);
      let row;
      try{row=normalize(body.event);}catch{ensure(false);}
      // No automatic replacement of AAC content before reviewed local staging.
      ensure(!['layout','contentManifest','imageChunk','speechChunk','translation'].includes(row.kind),412);
      const mask=grant.version>=3 ? grant.version-3 : 0;
      const field={contact:4,profile:8,reporting:16,proposal:32,language:64,reportLocale:128,plan:256,lessonReset:512}[row.kind];
      if(field)ensure((mask & field)!==0,412);
      if(grant.v2){
        // This feed contains immutable events only. Mutable documents and assets
        // require their own review and cannot stall the activity cursor.
        ensure(['statistics','aiMemory','learning','progress'].includes(row.kind) ||
          field || ((mask & 3)!==0 && row.kind==='favorite'),412);
        ensure(!row.deleted&&row.expected===0&&row.id===row.eventId,409);
      }
      return checked(store.push(scope,row,guard));
    }
  };
}

// A single preconditioned commit advances the cursor, latest value and immutable
// receipt together. No profile-sized document, plaintext or Render filesystem.
export function firestoreProfileStore({env=process.env,fetcher=fetch,now=Date.now,access=firestoreAccess({env,fetcher,now})}={}){
  const project=env.FIRESTORE_MAIL_PROJECT;
  ensure(/^[a-z][a-z0-9-]{4,28}[a-z0-9]$/.test(project||''),503);
  const base='projects/'+project+'/databases/(default)/documents';
  const root=scope=>base+'/novarehab_profiles/'+scope;
  async function request(path,data){
    const r=await fetcher('https://firestore.googleapis.com/v1/'+path,{
      method:data?'POST':'GET',signal:AbortSignal.timeout(12000),
      headers:{Authorization:'Bearer '+await access(),'Content-Type':'application/json'},
      ...(data?{body:JSON.stringify(data)}:{})
    });
    if(!data&&r.status===404)return null;
    if(path.endsWith(':commit')&&[409,412].includes(r.status))return false;
    ensure(r.ok,503);
    return r.json();
  }
  function write(name,record,old,sequence){
    const fields={record:{bytesValue:Buffer.from(JSON.stringify(record)).toString('base64')}};
    if(sequence!==undefined)fields.sequence={integerValue:String(sequence)};
    return {update:{name,fields},currentDocument:old?{updateTime:old.updateTime}:{exists:false}};
  }
  function unpack(doc){
    if(doc===null)return null;
    ensure(doc?.updateTime&&doc.fields?.record?.bytesValue,503);
    return JSON.parse(Buffer.from(doc.fields.record.bytesValue,'base64'));
  }
  async function head(path){
    const doc=await request(path),sequence=doc===null?0:unpack(doc).sequence;
    ensure(number(sequence),503);
    return {doc,sequence};
  }
  function through(doc){
    if(doc===null)return 0;
    const value=unpack(doc);
    ensure(number(value?.retiredThrough),503);
    return value.retiredThrough;
  }
  return {
    async cutoff(scope,minimum){
      ensure(number(minimum),503);
      const path=root(scope);
      for(let attempt=0;attempt<5;attempt++){
        const doc=await request(path),floor=through(doc);
        if(floor>=minimum)return floor;
        if(await request(base+':commit',{writes:[write(path,{retiredThrough:minimum},doc)]}))return minimum;
      }
      ensure(false,503);
    },
    async part(scope,kind,id){
      const record=unpack(await request(root(scope)+'/items/'+hash(key(kind,id))));
      if(!record)return null;
      ensure(record.id===id&&record.eventId===id&&record.kind===kind&&record.revision===1&&!record.deleted,503);
      return record.value;
    },
    async push(scope,row,guard){
      ensure(guard && scope!==guard.scope && number(guard.epoch) && guard.epoch>0,503);
      const path=root(scope),item=path+'/items/'+hash(key(row.kind,row.id)),receipt=path+'/events/'+hash(row.eventId);
      const fingerprint=hash(JSON.stringify(row));
      for(let attempt=0;attempt<4;attempt++){
        const {doc,sequence}=await head(path);
        const old=await request(item);
        // Read receipt after item, so a response lost after commit cannot be mistaken for a stale edit.
        const existing=unpack(await request(receipt));
        if(existing){
          ensure(existing.fingerprint===fingerprint,409);
          return {revision:existing.revision,repeated:true};
        }
        const previous=unpack(old);
        ensure((previous?.revision??0)===row.expected,409);
        ensure(!row.deleted||previous&&!previous.deleted,409);
        ensure(!previous||row.deleted||!immutable.has(row.kind),409);
        const revision=row.expected+1,next=sequence+1;
        ensure(number(next),503);
        // Compare and set the cutoff in the SAME commit as the data. A
        // concurrent retirement invalidates the precondition even on first use.
        const fence=root(guard.scope),prior=await request(fence),floor=through(prior);
        ensure(guard.epoch>floor,403);
        const result=await request(base+':commit',{writes:[
          write(fence,{retiredThrough:floor},prior),
          write(path,{sequence:next},doc),
          write(item,{...row,revision,sequence:next},old,next),
          write(receipt,{fingerprint,revision},null)
        ]});
        if(result)return {revision,repeated:false};
      }
      ensure(false,503);
    },
    async changes(scope,after,limit,contiguous=false){
      const path=root(scope);
      const before=(await head(path)).sequence;
      ensure(after<=before,409);
      const rows=await request(path+':runQuery',{structuredQuery:{
        from:[{collectionId:'items'}],
        where:{fieldFilter:{field:{fieldPath:'sequence'},op:'GREATER_THAN',value:{integerValue:String(after)}}},
        orderBy:[{field:{fieldPath:'sequence'},direction:'ASCENDING'}],limit:Math.min(limit+1,5)
      }});
      const records=[];let next=after,size=0,more=false;
      for(const entry of rows){
        if(!entry.document)continue;
        const row=unpack(entry.document);
        ensure(number(row.sequence)&&row.sequence>next&&row.revision===row.expected+1,503);
        if(contiguous)ensure(row.sequence===next+1&&row.revision===1&&!row.deleted&&row.eventId===row.id,503);
        size+=Buffer.byteLength(JSON.stringify(row));
        if(records.length===limit||size>768*1024){more=true;break;}
        records.push(row);next=row.sequence;
      }
      if(contiguous)ensure((next===after && !more && after===before) ||
        (next>after && (next>=before || more || records.length===5)),503);
      return {records,next,more:more||records.length===5};
    }
  };
}

/** Operator startup task. No public revoke endpoint. One pending timer or
 * one in-flight pass per server. Never include group IDs in diagnostics. */
export function confirmRetirements(profiles,{schedule=setTimeout,cancel=clearTimeout,
    report=code=>console.error(code)}={}){
  let stopped=false,timer,delay=1000;
  async function persist(){
    if(stopped)return;
    timer=undefined;
    try{
      await profiles.persistCutoffs();
      if(!stopped && delay>1000)report('PROFILE_RETIREMENT_CONFIRMED');
    }catch{
      if(stopped)return;
      if(delay===1000)report('PROFILE_RETIREMENT_NOT_CONFIRMED');
      timer=schedule(persist,delay);
      timer?.unref?.();
      delay=Math.min(60000,delay*2);
    }
  }
  void persist();
  return ()=>{stopped=true;if(timer!==undefined)cancel(timer);};
}
