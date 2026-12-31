// A legacy admin client only has "invite". A group must never turn it into
// replacement of a live relationship. One server grant authorizes one new
// device, even after restart. Never accept scope or grant IDs from the client.
function phoneEnrollments(configuration,grouped){
  const scopes=new Map();
  const invalid=()=>{throw new Error('Invalid phone enrollment policy')};
  try{
    const rows=typeof configuration==='string'?JSON.parse(configuration):configuration;
    if(!Array.isArray(rows))invalid();
    for(const row of rows){
      const {owner,contact,relationship,grant,from,until}=row;
      if(![owner,relationship,grant].every(v=>typeof v==='string'&&/^[a-f0-9]{64}$/.test(v))||
        typeof contact!=='string'||!/^[A-Za-z0-9_-]{1,160}$/.test(contact)||
        !Number.isSafeInteger(from)||!Number.isSafeInteger(until)||from<=0||until<=from||
        until-from>48*3600000||scopes.has(owner+':'+contact)||!grouped(owner))invalid();
      scopes.set(owner+':'+contact,{relationship,grant,from,until});
    }
  }catch{invalid()}
  return (owner,key,c,at)=>{
    const row=scopes.get(owner+':'+key);
    if(!row||row.relationship!==c.peerHash||at<row.from||at>=row.until||
       c.consumedGrants?.includes(row.grant))return null;
    return row;
  };
}

export function contactPhones({enrollments,profiles,fail,now,id,hash,save,ttl}){
  // The original pairing hash remains the relationship identity for history and reports.
  // Separate login credentials do not select a tablet or create another relationship.
  function authorizedPeer(c,credential){
    return (c.peerHash===credential && !c.primaryDisabled) ||
      !!c.extraDevices?.some(d=>d.credential===credential);
  }
  function peerTargets(c,exclude){
    const all=[...(c.primaryDisabled?[]:[{credential:c.peerHash,push:c.peerPush}]),...(c.extraDevices||[])];
    const skip=exclude && all.find(d=>d.credential===exclude)?.push;
    return [...new Set(all.filter(d=>d.credential!==exclude&&d.push&&d.push!==skip).map(d=>d.push))];
  }
  function deviceName(value){
    if(typeof value!=='string'||!value.trim()||value.length>80||/[\x00-\x1f\x7f]/.test(value))fail(400,'Invalid device label');
    return value.trim();
  }
  const enrollment=phoneEnrollments(enrollments,owner=>profiles.grouped(owner));
  async function addInvitation(owner,r,c,name,approval){
    const at=now();
    if(c.inviteHash && c.inviteExpires>at)fail(409,'Invitation already pending');
    const code=owner+'.'+id();
    const seconds=Math.min(ttl,approval?Math.floor((approval.until-at)/1000):Infinity);
    if(seconds<1)fail(403,'Expired approval');
    c.additionalInvite={relationship:c.peerHash,name,...(approval?{grant:approval.grant}:{issuedByPrimary:true})};
    c.inviteHash=hash(code);c.inviteExpires=at+seconds*1000;
    delete c.inviteApproved;
    await save(owner,r);
    return {invite:code,expiresIn:seconds,localizedPages:1};
  }
  return {authorizedPeer,peerTargets,deviceName,enrollment,addInvitation};
}
