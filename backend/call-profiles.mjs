// Trusted operator configuration only. No client can register itself with another owner.
// First member keeps the original Firestore record and the peer's original credential.
// Only explicitly paired local contact IDs are translated. No matching by display name.
const bad=()=>{throw new Error('Invalid call profile configuration')};
const deny=()=>{throw Object.assign(new Error('Profile not authorized'),{status:403})};
const id=x=>typeof x==='string' && /^[a-zA-Z0-9-]{1,100}$/.test(x);
export function callProfiles(groups){
  if(!Array.isArray(groups))bad();
  const members=new Map(),roots=new Map();
  // Optional per-secondary allowlist: local suffix -> primary suffix. A group
  // with independent address books must not expose unrelated grants.
  const mappings=new Map();
  const suffix=x=>typeof x==='string' && /^[a-zA-Z0-9_-]+$/.test(x);
  function localKey(member,root,key){
    const prefix=root.profile+'_';
    if(typeof key!=='string'||!key.startsWith(prefix))return null;
    const remote=key.slice(prefix.length), map=mappings.get(member);
    const local=map?map.reverse.get(remote):remote;
    return local ? member.profile+'_'+local : null;
  }
  for(const group of groups){
    if(!Array.isArray(group)||group.length<2||group.length>12)bad();
    const [root]=group;
    for(const member of group){
      if(!member||typeof member.owner!=='string'||!/^[a-f0-9]{64}$/.test(member.owner)||!id(member.profile)||members.has(member.owner))bad();
      if(Object.hasOwn(member,'contacts')){
        const links=member.contacts;
        if(member===root||!links||typeof links!=='object'||Array.isArray(links))bad();
        const forward=new Map(Object.entries(links)),reverse=new Map();
        if(!forward.size||forward.size>50)bad();
        for(const [local,remote] of forward){
          if(!suffix(local)||!suffix(remote)||reverse.has(remote)||
             local.length+member.profile.length>=160||remote.length+root.profile.length>=160)bad();
          reverse.set(remote,local);
        }
        mappings.set(member,{forward,reverse});
      }
      members.set(member.owner,{root,group,member});
    }
    roots.set(root.owner,group);
  }
  return {
    route(device,principal,body,action){
      const binding=device&&members.get(principal);
      if(!binding)return {owner:principal,body,local:k=>k};
      const {root,member}=binding;
      const localPrefix=member.profile+'_',prefix=root.profile+'_';
      if(body.profile!==member.profile)deny();
      if(body.contact!==undefined && (typeof body.contact!=='string'||!body.contact.startsWith(localPrefix)))deny();
      let contact;
      if(body.contact!==undefined){
        const local=body.contact.slice(localPrefix.length);
        const remote=mappings.has(member)?mappings.get(member).forward.get(local):local;
        if(!remote)deny();
        contact=prefix+remote;
      }
      const secondary=member!==root;
      if(secondary&&['invite','approve','revoke','testReview'].includes(action))deny();
      return {owner:root.owner,secondary,prefix,body:{...body,contact,profile:root.profile},
        visible:key=>localKey(member,root,key)!==null,
        local:key=>localKey(member,root,key)??deny()};
    },
    targets(owner,contact,entry,except){
      const group=roots.get(owner);
      if(!group)return entry.patientPush?[entry.patientPush]:[];
      if(!contact.startsWith(group[0].profile+'_'))return [];
      const tokens=group.map(m=>entry.patientDevices?.[m.owner] || (m===group[0]?entry.patientPush:null));
      const skip=except&&tokens[group.findIndex(m=>m.owner===except)];
      // Each Android address book uses its own profile prefix, including on the lock screen.
      const recipients=new Map();
      tokens.forEach((token,i)=>{
        const local=localKey(group[i],group[0],contact);
        if(local&&token&&token!==skip&&!recipients.has(token))recipients.set(token,{token,contact:local});
      });
      return [...recipients.values()];
    },
    grouped:owner=>roots.has(owner)
  };
}
