// Server-side only. Principals and verified device sessions are supplied by the
// authentication adapter, never deserialized from a client role or license flag.
import {verify} from 'node:crypto';
import {PatientDevices,safeId} from './patient-devices.mjs';

const plans=new Set(['DEMO','BASIC','PRO','PROFESSIONAL']);
const permitted={
  patient:['communicate','emergency','ownData','call','learn','recommend'],
  contact:['call','sharedActivity'],
  caregiver:['manageProfile','devices','invite','review'],
  therapist:['lesson','progress']
};
const basic=new Set(['communicate','emergency','ownData','call','sharedActivity','devices','manageProfile','invite']);
function check(ok){if(!ok)throw new Error('NOT_AUTHORIZED')}

export class ProfileAccess extends PatientDevices {
  constructor(tx,{issuer,now=Date.now}={}){
    super(tx,{now});
    check(issuer?.type==='public' && issuer.asymmetricKeyType==='ed25519');
    this.issuer=issuer;
  }
  // No issuing or billing endpoint. Independently issued revisions can be
  // imported only for the corresponding immutable enrollment generation.
  async applyGrant(patient,packet,signature){
    check(typeof packet==='string' && Buffer.byteLength(packet)<=4096 &&
      typeof signature==='string' && /^[a-zA-Z0-9_-]{86}$/.test(signature));
    const sig=Buffer.from(signature,'base64url');
    check(sig.toString('base64url')===signature &&
      verify(null,Buffer.from('NovaRehab/entitlement/v1\n'+packet),this.issuer,sig));
    const g=JSON.parse(packet);
    check(g.patient===patient && plans.has(g.plan) &&
      Number.isSafeInteger(g.revision) && g.revision>0 &&
      Number.isSafeInteger(g.start) && g.start>=0 && g.start<=this.now() &&
      ((g.kind==='lifetime' && g.end===null) ||
       (g.kind==='term' && Number.isSafeInteger(g.end) && g.end>g.start)) &&
      Array.isArray(g.features) && g.features.every(f=>Object.values(permitted).flat().includes(f)));
    return this.tx(s=>{
      const p=this.patient(s,patient);
      check(g.generation===p.number && g.revision>(p.grant?.revision||0));
      p.grant={plan:g.plan,revision:g.revision,start:g.start,end:g.end,features:[...new Set(g.features)]};
      return {revision:g.revision};
    });
  }
  async menu(patient,principal,role,session){
    return this.tx(s=>{
      const p=this.patient(s,patient);
      this.role(p,principal,[role]);
      check(Object.hasOwn(permitted,role));
      if(role==='patient')this.device(p,session);
      const now=this.now(),g=p.grant;
      const active=g && g.start<=now && (g.end===null || now<g.end);
      const capabilities=permitted[role].filter(f=>basic.has(f) || (active && g.features.includes(f)));
      return {role,profile:patient,capabilities,plan:role==='contact'?'INVITED':active?g.plan:'CORE'};
    });
  }
  async authorize(patient,principal,role,session,capability){
    const view=await this.menu(patient,principal,role,session);
    check(view.capabilities.includes(capability));
    return {role,profile:patient,capability};
  }
  async profiles(principal){
    check(safeId(principal));
    return this.tx(s=>Object.entries(s.patients??{}).flatMap(([profile,p])=>
      p.roles[principal]?.length?[{profile,roles:[...p.roles[principal]]}]:[]));
  }
}
