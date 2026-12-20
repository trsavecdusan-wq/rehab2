// Scoped enrollment, never an identity provider. A fresh, independently
// approved device session is required as well as a one-time invitation.
import {createHash,randomBytes,randomUUID} from 'node:crypto';
import {authorized} from './ward-routing.mjs';
import {safeId} from './patient-devices.mjs';

export const fingerprint=v=>createHash('sha256').update(v).digest('hex');
function check(ok){if(!ok)throw Object.assign(Error('Enrollment denied'),{status:403})}
const validName=v=>typeof v==='string' && v.trim().length && v.length<=80 && !/[\x00-\x1f\x7f]/.test(v);
export function linking(tx,now){
  return (op,b,token)=>tx(s=>{
    const time=now(),hash=fingerprint(token),r=s.directory?.[hash];
    check(r&&r.revoked===false&&r.expiresAt>time&&safeId(r.device)&&safeId(r.principal));
    const admin=r.scopes.find(g=>g.approved===true&&g.key===b.scope);
    // Delegation is local to this issuer and patient, not ownership of a contact's phone.
    // A reference cannot collide with historical patient device IDs (safeId excludes ':').
    if(['devices','rename','revoke'].includes(op)){
      const p=s.patients?.[admin?.profile];
      check(admin?.role==='caregiver'&&Number.isSafeInteger(r.adminUntil)&&r.adminUntil>time&&
        p?.roles[r.principal]?.includes('caregiver'));
      const matches=[];
      for(const row of Object.values(s.directory)){
        if(row.revoked!==false||row.expiresAt<=time)continue;
        for(const grant of row.scopes){
          if(grant.approved===true&&grant.profile===admin.profile&&['contact','therapist'].includes(grant.role)&&
             grant.issuedBy===hash&&grant.issuedScope===admin.key&&grant.issuedVersion===p.number&&
             p.roles[row.principal]?.includes(grant.role)&&safeId(grant.managementId))matches.push(grant);
        }
      }
      if(op==='devices')return matches.map(g=>({id:'linked:'+g.managementId,name:g.deviceLabel,role:g.role}));
      const selected=matches.filter(g=>'linked:'+g.managementId===b.id);
      check(selected.length===1);
      const grant=selected[0];
      if(op==='rename'){
        check(validName(b.name));grant.deviceLabel=b.name.trim();
        return {renamed:true};
      }
      grant.approved=false;
      return {revoked:true};
    }
    if(op==='issueLink'){
      check(admin&&r.adminUntil>time&&validName(b.name));
      const role=b.role??'patient';
      const p=s.patients?.[admin.profile];
      if(role==='employee'){
        check(admin.role==='administrator'&&s.wards?.[admin.org+'/'+admin.ward]?.admin===r.principal);
      }else check(['patient','contact','caregiver','therapist'].includes(role)&&
        admin.role==='caregiver'&&p?.roles[r.principal]?.includes('caregiver'));
      const code=randomBytes(32).toString('base64url'),expires=time+86400000;
      s.links??={};
      for(const [id,x] of Object.entries(s.links))if(x.expires<=time)delete s.links[id];
      const grant=role==='employee'?{org:admin.org,ward:admin.ward}:{profile:admin.profile,version:p.number};
      s.links[fingerprint(code)]={...grant,by:hash,scope:admin.key,role,expires,name:b.name.trim()};
      return {code,expires};
    }
    check(op==='joinLink' && /^[A-Za-z0-9_-]{43}$/.test(b.code)&&typeof b.code==='string');
    const link=s.links?.[fingerprint(b.code)];
    check(link&&time<link.expires&&safeId(b.localProfile)&&r.localProfile===b.localProfile);
    const role=link.role??'patient',owner=s.directory[link.by],p=s.patients?.[link.profile];
    if(Object.hasOwn(b,'expectedRole'))check(b.expectedRole===role);
    const same=x=>x.approved===true&&x.role===role&&
      (role==='employee'?x.org===link.org&&x.ward===link.ward:x.profile===link.profile);
    if(role!=='employee')check(p&&p.number===link.version);
    if(role==='caregiver')check(Number.isSafeInteger(r.adminUntil)&&r.adminUntil>time);
    if(link.claim){
      check(link.claim===hash&&r.scopes.some(same));
      if(role==='patient')check(!p.devices[r.device]?.revoked&&p.devices[r.device]?.hash===hash);
      else if(role==='employee'){
        const w=s.wards[link.org+'/'+link.ward];
        check(w.devices[r.device]?.employee===r.principal&&authorized(w,r.principal,time));
      }else check(p.roles[r.principal]?.includes(role));
      return {joined:true};
    }
    check(owner?.revoked===false&&owner.expiresAt>time&&r.joinUntil>time);
    if(r.scopes.length)check(r.additional===true&&['contact','caregiver','therapist'].includes(role)&&
      safeId(r.joinTarget)&&!r.scopes.some(same)&&
      r.scopes.some(g=>g.approved&&g.role===role&&g.localProfile===r.localProfile));
    const issuer=owner.scopes.find(x=>x.key===link.scope&&x.approved===true);
    check((r.joinRole??'patient')===role);
    const binding={key:randomUUID(),approved:true,role,localProfile:r.additional?r.joinTarget:r.localProfile,label:r.joinLabel??role};
    if(role==='employee'){
      const w=s.wards?.[link.org+'/'+link.ward];
      check(issuer?.role==='administrator'&&issuer.org===link.org&&issuer.ward===link.ward&&
        w?.admin===owner.principal&&r.joinOrg===link.org&&r.joinWard===link.ward&&
        w.devices[r.device]?.employee===r.principal&&authorized(w,r.principal,time));
      Object.assign(binding,{org:link.org,ward:link.ward});
    }else{
      check(p.roles[owner.principal]?.includes('caregiver')&&issuer?.role==='caregiver'&&
        issuer.profile===link.profile&&r.joinProfile===link.profile);
      binding.profile=link.profile;
      if(role!=='patient')check(p.roles[r.principal]?.includes(role));
    }
    // Optional, explicit replacement authorized by the private directory,
    // never from the Android request. The transaction must either grant the
    // new device AND retire this exact scope or leave both states untouched.
    if(r.replaceGrant!==undefined){
      const ref=r.replaceGrant;
      check(['patient','contact','therapist'].includes(role)&&ref&&
        /^[a-f0-9]{64}$/.test(ref.hash)&&safeId(ref.key)&&ref.hash!==hash&&
        ref.issuer===link.by&&ref.version===p.number&&ref.invite===fingerprint(b.code));
      const prev=s.directory[ref.hash];
      check(prev&&prev.revoked===false&&prev.principal===r.principal&&prev.device!==r.device);
      const old=prev.scopes.find(g=>g.key===ref.key&&same(g));
      check(old);
      if(role==='patient'){
        const d=p.devices[prev.device];
        check(d&&!d.revoked&&d.hash===ref.hash);
        check(!Object.values(p.calls).some(c=>c.state!=='ended'&&
          (c.accepted===prev.device||c.ringing.includes(prev.device))));
        check(!Object.values(s.wards??{}).some(w=>Object.values(w.jobs)
          .some(c=>c.origin===prev.device&&c.state!=='closed')));
        d.revoked=true;
      }else check(old.issuedBy===link.by&&old.issuedScope===link.scope&&old.issuedVersion===p.number);
      old.approved=false;
      delete r.replaceGrant;
    }
    if(role==='contact'||role==='therapist')Object.assign(binding,{
      managementId:randomUUID(),issuedBy:link.by,issuedScope:link.scope,issuedVersion:p.number,deviceLabel:link.name
    });
    if(role!=='patient'){
      r.scopes.push(binding);link.claim=hash;
      delete r.additional;delete r.joinTarget;delete r.joinLabel;
      delete r.joinUntil;delete r.joinRole;delete r.joinProfile;delete r.joinOrg;delete r.joinWard;
      return {joined:true};
    }
    // No implicit merge, no role escalation, no displacement of another device.
    check(r.joinUntil>time&&r.joinProfile===link.profile&&r.scopes.length===0&&
      !Object.values(s.patients).some(x=>x.devices[r.device])&&
      !Object.values(s.wards??{}).some(w=>w.devices[r.device]));
    check(!p.roles[r.principal]||p.roles[r.principal].includes('patient'));
    p.roles[r.principal]??=['patient'];
    p.devices[r.device]={hash,name:link.name,incoming:true,revoked:false};
    const scope=binding;
    const placement=Object.values(s.wards??{}).find(w=>w.patients[link.profile]);
    if(placement)Object.assign(scope,{org:placement.org,ward:placement.ward});
    r.scopes.push(scope);link.claim=hash;delete r.joinUntil;delete r.joinProfile;
    return {joined:true};
  });
}
