// Setup contract v1. A local, stateless planner for the setup adapter, not an
// HTTP endpoint. Never send assistance choices or the unsealed plan to a server.
import {supportedLanguages} from './localization.mjs';

function requireChoice(value){
  if(!value)throw new Error('INVALID_SETUP');
}

// Resolve the trusted generic home IDs at the caller. No labels, filenames,
// photos, PINs, profile data or active selections are copied from another user.
export function planNewProfile(choices,homeIds){
  const {display,speech,grid,style,assistance}=choices;
  requireChoice(supportedLanguages.includes(display) && supportedLanguages.includes(speech));
  requireChoice([3,4,5,6].includes(grid) && ['REALISTIC','ILLUSTRATED','ORIGINAL'].includes(style));
  requireChoice(['standard','guided','step-by-step'].includes(assistance));
  requireChoice(Array.isArray(homeIds) && homeIds.length===25 && new Set(homeIds).size===25 &&
    homeIds.every(id=>typeof id==='string' && /^[a-z][a-z0-9_]{0,63}$/.test(id)));
  return Object.freeze({schema:1,mode:'create-only',catalog:Object.freeze([...homeIds]),
    display,speech,grid,style,assistance});
}

export async function confirmNewProfile(plan,adapter){
  requireChoice(plan?.schema===1 && plan.mode==='create-only');
  const current=planNewProfile(plan,adapter.genericHomeIds());
  requireChoice(Array.isArray(plan.catalog) && plan.catalog.length===current.catalog.length &&
    current.catalog.every((id,i)=>plan.catalog[i]===id));
  // Trusted create-only transaction must check the bound admin session again
  // at commit and reject an existing ID. No credentials in the plan.
  return adapter.commitNew(current);
}

// A QR payload is the same HTTPS link as CallInvitationLink.create. Never
// visit arbitrary links. The existing claim operation enforces one use/TTL.
export async function acceptContactLink(source,raw,claim){
  requireChoice(['qr','link'].includes(source) && typeof raw==='string' && raw.length<=256);
  const m=/^https:\/\/novarehab-backend\.onrender\.com\/call(?:\?lang=([a-zA-Z0-9-]+))?#([a-f0-9]{64}\.[a-f0-9]{48})$/.exec(raw);
  requireChoice(m && m[0]===raw && (!m[1] || supportedLanguages.includes(m[1])));
  return claim(m[2]);
}
