// Verified grant + approved principal role -> available capabilities. This
// function grants no session and cannot activate a feature on its own.
const plans=new Set(['DEMO','BASIC','PRO','PROFESSIONAL']);
const permitted={
  patient:['communicate','emergency','ownData','call','learn','recommend'],
  contact:['call','sharedActivity'],
  caregiver:['manageProfile','devices','invite','review'],
  therapist:['lesson','progress']
};
const basic=new Set(['communicate','emergency','ownData','call','sharedActivity','devices','manageProfile','invite']);

export function recognized(plan,features){
  return plans.has(plan) && Array.isArray(features) &&
    features.every(f=>Object.values(permitted).flat().includes(f));
}
export function capabilitiesFor(role,g,now){
  if(!Object.hasOwn(permitted,role))throw new Error('NOT_AUTHORIZED');
  const active=g && g.start<=now && (g.end===null || now<g.end);
  const capabilities=permitted[role].filter(f=>basic.has(f) || (active && g.features.includes(f)));
  return {capabilities,plan:role==='contact'?'INVITED':active?g.plan:'CORE'};
}
