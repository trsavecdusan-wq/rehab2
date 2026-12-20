// Internal v1. Deterministic lease and queue transitions. Operates exclusively
// on a transaction-local snapshot. No storage, authorization tokens, or network.
function array(map){return Object.values(map)}
export function authorized(w,employee,now){
  const shift=w.shifts[employee];
  if(!shift||shift.from>now||now>=shift.until)return false;
  if(!shift.cover)return true;
  const original=w.shifts[shift.cover];
  return !!original&&!original.cover&&original.from<=now&&now<original.until;
}
export function member(w,employee,device,now){
  const d=w.devices[device];
  return !!d&&d.employee===employee&&d.until>now&&authorized(w,employee,now);
}
export function tick(s,now){
  const queue=[],occupied=new Set(),pending=new Set();
  for(const w of array(s.wards)){
    for(const c of array(w.jobs)){
      if(c.state==='closed')continue;
      if(c.origin!=null){
        const p=s.patients?.[c.patient];
        // A disabled origin must not retain an active staff session. A lost
        // network has a grace period while the same device recovers.
        if(!p?.devices[c.origin] || p.devices[c.origin].revoked ||
           !p.roles[c.subject]?.includes('patient') || now>=c.originUntil){
          c.state='closed';c.closedAt=now;c.ringing=[];continue;
        }
      }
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
      const reachable=member(w,d.employee,device,now)||
        (d.wakeUntil>now&&authorized(w,d.employee,now));
      if(!reachable||occupied.has(device)||occupied.has('@'+d.employee)||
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

