// Private composition for a single persistent ward host, never production startup.
// Only trusted host code can provision identities. HTTP has no directory writer.
import {workspaceDb} from './workspace-db.mjs';
import {ProfileAccess} from './profile-access.mjs';
import {WardDesk} from './ward-desk.mjs';
import {createWorkspace} from './workspace.mjs';
import {linking,fingerprint} from './workspace-link.mjs';
import {safeId} from './patient-devices.mjs';
import {authorized} from './ward-routing.mjs';

function check(value){if(!value)throw Error('Host policy rejected')}
function valid(r,time){return r&&r.revoked===false&&Number.isSafeInteger(r.expiresAt)&&r.expiresAt>time}
function assignment(s,w,d,time){
  const r=s.directory?.[d?.binding];
  return valid(r,time)&&r.principal===d.employee&&r.scopes.some(x=>x.approved===true&&
    x.role==='employee'&&x.org===w.org&&x.ward===w.ward);
}
export function openWorkspaceHost({path,key,issuer,ice,push,alarm,now=Date.now}){
  check(typeof alarm==='function'&&typeof push==='function'&&typeof ice==='function'&&issuer?.type==='public');
  const db=workspaceDb(path,key),timers=new Map();
  const tx=fn=>db.tx(s=>{
    for(const w of Object.values(s.wards??{})){
      for(const d of Object.values(w.devices)){
        if(d.binding&&!assignment(s,w,d,now())){
          d.until=0;d.wakeUntil=0;delete d.push;
        }
      }
    }
    return fn(s);
  });
  const access=new ProfileAccess(tx,{issuer,now}),desk=new WardDesk(tx,{now});
  const operations={
    link:linking(tx,now),
    joinable:(token,local)=>tx(s=>{
      const r=s.directory?.[fingerprint(token)];
      return valid(r,now())&&(r.scopes.length===0||r.additional===true)&&r.joinUntil>now()&&safeId(local)&&local===r.localProfile
        ? r.joinRole??'patient':null;
    }),
    subscribe:(a,token,b)=>desk.run(a.org,a.ward,(w,time,s)=>{
      const d=w.devices[a.device],hash=fingerprint(token),r=s.directory[hash];
      check(d&&d.employee===a.principal&&r.device===a.device&&valid(r,time)&&authorized(w,d.employee,time));
      check(b.push===null||typeof b.push==='string'&&/^[a-zA-Z0-9._:-]{20,4096}$/.test(b.push));
      d.binding=hash;check(assignment(s,w,d,time));
      if(b.push!==null)for(const other of Object.values(s.wards))for(const [id,old] of Object.entries(other.devices)){
        if(old!==d&&old.push===b.push&&(old.binding!==hash||id!==a.device)){delete old.push;old.wakeUntil=0}
      }
      if(w.delivery&&d.push!==b.push)delete w.delivery[a.device];
      d.push=b.push;d.wakeUntil=b.push?Math.min(r.expiresAt,w.shifts[d.employee].until):0;
      return {registered:!!b.push};
    })
  };
  const notify=async(device,event,org,ward)=>{
    const target=await desk.run(org,ward,(w,time,s)=>{
      const d=w.devices[device];
      if(!d?.push||!assignment(s,w,d,time)||!authorized(w,d.employee,time))return null;
      return d.push;
    });
    if(!target){if(event==='refresh')throw Error('Push unavailable');return}
    const result=await push(target,null,'ward_'+event,now()+30000);
    check(result?.sent);
  };
  const workspace=createWorkspace({access,desk,operations,now,ice,notify,
    readApproved:hash=>tx(s=>s.directory?.[hash])});
  return {access,desk,request:workspace.request,pulse:workspace.pulse,
    async start(){
      const wards=await tx(s=>Object.values(s.wards??{}).map(w=>[w.org,w.ward]));
      for(const [org,ward] of wards){
        const id=org+'/'+ward;
        if(!timers.has(id))timers.set(id,workspace.watch(org,ward,alarm));
        await workspace.pulse(org,ward);
      }
    },
    approve(hash,record){
      check(/^[0-9a-f]{64}$/.test(hash)&&valid(record,now())&&safeId(record.device)&&
        safeId(record.principal)&&Array.isArray(record.scopes)&&record.scopes.every(g=>safeId(g.key))&&
        (record.joinLabel===undefined||typeof record.joinLabel==='string'&&record.joinLabel.trim()&&record.joinLabel.length<=80)&&
        new Set(record.scopes.map(g=>g.key)).size===record.scopes.length&&
        ['patient','contact','caregiver','therapist','employee'].includes(record.joinRole??'patient'));
      return tx(s=>{
        s.directory??={};const prior=s.directory[hash];
        check(!prior||prior.revoked===false&&prior.device===record.device&&prior.principal===record.principal);
        for(const [id,other] of Object.entries(s.directory))if(id!==hash&&valid(other,now()))check(other.device!==record.device);
        s.directory[hash]=structuredClone(record);
      });
    },
    // Directory control plane only. Never accept role or target IDs from HTTP.
    // The existing grants stay valid across a cancelled or interrupted scan.
    prepareAdditional(hash,{role,profile,local,target,label,until}){
      return tx(s=>{
        const r=s.directory?.[hash],p=s.patients?.[profile],time=now();
        check(valid(r,time)&&safeId(profile)&&safeId(local)&&safeId(target)&&
          ['contact','caregiver','therapist'].includes(role)&&
          r.scopes.some(g=>g.approved===true&&g.role===role&&g.localProfile===local)&&
          !r.scopes.some(g=>g.approved===true&&(g.role!==role||g.profile===profile))&&
          p?.roles[r.principal]?.includes(role)&&!r.replaceGrant);
        if(role==='caregiver')check(r.adminUntil>time&&!r.scopes.some(g=>g.localProfile===target));
        else check(target===local);
        check(typeof label==='string'&&label.trim()&&label.length<=80&&
          Number.isSafeInteger(until)&&until>time&&until<=Math.min(r.expiresAt,time+86400000));
        Object.assign(r,{additional:true,localProfile:local,joinTarget:target,joinUntil:until,
          joinLabel:label,joinProfile:profile,joinRole:role});
      });
    },
    revoke(hash){
      return tx(s=>{
        const r=s.directory?.[hash];check(r);r.revoked=true;
        for(const x of r.scopes){
          if(x.role==='patient'){
            const d=s.patients?.[x.profile]?.devices[r.device];
            if(d&&d.hash===hash)d.revoked=true;
          }
        }
      });
    },
    close(){for(const stop of timers.values())stop();timers.clear();db.close()}
  };
}
