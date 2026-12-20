// Optional composition root. Never registered by production startup.
// authenticate() resolves an opaque bearer into fresh server-approved scopes.
// Each scope binds the actor, device, role, patient and optional ward. Body
// fields may only select a granted scope, never supply identity or authority.
import {safeId} from './patient-devices.mjs';
import {wardMedia} from './ward-media.mjs';
import {sessionDirectory} from './workspace-identity.mjs';
import {wardNotifications} from './ward-notifications.mjs';
import {inbox} from './workspace-inbox.mjs';
import {callIce} from './call-ice.mjs';

const pictures=new Set(['water','food','toilet','bed']);
function sameLocal(a,b){
  return typeof a.localProfile==='string' && a.localProfile.length>0 && a.localProfile===b.localProfile;
}

function check(value,status=403){if(!value)throw Object.assign(new Error('Denied'),{status})}
export function createWorkspace({access,desk,readApproved,authenticate,ice=callIce,now=Date.now,notify=async()=>{},operations=null}){
  const resolve=authenticate??sessionDirectory(readApproved,now);
  const media=wardMedia(desk,ice,now);
  const {pulse,watch}=wardNotifications(desk,notify,!!operations);
  async function handle(action,b,token){
    check(typeof token==='string' && token.length>=32,401);
    check(b&&typeof b==='object'&&!Array.isArray(b),400);
    if(operations&&action==='joinLink')return operations.link(action,b,token);
    const scopes=await resolve(token);
    if(operations&&action==='profiles'&&scopes.length===0){
      const joinRole=await operations.joinable(token,b.localProfile);
      if(joinRole)return {choices:[],joinable:true,joinRole};
    }
    check(Array.isArray(scopes)&&scopes.length,401);
    if(action==='profiles'){
      const choices=[];
      for(const s of scopes){
        try{
          if(s.role==='employee'){
            await desk.checkAssignment(s.org,s.ward,s.principal,s.device);
          }else if(s.role==='administrator'){
            await desk.stats(s.org,s.ward,s.principal);
          }else{
            if(s.role==='patient')check(s.session?.id===s.device);
            await access.menu(s.profile,s.principal,s.role,s.session);
          }
          const choice={scope:s.key,role:s.role,label:s.label??s.key};
          if(s.role==='patient' && s.org && s.ward && sameLocal(s,b))choice.localWard=true;
          choices.push(choice);
        }catch{/* stale enrollment or revoked scope */}
      }
      // Existing contacts can join an additional pre-authorized patient.
      const joinRole=operations?.joinable?await operations.joinable(token,b.localProfile):null;
      return joinRole?{choices,joinable:true,joinRole}:{choices};
    }
    check(safeId(b.scope));
    const matches=scopes.filter(x=>x.key===b.scope);
    check(matches.length===1);
    const a=matches[0],{role,profile,principal,session,org,ward,device}=a;
    const unit=[org,ward],staff=[org,ward,principal,device];
    if(role==='administrator'){
      if(action==='issueLink'&&operations&&b.role==='employee')return operations.link(action,b,token);
      check(action==='stats');
      return desk.stats(...unit,principal);
    }
    if(role==='employee'){
      if(action==='subscribe'&&operations){
        await desk.checkAssignment(...staff);
        return operations.subscribe(a,token,b);
      }
      if(action==='notice'){
        await desk.checkAssignment(...staff);
        return desk.run(...unit,w=>({waiting:Object.values(w.jobs).some(j=>j.state==='waiting'&&j.ringing.includes(device))}));
      }
      if(action==='dashboard'){
        await desk.heartbeat(...staff);
        const view=await desk.dashboard(...staff);
        void pulse(...unit).catch(()=>{});
        return view;
      }
      if(action==='respond'){
        check(['received','accept','end'].includes(b.op));
        const result=await desk.respond(...staff,b.id,b.op,b.generation);
        void pulse(...unit).catch(()=>{});
        return result;
      }
    }else{
      if(role==='patient')check(session?.id===device);
      const view=await access.menu(profile,principal,role,session);
      if(['inbox','propose','reply'].includes(action))return inbox(access,a,action,b,view.capabilities,now());
      if(action==='selectLocal'&&role==='caregiver'&&view.capabilities.includes('manageProfile')){
        check(safeId(a.localProfile));
        return {target:a.localProfile};
      }
      if(action==='menu'){
        const localMatch=sameLocal(a,b),assigned=role==='patient'&&!!org&&!!ward;
        const menu={role,plan:view.plan,capabilities:view.capabilities,localMatch,ward:assigned};
        if(assigned&&localMatch&&view.capabilities.includes('call')){
          // No heartbeat or media grant from viewing a menu. Recovery is voluntary
          // and belongs only to the same approved device, user and current profile.
          const open=await desk.run(...unit,(w,time,s)=>{
            const p=access.patient(s,profile);
            access.device(p,session);
            access.role(p,principal,['patient']);
            if(!w.patients[profile])return null;
            const job=Object.values(w.jobs).find(c=>c.patient===profile&&c.subject===principal&&
              c.origin===device&&c.state!=='closed');
            return job?{id:job.id,symbol:job.symbol??null,generation:job.generation}:null;
          });
          if(open)menu.pending=open;
        }
        return menu;
      }
      if(role==='caregiver'&&view.capabilities.includes('devices')){
        if(action==='issueLink'||action==='invite')check(view.capabilities.includes('invite'));
        if(action==='issueLink'&&operations)return operations.link(action,b,token);
        if(action==='devices'){
          const devices=await access.devices(profile,principal);
          if(operations?.link)devices.push(...await operations.link(action,b,token));
          return {devices};
        }
        if(operations?.link && ['rename','revoke'].includes(action) &&
          typeof b.id==='string' && b.id.startsWith('linked:'))return operations.link(action,b,token);
        if(action==='invite'){
          check(typeof b.name==='string' && b.name.trim() && b.name.length<=80 && !/[\x00-\x1f\x7f]/.test(b.name),400);
          return access.invitation(profile,principal,b.name.trim());
        }
        if(action==='rename')return access.rename(profile,principal,b.id,b.name);
        if(action==='revoke'){await access.revoke(profile,principal,b.id);return {revoked:true}}
      }
      check(role==='patient' && view.capabilities.includes('call'));
      if(action==='request'){
        if(a.localProfile!=null)check(sameLocal(a,b)||
          (a.legacySingle===true&&b.localProfile===undefined&&scopes.length===1));
        if(b.symbol!=null)check(pictures.has(b.symbol),400);
        const result=await desk.request(...unit,profile,principal,b.id,{origin:device,symbol:b.symbol});
        void pulse(...unit).catch(()=>{});
        return result;
      }
    }
    check(['status','ice','signal','poll','end','consent'].includes(action));
    if(role==='employee')await desk.heartbeat(...staff);
    const result=await media(a,action,b);
    if(action==='end')void pulse(...unit).catch(()=>{});
    return result;
  }
  return {pulse,watch,request:async(...args)=>{
    try{return await handle(...args)}
    catch(e){if(e.status)throw e;check(false)}
  }};
}
