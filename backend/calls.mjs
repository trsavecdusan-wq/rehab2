import {privateOta} from './private-ota.mjs';
import {randomBytes,createHash} from 'node:crypto';
import {contactPhones} from './call-devices.mjs';
import {callProfiles} from './call-profiles.mjs';
import {callIce} from './call-ice.mjs';
import {callGroup} from './call-group.mjs';
import {createCallPush} from './call-push.mjs';
import {createCallStore} from './call-store.mjs';
import {pcmWav,createCallTranscriber,createCallReviewer} from './call-transcript.mjs';
import {supportedLanguages} from './localization.mjs';
const hash=s=>createHash('sha256').update(s).digest('hex');
const id=()=>randomBytes(24).toString('hex');
const INVITATION_TTL_SECONDS=24*60*60;
const valid=s=>typeof s==='string' && /^[A-Za-z0-9_-]{1,160}$/.test(s);
const fail=(status,message)=>{throw Object.assign(new Error(message),{status});};
// Management requires a trusted server-side grant, never a flag sent by the client.
export function createCalls({updates=privateOta(),enrollments=process.env.CALL_PHONE_ENROLLMENTS??'[]',managePeerDevices=()=>false,groups=JSON.parse(process.env.CALL_PATIENT_GROUPS||'[]'),store=createCallStore(),reports=store.reports,now=Date.now,push=createCallPush(),usage,transcribe=createCallTranscriber({usage}),review=createCallReviewer({usage})}={}){
  const profiles=callProfiles(groups);
  const {authorizedPeer,peerTargets,deviceName,enrollment,addInvitation}=
    contactPhones({enrollments,profiles,fail,now,id,hash,save,ttl:INVITATION_TTL_SECONDS});
  // Explicit, single-use photo rendezvous. No persistence, notification or queue
  // in the profile/call record. Only opaque ciphertext crosses this boundary.
  const deliveries=new Map();
  function discardPhoto(key){
    const value=deliveries.get(key);
    if(value){clearTimeout(value.timer);deliveries.delete(key);}
  }
  function photo(b,device,principal,owner,contact,c){
    const key=owner+':'+contact;
    if(!c.approved||!c.peerHash||c.incoming!==true)fail(403,'Photo exchange unavailable');
    const active=deliveries.get(key);
    if(active&&(active.until<=now()||active.peer!==c.peerHash))discardPhoto(key);
    const v=deliveries.get(key);
    const opaque=(value,min,max)=>typeof value==='string' && value.length>=min &&
      value.length<=max && /^[A-Za-z0-9_-]+$/.test(value);
    if(b.op==='open'&&device){
      if(!opaque(b.publicKey,360,600))fail(400,'Invalid envelope');
      if(v||deliveries.size>=64)fail(409,'Photo exchange busy');
      const session=id();
      const timer=setTimeout(()=>{if(deliveries.get(key)?.session===session)discardPhoto(key)},120000);
      timer.unref();
      deliveries.set(key,{peer:c.peerHash,principal,session,publicKey:b.publicKey,timer,until:now()+120000});
      return {session};
    }
    if(!v||device&&v.principal!==principal)fail(404,'No photo request');
    if(!device&&b.op==='request'&&!v.payload)return {session:v.session,publicKey:v.publicKey};
    if(b.session!==v.session)fail(409,'Photo request changed');
    if(!device&&b.op==='send'){
      if(!opaque(b.payload,400,330000))fail(400,'Invalid envelope');
      if(v.payload && v.payload!==b.payload)fail(409,'Already received');
      v.payload=b.payload;return {sent:true};
    }
    if(device&&b.op==='read')return {payload:v.payload||''};
    if(device&&b.op==='close'){discardPhoto(key);return {closed:true};}
    fail(403,'Invalid photo role');
  }

  // Never wait on an offline device or a provider retry inside the signaling queue.
  function notify(targets,key,event,expires,contact,session){
    if(session)session.pushDelivery=targets.length?'pending':'unregistered';
    let remaining=targets.length;
    for(const target of targets)Promise.resolve().then(()=>push(target.token??target,key,event,expires,target.contact??contact)).then(
      result=>result?.sent?'submitted':'unavailable',()=> 'failed'
    ).then(state=>{
      if(!session||calls.get(key)!==session)return;
      remaining--;
      if(state==='submitted'||(!remaining&&session.pushDelivery==='pending'))session.pushDelivery=state;
    });
  }
  const calls=new Map(), group=callGroup({calls,fail,id,now}), cache=new Map(), limits=new Map();let queue=Promise.resolve();const audioBudgets=new Map();
  // Final reviews outlive the call. Cancel them independently of the media
  // session when a contact is removed, replaced or loses the relevant direction.
  const finalReviews=new Set();
  function cancelReviews(owner,contact,policy){
    for(const job of finalReviews){
      if(job.owner!==owner || job.contact!==contact)continue;
      if(!policy || !(job.caller==='patient'?policy.outgoing:policy.incoming))job.controller.abort();
    }
  }
  async function snapshot(id,v,c,h,ended=false){
    const previous=await reports.get(v.owner,id);
    if(previous&&previous.state!=='active')return;
    const active=!!(v.capture?.patient&&v.capture?.peer||v.capture?.held);
    await reports.put(v.owner,id,{revision:previous?.revision,owner:v.owner,contact:v.contact,caller:v.caller,peerHash:c.peerHash,
      rows:active?v.capture.rows.slice():[],call:{startedAt:h?.startedAt||previous?.call.startedAt||now(),acceptedAt:h?.acceptedAt||previous?.call.acceptedAt||0,endedAt:ended?now():0,transcription:active},
      state:ended?'pending':'active',updatedAt:now(),expires:previous?.expires||now()+7*86400000});
  }
  function drop(key){const v=calls.get(key);for(const c of v?.capture?.jobs?.values()||[])c.abort();calls.delete(key);group.released(v);}
  async function record(owner,force=false){let c=cache.get(owner);if(!force && c && c.until>now())return structuredClone(c.value);const value=await store.get(owner);cache.set(owner,{value,until:now()+30000});return structuredClone(value);}
  async function save(owner,r){
    // A lost response can mean a committed write. Never reuse the pre-write cached record.
    try{await store.put(owner,r);}finally{cache.delete(owner);}
  }
  function reconcileAccepts(owner,r){
    for(const [key,v] of calls){
      if(v.owner!==owner||!v.uncertainAccept)continue;
      const h=r.history?.find(h=>h.id===key);
      if(h?.outcome==='ringing'&&!h.acceptedAt){
        // Only a confirmed uncommitted answer frees the reservation.
        if(v.caller==='peer')v.handler=null;
        else v.peerHandler=null;
      }else if(h?.outcome!=='accepted'||h.answeredBy!==v.handler || (v.caller==='patient' && h.peerAnsweredBy!==v.peerHandler)){
        fail(503,'Call acceptance needs reconciliation');
      }
      delete v.uncertainAccept;
    }
  }
  function reap(){for(const [k,b] of audioBudgets)if(b.until<=now())audioBudgets.delete(k);for(const [k,c] of calls)if(c.expires<=now())drop(k);for(const [k,c] of cache)if(c.until<=now())cache.delete(k);for(const [k,c] of limits)if(c.until<=now())limits.delete(k);}
  async function execute(action,b,token,device){
    reap();const principal=device?hash(token):String(token).split('.')[0];
    const route=profiles.route(device,principal,b,action);
    const owner=route.owner;b=route.body;
    if(!/^[a-f0-9]{64}$/.test(owner))fail(401,'Unauthorized');
    // Only previously authenticated phones have a bucket. Unknown credentials
    // share the owner limit, so guesses cannot allocate buckets or evade throttling.
    const credentialHash=device?null:hash(token);
    const grouped=profiles.grouped(owner);
    const phoneKey=grouped&&!device?'phone:'+credentialHash:null;
    const limitKey=grouped&&device?'tablet:'+principal:phoneKey&&limits.has(phoneKey)?phoneKey:owner;
    const bucket=limits.get(limitKey)||{count:0,until:now()+60000};
    // Price polls on arrival so leaving a group never triples the cost of past polls.
    const cost=540/group.limit(owner);
    if(bucket.count+cost>540)fail(429,'Slow down');
    bucket.count+=cost;
    limits.set(limitKey,bucket);
    // A worker can lose its authorization while another worker changes the contact.
    // Avoid a database read for every idle/ICE poll, but never serve new text from cache.
    const pendingText=action==='poll'&&device&&[...calls.values()].some(v=>v.owner===owner&&
      (!b.id||calls.get(b.id)===v)&&v.capture?.rows.some(row=>row.seq>Number(b.transcriptAfter||0)));
    const r=await record(owner, pendingText || action==='peerDevices' || (!device && action==='signal') || ['privateUpdate','privateApk','photo','start','mesh','accept','consent','transcribe','selection','review','end','configure','invite','claim','approve','revoke','registerPush','finishReview','ackReview','history'].includes(action));
    r.contacts=Object.assign(Object.create(null),r.contacts);
    const entry=device?null:Object.entries(r.contacts).find(([,v])=>authorizedPeer(v,credentialHash));
    const contact=device?b.contact:entry?.[0], role=device?'patient':'peer';
    if(!device && action!=='claim' && !entry)fail(401,'Unauthorized');
    // Calls are serialized. Transfer only this verified request to the new
    // device budget. Pair approval, activity and AI quotas stay independent.
    if(phoneKey && limitKey===owner && entry?.[1].approved && action!=='claim'){
      bucket.count-=cost;
      limits.set(phoneKey,{count:cost,until:now()+60000});
    }
    // After an ambiguous write, the first successful read reconciles the reservation
    // before another tablet can accept, decline or receive any signaling.
    reconcileAccepts(owner,r);
    // Bounded maintenance after authenticated use; never logs report content.
    reports.cleanup?.().catch(()=>{});
    if(action==='privateUpdate'||action==='privateApk'){
      if(device?!valid(b.profile):!entry[1].approved)fail(403,'Approval required');
      // Outside the signaling queue. Each request must pass fresh per-device authorization.
      return {deferred:()=>updates(device?principal:credentialHash,b,action==='privateApk')};
    }
    if(action==='history'){
      if(!device&&!entry[1].approved)fail(403,'Approval required');
      if(device&&!valid(b.profile))fail(400,'Invalid profile');
      const rows=(r.history||[]).filter(h=>now()-h.startedAt<30*86400000 &&
        (device ? valid(b.profile)&&h.contact.startsWith(b.profile+'_')&&(!route.visible||route.visible(h.contact)) : h.contact===contact&&h.peerHash===entry[1].peerHash));
      return {history:rows.map(({peerHash,answeredBy,...h})=>{
        // An interrupted process cannot still have a live session. Do not invent
        // a hang-up time or attribute a missed call to an answering tablet.
        const lost=h.outcome==='accepted'&&!calls.has(h.id);
        const outcome=lost?'interrupted':h.outcome==='ringing'&&h.ringUntil<=now()?'missed':h.outcome;
        // Only history fields belong on the wire. Future store columns, report
        // details and internal authorization markers stay on the server.
        return {id:h.id,caller:h.caller,startedAt:h.startedAt,ringUntil:h.ringUntil,
          ...(h.acceptedAt!=null?{acceptedAt:h.acceptedAt}:{}),
          ...(h.endedAt!=null?{endedAt:h.endedAt}:{}),
          contact:route.local(h.contact),outcome:lost?'ended':outcome,
          ...(lost?{interrupted:true}:{}),
          ...(device&&h.acceptedAt&&answeredBy?{handledHere:principal===answeredBy}:{}),
          ...(device&&route.secondary?{missedMailOwner:false}:{})};
      })};
    }
    if(action==='testReview'){
      if(!device)fail(403,'Patient device required');
      const key='draft-test-'+owner;
      if(limits.has(key))fail(429,'Wait five minutes before another synthetic test');
      limits.set(key,{until:now()+300000});
      return {deferred:async()=>{
        const rows=[{seq:1,text:'Could you bring me a crossword puzzle? I would like to do a crossword puzzle.',source:'synthetic_test'}];
        const proposals=await review({owner,rows,catalog:['VODA','ČAJ','KAVA','HRANA','ŽELIM','DRUŽINA'],signal:AbortSignal.timeout(145000)});
        return {synthetic:true,rows,proposals};
      }};
    }
    if(action==='claim'){
      if(device || typeof b.invite!=='string' || b.invite.length>180 || typeof b.secret!=='string' || !/^[a-f0-9]{64}$/.test(b.secret))fail(400,'Invalid claim');
      const found=Object.entries(r.contacts).find(([,v])=>v.inviteHash===hash(b.invite)&&v.inviteExpires>now());
      if(!found)fail(410,'Invitation expired or used');
      const [key,c]=found; const credential=owner+'.'+b.secret;
      const incoming=hash(credential);
      if(Object.values(r.contacts).some(x=>x.peerHash===incoming || authorizedPeer(x,incoming)))fail(409,'Credential already paired');
      if(c.additionalInvite){
        const pending=c.additionalInvite;
        const authorized=pending.grant
          ? profiles.grouped(owner)&&enrollment(owner,key,c,now())?.grant===pending.grant
          : pending.issuedByPrimary===true && !pending.name ? !profiles.grouped(owner)
          : await managePeerDevices({owner,contact:key,action:'claim',principal:owner})===true;
        if(!c.approved || pending.relationship!==c.peerHash || !authorized)
          fail(403,'Device invitation no longer authorized');
        if([...calls.values()].some(v=>v.owner===owner&&v.contact===key))fail(409,'Wait until call ends');
        const next={id:id(),name:pending.name,credential:incoming};
        (c.extraDevices??=[]).push(next);
        if(pending.grant)(c.consumedGrants??=[]).push(pending.grant);
        delete c.inviteHash;delete c.inviteExpires;delete c.additionalInvite;
        await save(owner,r);
        return {contact:key,confirmation:c.confirmation,pending:false,approved:true,language:c.language||'sl',patientName:c.patientName||''};
      }
      if(c.peerHash && (c.approved||profiles.grouped(owner)||c.consumedGrants?.length||c.extraDevices?.length))
        fail(409,'Stale replacement invitation');
      delete c.primaryDisabled;delete c.extraDevices;delete c.primaryName;
      discardPhoto(owner+':'+key);cancelReviews(owner,key);
      delete c.peerPush;c.peerHash=hash(credential);c.approved=c.inviteApproved===true;delete c.inviteApproved;c.confirmation=hash(credential).slice(0,8).toUpperCase();delete c.inviteHash;delete c.inviteExpires;
      await save(owner,r);for(const [callId,v] of calls)if(v.owner===owner&&v.contact===key)drop(callId);
      return {contact:key,confirmation:c.confirmation,pending:!c.approved,approved:c.approved,language:c.language||'sl',patientName:c.patientName||''};
    }
    if(action==='configure'){
      if(!device || !valid(contact))fail(403,'Caregiver required');
      if(route.secondary){
        // A secondary tablet may use an existing grant, never issue or broaden one.
        const existing=r.contacts[contact];
        if(!existing?.approved || (b.outgoing&&!existing.outgoing) || (b.incoming&&!existing.incoming))fail(403,'Primary approval required');
        return {saved:true,managedByProfile:true};
      }
      if(!r.contacts[contact]&&Object.keys(r.contacts).length>=50)fail(429,'Contact limit');
      if(b.language!==undefined && (typeof b.language!=='string'||! /^[a-z]{2,5}(-[a-z0-9]{2,8}){0,3}$/.test(b.language)))fail(400,'Invalid language');
      if(b.patientName!==undefined && (typeof b.patientName!=='string'||b.patientName.length>100||/[\x00-\x1f\x7f]/.test(b.patientName)))fail(400,'Invalid name');
      if(b.patientPhoto!==undefined&&(typeof b.patientPhoto!=='string'||b.patientPhoto.length>44000||!/^[A-Za-z0-9+/]*={0,2}$/.test(b.patientPhoto)))fail(400,'Invalid portrait');
      r.contacts[contact]={...r.contacts[contact],outgoing:b.outgoing===true,incoming:b.incoming===true,language:b.language||r.contacts[contact]?.language||'sl'};
      if(!r.contacts[contact].incoming)discardPhoto(owner+':'+contact);
      cancelReviews(owner,contact,r.contacts[contact]);
      if(b.patientName!==undefined)r.contacts[contact].patientName=b.patientName.trim();
      if(b.patientPhoto!==undefined)r.contacts[contact].patientPhoto=b.patientPhoto;
      await save(owner,r);
      for(const [key,c] of calls)if(c.owner===owner&&c.contact===contact && !(c.caller==='patient'?b.outgoing:b.incoming))drop(key);
      return {saved:true};
    }
    if(action==='registerPush'){
      if(typeof b.token!=='string'||b.token.length>4096||!/^[-_A-Za-z0-9:]{20,4096}$/.test(b.token))fail(400,'Invalid push token');
      if(device){
        if(!valid(b.profile))fail(400,'Invalid profile');
        for(const [k,v] of Object.entries(r.contacts))if(k.startsWith(b.profile+'_')&&(!route.visible||route.visible(k))){
          if(profiles.grouped(owner)){
            v.patientDevices??={};
            v.patientDevices[principal]=b.token;
          }
          if(route.secondary)continue;
          v.patientPush=b.token;
          if(typeof b.patientName==='string'&&b.patientName.length<=100&&!/[\x00-\x1f\x7f]/.test(b.patientName))v.patientName=b.patientName.trim();
        }
      }else {if(!entry[1].approved)fail(403,'Approval required');const extra=entry[1].extraDevices?.find(d=>d.credential===credentialHash);
        if(extra)extra.push=b.token;else entry[1].peerPush=b.token;}
      await save(owner,r);return {registered:true};
    }
    if(action==='finishReview'||action==='ackReview'){
      if(!device)fail(403,'Patient device required');
      if(!/^[a-f0-9]{48}$/.test(b.id||''))fail(400,'Invalid call');
      const participation=r.history?.find(h=>h.id===b.id&&h.contact===contact);
      if(profiles.grouped(owner)&&(!participation||(participation.answeredBy||owner)!==principal))fail(403,'Not the handling device');
      let final=await reports.get(owner,b.id);
      if(!final){
        // Additive migration: pre-B history remains readable, but lost RAM text
        // cannot be reconstructed or silently claimed as a complete transcript.
        const h=(r.history||[]).find(x=>x.id===b.id&&x.contact===contact);
        if(!h)fail(404,'Call report not retained');
        if(now()-h.startedAt>7*86400000)fail(410,'Call report retention expired');
        final={owner,contact,caller:h.caller,peerHash:h.peerHash,rows:[],state:h.reportDelivered?'delivered':'pending',updatedAt:now(),expires:now()+7*86400000,
          call:{startedAt:h.startedAt,acceptedAt:h.acceptedAt||0,endedAt:h.endedAt||now(),transcription:false,timingEstimated:!h.endedAt,transcriptUnavailable:true}};
        final.revision=await reports.put(owner,b.id,final);
      }
      if(final.owner!==owner||final.contact!==contact)fail(403,'Forbidden');
      const policy=r.contacts[contact];
      if(!policy?.approved||policy.peerHash!==final.peerHash||!(final.caller==='patient'?policy.outgoing:policy.incoming))fail(403,'Call permission changed');
      if(action==='ackReview') {
        if(!['ready','delivered'].includes(final.state))fail(409,'Report not ready');
        if(final.state!=='delivered')await reports.put(owner,b.id,{...final,state:'delivered',rows:[],result:null,deliveredAt:now()});
        const h=(r.history||[]).find(x=>x.id===b.id);if(h&&!h.reportDelivered){h.reportDelivered=true;await save(owner,r);}
        return {acknowledged:true};
      }
      if(final.state==='delivered')return {delivered:true,rows:[],proposals:[]};
      if(b.includeTranscript!==undefined&&typeof b.includeTranscript!=='boolean')fail(400,'Invalid transcript choice');
      const omit=b.includeTranscript===false||final.call.transcription!==true;
      const metadataOnly=()=>({rows:[],proposals:[],call:{...final.call,transcription:false},reviewUnavailable:false});
      if(final.state==='ready')return omit?metadataOnly():final.result;
      if(calls.has(b.id))fail(409,'Call still active');
      if(final.state==='processing'&&final.leaseUntil>now())fail(429,'Review in progress');
      if(!Array.isArray(b.catalog)||b.catalog.length>300||b.catalog.some(x=>typeof x!=='string'||x.length>160))fail(400,'Invalid catalog');
      if(!final.call.endedAt){final.call.endedAt=final.updatedAt;final.call.timingEstimated=true;}
      if(omit){
        const result=metadataOnly();
        await reports.put(owner,b.id,{...final,state:'ready',leaseUntil:0,result});
        return result;
      }
      final.state='processing';final.leaseUntil=now()+180000;
      final.revision=await reports.put(owner,b.id,final);
      const job={owner,contact,caller:final.caller,controller:new AbortController()};
      finalReviews.add(job);
      return {deferred:async()=>{
        try{
          if(job.controller.signal.aborted)fail(403,'Call permission changed');
          let reviewUnavailable=false;
          const signal=AbortSignal.any([job.controller.signal,AbortSignal.timeout(145000)]);
          const proposals=final.rows.length?await review({owner,rows:final.rows,catalog:b.catalog,signal})
            .catch(()=>{reviewUnavailable=true;return [];}):[];
          return await enqueue(async()=>{
            const p=(await record(owner,true)).contacts?.[contact];
            if(job.controller.signal.aborted||!p?.approved||p.peerHash!==final.peerHash||
              !(final.caller==='patient'?p.outgoing:p.incoming))fail(403,'Call permission changed');
            const result={rows:final.rows,proposals,reviewUnavailable,call:final.call};
            await reports.put(owner,b.id,{...final,state:'ready',leaseUntil:0,result});return result;
          });
        }finally{finalReviews.delete(job);}
      }};
    }
    const c=r.contacts[contact] || (device && action==='poll'?{}:null);
    if(action==='status' && device)return {contacts:Object.entries(r.contacts).filter(([k])=>!route.visible||route.visible(k)).map(([contact,c])=>({contact:route.local(contact),approved:c.approved===true,pending:!!c.peerHash&&!c.approved,confirmation:c.confirmation||'',outgoing:c.outgoing,incoming:c.incoming}))};
    if(!c)fail(404,'Contact missing');
    if(action==='peerDevices'){
      if(!device||route.secondary||!c.approved||!c.peerHash||!c.confirmation||b.confirmation!==c.confirmation||
          await managePeerDevices({owner,principal,contact,action:b.op})!==true)
        fail(403,'Profile management approval required');
      if(b.op==='list')return {devices:[
        ...(c.primaryDisabled?[]:[{id:'original',name:c.primaryName||''}]),
        ...(c.extraDevices||[]).map(({id,name})=>({id,name}))]};
      if(b.op==='invite')return addInvitation(owner,r,c,deviceName(b.name));
      const original=b.deviceId==='original'&&!c.primaryDisabled;
      const extra=c.extraDevices?.find(d=>d.id===b.deviceId);
      if(!original&&!extra)fail(404,'Unknown device');
      if(b.op==='rename'){
        if(original)c.primaryName=deviceName(b.name);else extra.name=deviceName(b.name);
      }else if(b.op==='revoke'){
        if((c.extraDevices?.length||0)+(c.primaryDisabled?0:1)<=1)fail(409,'Keep one device or explicitly revoke contact');
        const removed=original?c.peerHash:extra.credential;
        if(original){c.primaryDisabled=true;delete c.peerPush;}
        else c.extraDevices=c.extraDevices.filter(d=>d!==extra);
        delete c.additionalInvite;delete c.inviteHash;delete c.inviteExpires;delete c.inviteApproved;
        discardPhoto(owner+':'+contact);
        await save(owner,r);
        for(const [key,v] of calls)if(v.owner===owner&&v.contact===contact&&v.peerHandler===removed){
          drop(key);notify(profiles.targets(owner,contact,c),key,'end',now(),contact);
        }
        return {saved:true};
      }else fail(400,'Unknown device operation');
      await save(owner,r);
      return {saved:true};
    }
    if(action==='invite'){
      if(!device)fail(403,'Caregiver required');
      if(c.peerHash && c.approved && !profiles.grouped(owner)){
        if(route.secondary || principal!==owner)fail(403,'Primary device required');
        return addInvitation(owner,r,c,'');
      }
      if(c.peerHash && profiles.grouped(owner)){
        const approval=enrollment(owner,contact,c,now());
        if(!approval||!c.approved||route.secondary||principal!==owner||!route.visible?.(contact))
          fail(409,'Additional device approval required');
        return addInvitation(owner,r,c,'',approval);
      }
      if((c.peerHash && c.consumedGrants?.length) || c.extraDevices?.length || c.primaryDisabled || c.additionalInvite&&c.inviteExpires>now())
        fail(409,'Manage paired devices individually');
      delete c.additionalInvite;
      const code=owner+'.'+id();c.inviteHash=hash(code);c.inviteExpires=now()+INVITATION_TTL_SECONDS*1000;c.inviteApproved=true;
      await save(owner,r);return {invite:code,expiresIn:INVITATION_TTL_SECONDS,localizedPages:1};
    }
    if(action==='approve' || action==='revoke'){
      if(!device)fail(403,'Caregiver required');
      // Modern settings include the reviewed phone code. A stale dialog
      // must not disconnect a replacement phone. Older clients omit it.
      if(action==='revoke' && b.confirmation!==undefined && b.confirmation!==(c.confirmation||''))fail(409,'Pairing changed');
      if(action==='approve') {if(!c.peerHash || b.confirmation!==c.confirmation)fail(409,'Confirm the phone code');c.approved=true;}
      else {discardPhoto(owner+':'+contact);cancelReviews(owner,contact);delete c.extraDevices;delete c.additionalInvite;delete c.primaryDisabled;delete c.primaryName;delete c.peerHash;delete c.peerPush;delete c.confirmation;delete c.inviteHash;delete c.inviteApproved;delete c.inviteExpires;c.approved=false;for(const [key,v] of calls)if(v.owner===owner&&v.contact===contact)drop(key);}
      await save(owner,r);return {saved:true};
    }
    if(action==='status')return {galleryExchange:c.approved===true&&c.incoming===true,approved:c.approved===true,confirmation:c.confirmation||'',canCall:c.incoming===true,canReceive:c.outgoing===true,language:c.language||'sl',patientName:c.patientName||'',patientPhoto:c.approved&&(c.incoming||c.outgoing)?c.patientPhoto||'':''};
    if(!c.approved && !(device && action==='poll'))fail(403,'Caregiver approval required');
    if(action==='photo'){
      if(device&&(!valid(b.profile)||!valid(contact)||!contact.startsWith(b.profile+'_')))fail(403,'Invalid gallery scope');
      return photo(b,device,principal,owner,contact,c);
    }
    if(action==='ice'){
      return callIce({now});
    }
    const allowed=call=>call.caller==='patient'?c.outgoing:c.incoming;
    if(action==='start'){
      if(!(device?c.outgoing:c.incoming))fail(403,'Call direction denied');
      const main=group.join(b,{device,owner,principal,contact,contacts:r.contacts});
      if(!main&&[...calls.values()].some(x=>x.owner===owner))fail(409,'Busy');
      if(calls.size>=100)fail(429,'Capacity');
      const key=id(),expires=now()+45000;
      r.history=[...(r.history||[]).filter(h=>now()-h.startedAt<30*86400000),{id:key,contact,caller:role,...(device?{answeredBy:principal}:{}),startedAt:now(),ringUntil:expires,outcome:'ringing',peerHash:c.peerHash}].slice(-100);
      await save(owner,r);
      const created={owner,contact,peerHash:c.peerHash,handler:device?principal:null,peerHandler:credentialHash,caller:role,language:c.language||'sl',state:'ringing',expires,events:[],seq:0,...(main?{group:b.join}:{})};
      if(main)group.pause(main,created);
      await snapshot(key,created,c,r.history.at(-1));calls.set(key,created);
      const targets=device?peerTargets(c):profiles.targets(owner,contact,c);
      // Do not block signaling or other contacts on an external push provider.
      notify(targets,key,"ring",expires,contact,created);
      return {id:key,caller:role,language:c.language||'sl',pushRegistered:targets.length>0};
    }
    if(action==='poll'){
      const found=b.id? [b.id,calls.get(b.id)]:[...calls].find(([,v])=>v.owner===owner && (device||v.contact===contact));
      const v=found?.[1];if(!v)return {state:'idle'};
      if(v.owner!==owner || (!device&&v.contact!==contact))fail(403,'Forbidden');
      if(group.orphan(v)){drop(found[0]);return {state:'idle'};}
      if(device&&((route.visible&&!route.visible(v.contact))||(v.handler&&v.handler!==principal)))return {state:'idle'};
      if(!device && v.peerHandler && v.peerHandler!==credentialHash)return {state:'idle'};
      const policy=r.contacts[v.contact];if(!policy?.approved || policy.peerHash!==v.peerHash || !(v.caller==='patient'?policy.outgoing:policy.incoming)){drop(found[0]);return {state:'idle'};}
      return {...group.invite(found[0],v,device),id:found[0],contact:route.local(v.contact),state:v.state,caller:v.caller,patientName:policy.patientName||'',language:v.language||'sl',languageRevision:v.languageRevision||0,pushDelivery:v.pushDelivery||'unregistered',captureEpoch:v.capture?.epoch||0,consent:{patient:v.capture?.patient===true,peer:v.capture?.peer===true},transcripts:device?(v.capture?.rows||[]).filter(x=>x.seq>Number(b.transcriptAfter||0)):[],events:v.events.filter(e=>e.from!==role&&e.seq>Number(b.after||0))};
    }
    const v=calls.get(b.id);if(!v)return {state:'idle'};
    if(v.owner!==owner || v.contact!==contact || !allowed(v))fail(403,'Forbidden');
    if(v.peerHash!==c.peerHash){drop(b.id);fail(403,'Call membership changed');}
    if(!device&&v.peerHandler&&v.peerHandler!==credentialHash)fail(409,'Call handled on another device');
    if(device&&v.handler&&v.handler!==principal)fail(409,'Call handled on another device');
    if(group.orphan(v)&&action!=='end'){drop(b.id);return {state:'idle'};}
    if(action==='mesh')return group.signal(b,v,device);
    if(action==='end'){
      // The end request can overtake a withdrawal sent on the transcription worker.
      if(b.stopForCall===true && v.capture){
        v.capture.patient=false;v.capture.peer=false;v.capture.stopped=true;v.capture.rows=[];
        v.capture.epoch++;for(const job of v.capture.jobs.values())job.abort();v.capture.jobs.clear();
      }
      const h=(r.history||[]).find(h=>h.id===b.id);
      await snapshot(b.id,v,c,h,true);
      const closing=await group.finish(b.id,r,snapshot);
      if(h){h.endedAt=now();h.outcome=(v.state==='accepted'||h.outcome==='accepted')?'ended':v.caller===role?'missed':'declined';await save(owner,r);}
      for(const [key,g] of closing){drop(key);if(r.contacts[g.contact])notify(peerTargets(r.contacts[g.contact]),key,'end',now(),g.contact);}
      drop(b.id);
      if(device||v.state==='ringing')notify(peerTargets(c,credentialHash),b.id,'end',now(),contact);
      if(!device||v.state==='ringing')notify(profiles.targets(owner,contact,c,device?principal:null),b.id,'end',now(),contact);
      return {state:'idle'};}
    if(action==='accept'){
      if(v.state==='accepted'&&v.caller!==role)return {accepted:true};
      if(v.state!=='ringing'||v.caller===role)fail(409,'Not an incoming call');
      // Serialized with poll, decline and signaling. Reserve before the first await.
      if(device)v.handler=principal;else v.peerHandler=credentialHash;
      // Preserve the reservation across transient writes, including retries, but a
      // delayed decline from another member must not close the winning session.
      const h=(r.history||[]).find(h=>h.id===b.id);
      if(!h)fail(503,'Call history unavailable');
      if(h.outcome==='ringing'){
        h.outcome='accepted';h.acceptedAt=now();if(device)h.answeredBy=principal;else h.peerAnsweredBy=credentialHash;
        try{await save(owner,r);}catch(error){v.uncertainAccept=true;throw error;}
      }else if(h.outcome!=='accepted'||h.answeredBy!==v.handler || (v.caller==='patient' && h.peerAnsweredBy!==v.peerHandler)){
        fail(409,'Call state changed');
      }
      // Retrying a failed snapshot must preserve the first acceptance time.
      await snapshot(b.id,v,c,h);
      v.state='accepted';v.expires=now()+7200000;
      if(!device)notify(peerTargets(c,credentialHash),b.id,'end',now(),contact);
      if(device&&profiles.grouped(owner))notify(profiles.targets(owner,contact,c,principal),b.id,'end',now(),contact);
      return {accepted:true};
    }
    if(action==='language'){
      if(!supportedLanguages.includes(b.language))fail(400,'Unsupported call language');
      if(v.language!==b.language){v.language=b.language;v.languageRevision=(v.languageRevision||0)+1;
        if(v.capture){v.capture.epoch++;for(const job of v.capture.jobs.values())job.abort();v.capture.jobs.clear();}}
      return {language:v.language,languageRevision:v.languageRevision||0};
    }
    if(['consent','transcribe','review','selection'].includes(action)){
      if(v.state!=='accepted')fail(409,'Call not accepted');
      v.capture??=group.capture();
      const t=v.capture;
      if(action==='consent'){
        const shared=group.consent(b,v,role);
        if(shared){
          const {key,call}=group.sink(b.id,v);
          await snapshot(key,call,{peerHash:call.peerHash},(r.history||[]).find(h=>h.id===key));
          return {consent:shared};
        }
        // A visible stop is scoped to this call. Rebooting a WebView or a late
        // initial preference cannot restart either side after that decision.
        if(b.stopForCall===true)t.stopped=true;
        t[role]=!t.stopped&&b.enabled===true;t.epoch++;
        if(t.stopped){t.patient=false;t.peer=false;}
        for(const controller of t.jobs.values())controller.abort();t.jobs.clear();
        if(!t[role]){t.rows=[];t.held=false;}
        await snapshot(b.id,v,c,(r.history||[]).find(h=>h.id===b.id));
        return {consent:{patient:t.patient,peer:t.peer}};
      }
      if(b.captureEpoch!==undefined&&b.captureEpoch!==t.epoch)fail(409,'Capture scope changed');
      if(!t.patient||!t.peer)fail(403,'Both participants must consent');
      if(action==='selection'){
        if(!device)fail(403,'Patient device required');
        if(typeof b.text!=='string'||!b.text.trim()||b.text.length>2000)fail(400,'Invalid communicator text');
        t.rows.push({seq:++t.seq,text:b.text.trim(),source:'communicator_text'});if(t.rows.length>100)t.rows.shift();
        await snapshot(b.id,v,c,(r.history||[]).find(h=>h.id===b.id));
        return {recorded:true};
      }
      const jobKey=role+':'+action;
      if(t.jobs.has(jobKey))fail(429,'Processing in progress');
      if(action==='review'&&!device)fail(403,'Patient device required');
      if(action==='review'&&(now()-t.lastReview<60000||!t.rows.length))fail(429,'Review not ready');
      if(action==='transcribe'&&t.count>=900)fail(429,'Call transcription limit');
      if(action==='transcribe'&&b.language!==undefined&&b.language!==v.language)fail(409,'Call language changed');
      if(action==='transcribe'&&now()-(t.lastAudio[role]??-Infinity)<6000)fail(429,'Audio interval');
      const wav=action==='transcribe'?pcmWav(b.audio):null;
      if(wav){const budget=audioBudgets.get(owner)||{count:0,until:now()+3600000};if(budget.count>=420)fail(429,'Hourly transcription limit');budget.count++;audioBudgets.set(owner,budget);}
      const catalog=action==='review'?b.catalog:null;
      if(action==='review'&&(!Array.isArray(catalog)||catalog.length>300||catalog.some(x=>typeof x!=='string'||x.length>160)))fail(400,'Invalid catalog');
      const rows=t.rows.filter(x=>x.seq>Number(b.after||0)).slice(-100).map(x=>({...x})),controller=new AbortController(),epoch=t.epoch;
      t.jobs.set(jobKey,controller);if(wav){t.count++;t.lastAudio[role]=now();}else t.lastReview=now();
      // The provider runs outside the signaling queue. Hangup/revocation never wait for AI.
      return {deferred:async()=>{
        try{
          let reviewUnavailable=false;
          const value=wav?await transcribe({owner,wav,language:v.language,signal:controller.signal}):await review({owner,rows,catalog,signal:controller.signal}).catch(()=>{reviewUnavailable=true;return [];});
          return await enqueue(async()=>{
            const policy=(await record(owner,true)).contacts?.[contact];
            if(calls.get(b.id)!==v||v.expires<=now()||t.epoch!==epoch||!t.patient||!t.peer||!policy?.approved||policy.peerHash!==v.peerHash||!(v.caller==='patient'?policy.outgoing:policy.incoming)||(!device&&!authorizedPeer(policy,credentialHash)))fail(409,'Call consent changed');
            if(wav){const text=String(value||'').trim().slice(0,2000);if(text){
              const {key,call,speaker}=group.sink(b.id,v),rows=call.capture.rows;
              rows.push({seq:++call.capture.seq,text,source:role+'_microphone',...speaker});if(rows.length>100)rows.shift();
              await snapshot(key,call,{peerHash:call.peerHash},(await record(owner)).history?.find(h=>h.id===key));
            }return {processed:true};}
            return {rows,proposals:value,reviewUnavailable};
          });
        }finally{if(t.jobs.get(jobKey)===controller)t.jobs.delete(jobKey);}
      }};
    }
    if(action==='signal'){
      if(v.state!=='accepted')fail(409,'Call not accepted');
      if(!['offer','answer','ice','restart'].includes(b.kind) || JSON.stringify(b.payload).length>60000 || v.events.length>=2000)fail(400,'Invalid signal');
      if((b.kind==='offer')!==(v.caller===role) && !['ice','restart'].includes(b.kind))fail(403,'Wrong signaling role');
      v.events.push({seq:++v.seq,from:role,kind:b.kind,payload:b.payload});return {sent:true};
    }
    fail(404,'Unknown call action');
  }
  function enqueue(work){const job=queue.then(work);queue=job.catch(()=>{});return job;}
  return async(action,body,token,device)=>{const result=await enqueue(()=>execute(action,body,token,device));return result?.deferred?result.deferred():result;};
}
