// A trusted session directory resolves high-entropy device credentials. No
// password, invitation, license or role is accepted from a request body.
import {createHash} from 'node:crypto';
import {safeId} from './patient-devices.mjs';

const profileRoles=new Set(['patient','caregiver','therapist','contact']);
const staffRoles=new Set(['employee','administrator']);

export function sessionDirectory(readApproved,now=Date.now){
  return async token=>{
    if(typeof token!=='string'||token.length<32||token.length>256)return [];
    const key=createHash('sha256').update(token).digest('hex');
    // Server-maintained, strongly consistent lookup. Re-read on every action.
    const record=await readApproved(key);
    const time=now();
    if(!record || record.revoked!==false || !safeId(record.principal) ||
       !safeId(record.device) || !Number.isSafeInteger(record.expiresAt) ||
       record.expiresAt<=time || !Array.isArray(record.scopes))return [];
    const seen=new Set(),result=[];
    for(const grant of record.scopes){
      if(!safeId(grant?.key)||seen.has(grant.key))return [];
      seen.add(grant.key);
      const {key,role,profile,org,ward,localProfile}=grant;
      if(grant.approved!==true || (!profileRoles.has(role)&&!staffRoles.has(role)))continue;
      if(profileRoles.has(role)&&!safeId(profile))continue;
      if((staffRoles.has(role)||org!=null||ward!=null)&&(!safeId(org)||!safeId(ward)))continue;
      if(['caregiver','administrator'].includes(role)&&
        (!Number.isSafeInteger(record.adminUntil)||record.adminUntil<=time))continue;
      const label=typeof grant.label==='string'?grant.label.slice(0,80):key;
      const actor={principal:record.principal,device:record.device,key,label,role,profile,org,ward};
      if(safeId(localProfile))actor.localProfile=localProfile;
      if(role==='patient' && record.scopes.length===1 && record.legacySingle===true)actor.legacySingle=true;
      // PatientDevices hashes the opaque token again inside the scoped store.
      // Other roles receive no patient device credential.
      if(role==='patient')actor.session={id:record.device,token};
      result.push(actor);
    }
    return result;
  };
}
