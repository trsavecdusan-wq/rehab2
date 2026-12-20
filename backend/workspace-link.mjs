// Scoped enrollment, never an identity provider. A fresh, independently
// approved device session is required as well as a one-time invitation.
import {createHash,randomBytes,randomUUID} from 'node:crypto';
import {safeId} from './patient-devices.mjs';

export const fingerprint=v=>createHash('sha256').update(v).digest('hex');
function check(ok){if(!ok)throw Object.assign(Error('Enrollment denied'),{status:403})}
const validName=v=>typeof v==='string' && v.trim().length && v.length<=80 && !/[\x00-\x1f\x7f]/.test(v);
export function linking(tx,now){
  return (op,b,token)=>tx(s=>{
    const time=now(),hash=fingerprint(token),r=s.directory?.[hash];
    check(r&&r.revoked===false&&r.expiresAt>time&&safeId(r.device)&&safeId(r.principal));
    const admin=r.scopes.find(g=>g.approved===true&&g.role==='caregiver'&&g.key===b.scope);
    if(op==='issueLink'){
      check(admin&&r.adminUntil>time&&validName(b.name));
      const p=s.patients?.[admin.profile];
      check(p?.roles[r.principal]?.includes('caregiver'));
      const code=randomBytes(32).toString('base64url'),expires=time+86400000;
      s.links??={};
      for(const [id,x] of Object.entries(s.links))if(x.expires<=time)delete s.links[id];
      s.links[fingerprint(code)]={profile:admin.profile,version:p.number,by:hash,scope:admin.key,
        expires,name:b.name.trim()};
      return {code,expires};
    }
    check(op==='joinLink' && /^[A-Za-z0-9_-]{43}$/.test(b.code)&&typeof b.code==='string');
    const link=s.links?.[fingerprint(b.code)];
    check(link&&time<link.expires&&safeId(b.localProfile)&&r.localProfile===b.localProfile);
    const p=s.patients[link.profile],owner=s.directory[link.by];
    check(p&&p.number===link.version);
    if(link.claim){
      check(link.claim===hash && !p.devices[r.device]?.revoked && p.devices[r.device]?.hash===hash);
      return {joined:true};
    }
    check(owner?.revoked===false&&owner.expiresAt>time&&p.roles[owner.principal]?.includes('caregiver')&&
      owner.scopes.some(x=>x.key===link.scope&&x.approved===true&&x.role==='caregiver'&&x.profile===link.profile));
    // No implicit merge, no role escalation, no displacement of another device.
    check(r.joinUntil>time&&r.joinProfile===link.profile&&r.scopes.length===0&&
      !Object.values(s.patients).some(x=>x.devices[r.device])&&
      !Object.values(s.wards??{}).some(w=>w.devices[r.device]));
    check(!p.roles[r.principal]||p.roles[r.principal].includes('patient'));
    p.roles[r.principal]??=['patient'];
    p.devices[r.device]={hash,name:link.name,incoming:true,revoked:false};
    const scope={key:randomUUID(),approved:true,role:'patient',profile:link.profile,localProfile:r.localProfile};
    const placement=Object.values(s.wards??{}).find(w=>w.patients[link.profile]);
    if(placement)Object.assign(scope,{org:placement.org,ward:placement.ward});
    r.scopes.push(scope);link.claim=hash;delete r.joinUntil;delete r.joinProfile;
    return {joined:true};
  });
}
