// Server-side only. Principals and verified device sessions are supplied by the
// authentication adapter, never deserialized from a client role or license flag.
import {verify} from 'node:crypto';
import {PatientDevices,safeId} from './patient-devices.mjs';

import {recognized,capabilitiesFor} from './feature-policy.mjs';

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
    check(g.patient===patient && recognized(g.plan,g.features) &&
      Number.isSafeInteger(g.revision) && g.revision>0 &&
      Number.isSafeInteger(g.start) && g.start>=0 && g.start<=this.now() &&
      ((g.kind==='lifetime' && g.end===null) ||
       (g.kind==='term' && Number.isSafeInteger(g.end) && g.end>g.start)));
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
      if(role==='patient')this.device(p,session);
      return {role,profile:patient,...capabilitiesFor(role,p.grant,this.now())};
    });
  }
  async authorize(patient,principal,role,session,capability){
    const view=await this.menu(patient,principal,role,session);
    check(view.capabilities.includes(capability));
    return {role,profile:patient,capability};
  }
  async devices(patient,principal){
    return this.tx(s=>{
      const p=this.patient(s,patient);this.role(p,principal,['caregiver']);
      return Object.entries(p.devices).filter(([,d])=>!d.revoked).map(([id,d])=>({id,name:d.name}));
    });
  }
  async profiles(principal){
    check(safeId(principal));
    return this.tx(s=>Object.entries(s.patients??{}).flatMap(([profile,p])=>
      p.roles[principal]?.length?[{profile,roles:[...p.roles[principal]]}]:[]));
  }
}
