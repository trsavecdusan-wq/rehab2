// Shared call: the patient's accepted call plus one linked ordinary call.
// The two-person call is unchanged. Only the handling tablet can add a contact.
export function callGroup({calls,fail,id,now}){
  const guests=key=>[...calls].filter(([,v])=>v.group===key);
  // The contacts exchange media directly. The link exists only while both calls
  // are accepted and is replaced when another guest joins.
  function link(key,v){
    const first=v.group||key,main=calls.get(first);
    const guest=guests(first).find(([,g])=>g.state==='accepted');
    if(v.state!=='accepted'||main?.state!=='accepted'||!guest)return null;
    if(main.mesh?.guest!==guest[0])main.mesh={guest:guest[0],id:id(),events:[],seq:0};
    return {mesh:main.mesh,side:v.group?'guest':'main'};
  }
  return {
    // Up to five signaling loops share one owner while a shared call is alive.
    limit:owner=>[...calls.values()].some(v=>v.owner===owner&&v.group)?540:180,
    orphan:v=>!!v.group&&calls.get(v.group)?.state!=='accepted',
    join(b,{device,owner,principal,contact,contacts}){
      if(b.join===undefined)return null;
      const main=device&&typeof b.join==='string'?calls.get(b.join):null;
      if(!main||main.owner!==owner||main.group||main.state!=='accepted'||main.handler!==principal||main.contact===contact)
        fail(403,'Shared call unavailable');
      if(guests(b.join).length)fail(409,'Shared call full');
      const policy=contacts[main.contact];
      if(!policy?.approved||policy.peerHash!==main.peerHash)fail(403,'Call permission changed');
      return main;
    },
    // Consent was given for a conversation between two people. It ends for the
    // rest of both calls as soon as a third person is invited.
    stopCapture(v){
      v.noCapture=true;
      if(!v.capture)return;
      v.capture.patient=false;v.capture.peer=false;v.capture.stopped=true;v.capture.rows=[];
      v.capture.epoch++;for(const job of v.capture.jobs.values())job.abort();v.capture.jobs.clear();
    },
    invite(key,v){
      const found=link(key,v);
      return found?{mesh:{id:found.mesh.id,offer:found.side==='main'}}:{};
    },
    signal(b,v,device){
      if(device)fail(403,'Contact link only');
      const found=link(b.id,v);
      if(!found||b.link!==found.mesh.id)return {state:'idle'};
      const {mesh,side}=found;
      if(b.op==='poll')return {id:mesh.id,state:'accepted',events:mesh.events.filter(e=>e.from!==side&&e.seq>Number(b.after||0))};
      if(b.op!=='signal'||!['offer','answer','ice','restart'].includes(b.kind)||
        JSON.stringify(b.payload??null).length>60000||mesh.events.length>=2000)fail(400,'Invalid signal');
      if((b.kind==='offer')!==(side==='main')&&!['ice','restart'].includes(b.kind))fail(403,'Wrong signaling role');
      mesh.events.push({seq:++mesh.seq,from:side,kind:b.kind,payload:b.payload});
      return {sent:true};
    },
    // The first call carries the tablet's screen. Its end closes the guest too.
    async finish(key,record,snapshot){
      const closing=guests(key);
      for(const [guest,v] of closing){
        const row=(record.history||[]).find(h=>h.id===guest);
        await snapshot(guest,v,{peerHash:v.peerHash},row,true);
        if(row){row.endedAt=now();row.outcome=v.state==='accepted'||row.outcome==='accepted'?'ended':'missed';}
      }
      return closing;
    }
  };
}
