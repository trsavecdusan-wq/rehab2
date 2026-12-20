// Private transaction service for a department. No production router or emergency dispatch.
// tx must commit each callback atomically or discard the whole change (including on restart).
// The host supplies authenticated subject IDs and verified device IDs. Only the trusted
// provisioning adapter may call provision, assign, place and schedule.
import {safeId} from './patient-devices.mjs';

function check(value,code='FORBIDDEN'){if(!value)throw new Error(code)}
function ids(...values){check(values.every(safeId),'INVALID_ID')}
function array(map){return Object.values(map)}
function authorized(w,employee,now){
  const shift=w.shifts[employee];
  if(!shift||shift.from>now||now>=shift.until)return false;
  if(!shift.cover)return true;
  const original=w.shifts[shift.cover];
  return !!original&&!original.cover&&original.from<=now&&now<original.until;
}
function member(w,employee,device,now){
  const d=w.devices[device];
  return !!d&&d.employee===employee&&d.until>now&&authorized(w,employee,now);
}
function tick(s,now){
  const queue=[],occupied=new Set(),pending=new Set();
  for(const w of array(s.wards)){
    for(const c of array(w.jobs)){
      if(c.state==='closed')continue;
      if(c.state==='active'){
        if(!member(w,c.employee,c.device,now)){
          // Keep the reservation through a short reconnect. After the lease
          // ends, a former session cannot reclaim a new acceptance generation.
          if(c.lostAt==null)c.lostAt=Math.min(now,w.devices[c.device]?.until??now);
          if(!authorized(w,c.employee,now)||now-c.lostAt>=w.grace){
            c.state='waiting';c.employee=null;c.device=null;c.lostAt=null;
          }
        }else c.lostAt=null;
        if(c.state==='active'){
          occupied.add(c.device);occupied.add('@'+c.employee);occupied.add('#'+c.patient);
          continue;
        }
      }
      c.ringing=[];
      if(now-c.at>=w.escalate && c.escalatedAt==null)c.escalatedAt=now;
      queue.push([w,c]);
    }
  }
  queue.sort(([,a],[,b])=>Number(b.urgent)-Number(a.urgent)||a.order-b.order);
  for(const [w,c] of queue){
    if(occupied.has('#'+c.patient)||pending.has('#'+c.patient))continue;
    for(const [device,d] of Object.entries(w.devices)){
      if(!member(w,d.employee,device,now)||occupied.has(device)||occupied.has('@'+d.employee)||
        pending.has(device)||pending.has('@'+d.employee))continue;
      const shift=w.shifts[d.employee];
      if(shift.reserve&&c.escalatedAt==null)continue;
      c.ringing.push(device);
    }
    if(c.ringing.length){
      pending.add('#'+c.patient);
      for(const device of c.ringing){pending.add(device);pending.add('@'+w.devices[device].employee)}
    }
  }
}

