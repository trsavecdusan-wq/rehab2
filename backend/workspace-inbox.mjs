import {capabilitiesFor} from './feature-policy.mjs';
import {safeId} from './patient-devices.mjs';

// No free text, media or clinical progress. Acknowledgment records a choice,
// never task completion. Every retry rechecks role, terms and device.
export function inbox(access,a,action,b,capabilities,now){
  const {role,profile,principal,session}=a;
  function check(v){if(!v)throw Error('Not authorized')}
  return access.tx(s=>{
    const p=access.patient(s,profile);
    access.role(p,principal,[role]);
    // Menus can outlive a licence. Check the current grant inside the write transaction.
    const current=capabilitiesFor(role,p.grant,now).capabilities.filter(k=>capabilities.includes(k));
    const lesson=capabilitiesFor('therapist',p.grant,now).capabilities.includes('lesson');
    const patient=role==='patient',contact=role==='contact';
    if(patient){
      access.device(p,session);
      check(a.localProfile&&a.localProfile===b.localProfile);
    }else check(contact?current.includes('call'):role==='therapist'&&current.includes('lesson')&&lesson);
    const box=p.workspaceOffers??={};
    for(const [id,item] of Object.entries(box))if(item.until<=now)delete box[id];
    const valid=x=>x.kind==='callback'||(x.kind==='lesson'&&lesson&&x.revision===p.grant?.revision);
    if(action==='propose'){
      check(!patient&&safeId(b.id));
      const kind=contact?'callback':'lesson';
      const prior=box[b.id];
      if(prior)check(valid(prior)&&prior.by===principal&&prior.kind===kind);
      else {
        check(Object.keys(box).length<128);
        const duplicate=Object.values(box).find(x=>valid(x)&&x.by===principal&&x.kind===kind&&!x.answer);
        if(duplicate)return {sent:true,duplicate:true};
        box[b.id]={by:principal,kind,until:now+86400000};
        if(kind==='lesson'){
          box[b.id].revision=p.grant.revision;
          if(p.grant.end!=null)box[b.id].until=Math.min(box[b.id].until,p.grant.end);
        }
      }
      return {sent:true};
    }
    const visible=x=>valid(x)&&p.roles[x.by]?.includes(x.kind==='callback'?'contact':'therapist')&&
      (patient?!x.answer:x.by===principal&&x.kind===(contact?'callback':'lesson'));
    if(action==='inbox')return {offers:Object.entries(box).filter(([,x])=>visible(x))
      .map(([id,x])=>({id,kind:x.kind,answer:x.answer??'pending'}))};
    const item=box[b.id];
    check(action==='reply'&&patient&&safeId(b.id)&&item&&['accepted','declined'].includes(b.answer));
    check(valid(item)&&p.roles[item.by]?.includes(item.kind==='callback'?'contact':'therapist'));
    check(item.answer===b.answer||visible(item));
    item.answer=b.answer;
    return {answer:item.answer,kind:item.kind};
  });
}
