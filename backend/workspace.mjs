// Optional composition root. Never registered by production startup.
// authenticate() resolves an opaque bearer into fresh server-approved scopes.
// Each scope binds the actor, device, role, patient and optional ward. Body
// fields may only select a granted scope, never supply identity or authority.
import {safeId} from './patient-devices.mjs';
import {wardMedia} from './ward-media.mjs';
import {sessionDirectory} from './workspace-identity.mjs';
import {callIce} from './call-ice.mjs';

function check(value,status=403){if(!value)throw Object.assign(new Error('Denied'),{status})}
export function createWorkspace({access,desk,readApproved,authenticate,ice=callIce,now=Date.now,notify=async()=>{}}){
  const resolve=authenticate??sessionDirectory(readApproved,now);
  const media=wardMedia(desk,ice,now);
  const notified=new Map();
  async function pulse(org,ward){
    const offers=await desk.run(org,ward,w=>{
      const active={};
      for(const c of Object.values(w.jobs))if(c.state==='waiting'){
        for(const device of c.ringing)active[device]=[c.id,c.generation].join('/');
      }
      return active;
    });
    const prefix=org+'/'+ward+'/';
    for(const key of notified.keys())if(key.startsWith(prefix)&&!offers[key.slice(prefix.length)]){
      notified.delete(key);
      try{await notify(key.slice(prefix.length),'clear')}catch{/* actual state is polled */}
    }
    for(const [device,id] of Object.entries(offers)){
      const key=prefix+device;
      if(notified.get(key)===id)continue;
      notified.set(key,id);
      try{await notify(device,'refresh')}catch{if(notified.get(key)===id)notified.delete(key)}
    }
  }
  async function handle(action,b,token){
    check(typeof token==='string' && token.length>=32,401);
    const scopes=await resolve(token);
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
          choices.push({scope:s.key,role:s.role,label:s.label??s.key});
        }catch{/* stale enrollment or revoked scope */}
      }
      return {choices};
    }
    check(safeId(b.scope));
    const matches=scopes.filter(x=>x.key===b.scope);
    check(matches.length===1);
    const a=matches[0],{role,profile,principal,session,org,ward,device}=a;
    const unit=[org,ward],staff=[org,ward,principal,device];
    if(role==='administrator'){
      check(action==='stats');
      return desk.stats(...unit,principal);
    }
    if(role==='employee'){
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
      if(action==='menu')return {role,plan:view.plan,capabilities:view.capabilities,
        localMatch:typeof a.localProfile==='string' && a.localProfile.length>0 && a.localProfile===b.localProfile,
        ward:role==='patient'&&!!org&&!!ward};
      if(role==='caregiver'&&view.capabilities.includes('devices')){
        if(action==='devices')return {devices:await access.devices(profile,principal)};
        if(action==='invite'){
          check(typeof b.name==='string' && b.name.trim() && b.name.length<=80 && !/[\x00-\x1f\x7f]/.test(b.name),400);
          return access.invitation(profile,principal,b.name.trim());
        }
        if(action==='rename')return access.rename(profile,principal,b.id,b.name);
        if(action==='revoke'){await access.revoke(profile,principal,b.id);return {revoked:true}}
      }
      check(role==='patient' && view.capabilities.includes('call'));
      if(action==='request'){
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
  return {pulse,request:async(...args)=>{
    try{return await handle(...args)}
    catch(e){if(e.status)throw e;check(false)}
  }};
}
