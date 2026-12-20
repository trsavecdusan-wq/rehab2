// Signaling for an accepted request, isolated per membership and generation.
// The transaction verifies ownership before every read/write. SDP and ICE
// are transient. No media or descriptions enter the patient record.
import {member} from './ward-routing.mjs';
import {safeId} from './patient-devices.mjs';

function requireState(ok,status=403){
  if(!ok)throw Object.assign(new Error('Workspace session rejected'),{status});
}

export function wardMedia(desk,ice,now=Date.now){
  const rooms=new Map();
  function prune(){
    for(const [key,room] of rooms)if(room.until<=now())rooms.delete(key);
  }
  return async function media(actor,operation,b){
    const {org,ward,role,principal,device,profile}=actor;
    requireState(safeId(b.id)&&safeId(device)&&safeId(principal));
    const patient=role==='patient';
    const side=patient?'patient':'peer';
    const generation=b.generation;
    const key=[org,ward,b.id,generation].join('/');
    prune();
    const snapshot=await desk.run(org,ward,(w,time,s)=>{
      const c=w.jobs[b.id];requireState(c);
      if(patient){
        requireState(c.patient===profile && c.origin===device && c.subject===principal &&
          s.patients[profile]?.roles[principal]?.includes('patient'));
      }else requireState(role==='employee'&&member(w,principal,device,time)&&
        c.device===device&&c.employee===principal);
      if(patient && c.state!=='closed' && (operation==='status' ||
          (operation==='poll'&&generation===c.generation)))c.originUntil=time+60000;
      if(operation==='status'&&patient)return {state:c.state,generation:c.generation,symbol:c.symbol,received:c.receivedAt!==null};
      requireState(Number.isSafeInteger(generation)&&generation===c.generation,409);
      if(operation==='end'){
        if(!patient)requireState(c.state==='active');
        c.state='closed';c.ringing=[];c.closedAt??=time;
        return {closed:true};
      }
      // A staff acknowledgment is never consent to a video session.
      requireState(c.symbol==null,403);
      requireState(c.state==='active',409);
      // Commit only a high-water mark. After a host restart replay no stale
      // descriptions. Even a v1 client with a nonzero cursor sees a restart.
      const lost=!rooms.has(key) && c.cursorGeneration===generation && c.cursor>0;
      if(c.cursorGeneration!==generation){c.cursorGeneration=generation;c.cursor=0}
      if(lost)c.cursor++;
      if(operation==='signal')c.cursor++;
      return {id:c.id,state:'accepted',restart:lost?c.cursor-(operation==='signal'?1:0):0,seq:c.cursor};
    });
    if(operation==='status')return snapshot;
    if(operation==='end'){rooms.delete(key);return snapshot}

    const room=rooms.get(key)??{events:[],size:0};
    room.until=now()+120000;rooms.set(key,room);
    const {restart,seq,...view}=snapshot;
    if(restart)room.events.push({seq:restart,kind:'restart',from:'peer',payload:{}});
    if(operation==='ice')return ice();
    if(operation==='consent')return {enabled:false};
    if(operation==='poll'){
      const after=b.after??0;
      requireState(Number.isSafeInteger(after)&&after>=0,400);
      return {...view,events:room.events.filter(e=>e.from!==side && e.seq>after).slice(0,32),
        consent:false,transcripts:[],transcription:false};
    }
    requireState(operation==='signal' && ['offer','answer','ice','restart'].includes(b.kind),400);
    requireState((b.kind!=='offer'||patient)&&(b.kind!=='answer'||!patient));
    requireState(b.payload && typeof b.payload==='object' && !Array.isArray(b.payload),400);
    const bytes=Buffer.byteLength(JSON.stringify(b.payload));
    requireState(bytes<=60000 && room.size+bytes<=2000000 && room.events.length<2000,413);
    room.events.push({seq,from:side,kind:b.kind,payload:structuredClone(b.payload)});
    room.size+=bytes;
    return {sent:true};
  };
}