export class WardDesk{
  constructor(tx,{now=Date.now}={}){this.tx=tx;this.now=now}
  provision(org,ward,admin,{escalate=30000,grace=15000}={}){
    ids(org,ward,admin);
    check([escalate,grace].every(v=>Number.isSafeInteger(v)&&v>0&&v<=3600000),'INVALID_TIME');
    return this.tx(s=>{
      s.wards??={};const key=org+'/'+ward;
      check(!s.wards[key],'EXISTS');
      s.wards[key]={org,ward,admin,escalate,grace,patients:{},shifts:{},devices:{},jobs:{}};
    });
  }
  run(org,ward,fn){
    ids(org,ward);
    return this.tx(s=>{
      const w=s.wards?.[org+'/'+ward];check(w);
      const now=this.now();tick(s,now);
      const out=fn(w,now,s);
      tick(s,now);
      return structuredClone(out);
    });
  }
  authorizePlacement(org,ward,patient,caregiver,until){
    ids(patient,caregiver);
    return this.run(org,ward,(w,now,s)=>{
      const p=s.patients?.[patient];
      check(p?.roles[caregiver]?.includes('caregiver')&&Number.isSafeInteger(until)&&until>now);
      p.placement={org,ward,caregiver,until};
    });
  }
  place(org,ward,admin,patient,room){
    ids(admin,patient,room);
    return this.run(org,ward,(w,now,s)=>{
      const p=s.patients?.[patient],grant=p?.placement;
      check(w.admin===admin && grant?.org===org && grant.ward===ward && grant.until>now &&
        p.roles[grant.caregiver]?.includes('caregiver'));
      delete p.placement;
      check(!array(s.wards).some(other=>other!==w&&other.patients[patient]),'ALREADY_PLACED');
      w.patients[patient]={room};
    });
  }
  schedule(org,ward,admin,employee,shift){
    ids(admin,employee);
    return this.run(org,ward,(w,now)=>{
      check(w.admin===admin);
      if(shift===null){
        for(const [sub,v] of Object.entries(w.shifts))if(v.cover===employee){
          delete w.shifts[sub];
          for(const [id,d] of Object.entries(w.devices))if(d.employee===sub)delete w.devices[id];
        }
        delete w.shifts[employee];
        for(const [id,d] of Object.entries(w.devices))if(d.employee===employee)delete w.devices[id];
        return;
      }
      const {from,until,cover=null,reserve=false}=shift;
      check(Number.isSafeInteger(from)&&Number.isSafeInteger(until)&&from<until&&until>now&&typeof reserve==='boolean');
      if(cover!==null){
        ids(cover);const parent=w.shifts[cover];
        check(parent&&!parent.cover&&cover!==employee&&parent.from<=from&&until<=parent.until);
      }
      if(w.shifts[employee]){
        for(const d of array(w.devices))if(d.employee===employee)d.until=0;
      }
      w.shifts[employee]={from,until,cover,reserve};
    });
  }
  assign(org,ward,admin,employee,device){
    ids(admin,employee,device);
    return this.run(org,ward,(w,now,s)=>{
      check(w.admin===admin && w.shifts[employee]);
      check(!array(s.wards).some(x=>x.devices[device]),'DEVICE_IN_USE');
      w.devices[device]={employee,until:0};
    });
  }
  heartbeat(org,ward,employee,device){
    ids(employee,device);
    return this.run(org,ward,(w,now)=>{
      check(w.devices[device]?.employee===employee&&authorized(w,employee,now));
      w.devices[device].until=now+30000;
    });
  }
  dashboard(org,ward,employee,device){
    ids(employee,device);
    return this.run(org,ward,(w,now)=>{
      check(member(w,employee,device,now));
      const patients=Object.entries(w.patients).map(([patient,{room}])=>({patient,room}));
      const requests=array(w.jobs).filter(c=>c.ringing.includes(device)||
        (c.state==='active'&&c.device===device&&c.employee===employee)).map(c=>({
          id:c.id,patient:c.patient,state:c.state,symbol:c.symbol,generation:c.generation,
          received:c.receivedAt!==null,escalated:c.escalatedAt!=null}));
      return {patients,requests};
    });
  }
  request(org,ward,patient,principal,id,{symbol=null}={}){
    ids(patient,principal,id);
    if(symbol!==null)ids(symbol);
    return this.run(org,ward,(w,now,s)=>{
      check(w.patients[patient] && s.patients[patient].roles[principal]?.includes('patient'));
      const prior=w.jobs[id];
      if(prior){
        check(prior.patient===patient && prior.symbol===symbol,'REQUEST_CONFLICT');
        return {id,state:prior.state,duplicate:true};
      }
      s.queueOrder=(s.queueOrder??0)+1;
      w.jobs[id]={id,patient,symbol,order:s.queueOrder,at:now,receivedAt:null,
        state:'waiting',ringing:[],generation:0,urgent:false,history:[]};
      return {id,state:'waiting',duplicate:false};
    });
  }
  prioritize(org,ward,admin,id){
    ids(admin,id);
    return this.run(org,ward,w=>{
      check(admin===w.admin && w.jobs[id]?.state==='waiting');
      w.jobs[id].urgent=true;
    });
  }
  respond(org,ward,employee,device,id,op,generation){
    ids(employee,device,id);
    return this.run(org,ward,(w,now,s)=>{
      check(member(w,employee,device,now));
      const c=w.jobs[id];check(c,'UNKNOWN_REQUEST');
      if(c.state==='active'&&c.employee===employee&&c.device===device){
        if(op==='accept'&&generation===c.generation-1)return {generation:c.generation,stop:[],repeated:true};
        check(op==='end'&&generation===c.generation,'STALE_SESSION');
        c.state='closed';c.closedAt=now;return {closed:true};
      }
      check(c.state==='waiting'&&c.ringing.includes(device)&&generation===c.generation,'NOT_OFFERED');
      if(op==='received'){c.receivedAt??=now;return {received:true}}
      check(op==='accept');
      const stop=c.ringing.filter(d=>d!==device);
      c.receivedAt??=now;
      c.state='active';c.generation++;c.employee=employee;c.device=device;c.ringing=[];
      c.history.push({at:now,employee,generation:c.generation});
      return {generation:c.generation,stop,repeated:false};
    });
  }
  // A signaling adapter must check this for every media, lesson and game action.
  session(org,ward,employee,device,id,generation){
    ids(employee,device,id);
    return this.run(org,ward,(w,now)=>{
      const c=w.jobs[id];check(member(w,employee,device,now)&&c?.state==='active'&&
        c.device===device&&c.employee===employee&&c.generation===generation);
      return {id,generation,patient:c.patient};
    });
  }
  stats(org,ward,admin){
    ids(admin);
    return this.run(org,ward,w=>{
      check(w.admin===admin);
      const jobs=array(w.jobs);
      return {requests:jobs.length,received:jobs.filter(c=>c.receivedAt!=null).length,
        answered:jobs.filter(c=>c.history.length).length,active:jobs.filter(c=>c.state==='active').length,
        waiting:jobs.filter(c=>c.state==='waiting').length,
        escalated:jobs.filter(c=>c.escalatedAt!=null).map(c=>c.id),
        firstResponseMs:jobs.filter(c=>c.history.length).map(c=>c.history[0].at-c.at)};
    });
  }
}
