// Shared call: the patient's accepted call plus one linked ordinary call.
// The two-person call is unchanged. Only the handling tablet can add a contact.
export function callGroup({calls,fail,id,now}){
  const busy=new Map();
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
  const capture=()=>({patient:false,peer:false,epoch:0,rows:[],seq:0,jobs:new Map(),count:0,lastReview:-Infinity,lastAudio:{}});
  // Any change starts a new epoch, so a late recording cannot enter it.
  function set(c,patient,peer){
    if(c.patient===patient&&c.peer===peer)return;
    c.patient=patient;c.peer=peer;c.epoch++;
    for(const job of c.jobs.values())job.abort();c.jobs.clear();
  }
  return {
    // Up to five signaling loops share one owner while a shared call is alive.
    // The same minute still holds their requests after the guest has left.
    limit(owner){
      if([...calls.values()].some(v=>v.owner===owner&&v.group))busy.set(owner,now()+60000);
      if((busy.get(owner)||0)>now())return 540;
      busy.delete(owner);return 180;
    },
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
    // Consent for two people never covers a third. Capture pauses while a guest is
    // invited and resumes only when all three have agreed to this exact link.
    pause(main,guest){
      const c=main.capture??=capture();
      main.pair={patient:c.patient,peer:c.peer};main.shared=null;
      c.held=c.held||(c.patient&&c.peer);
      set(c,false,false);
      guest.capture=capture();
    },
    capture,
    // Returns null for an ordinary two-person call.
    consent(b,v,role){
      const first=v.group||b.id,main=calls.get(first);
      if(!v.group&&!guests(first).length)return null;
      const side=role==='patient'?'patient':v.group?'guest':'peer';
      const both=[main,...guests(first).map(([,g])=>g)];
      if(b.stopForCall===true){
        for(const x of both){x.capture??=capture();set(x.capture,false,false);x.capture.stopped=true;x.capture.held=false;x.capture.rows=[];}
        main.shared=null;
      }else if(b.enabled!==true){
        // Withdrawal also removes the words already collected, as in every call.
        if(side!=='guest')main.pair[side]=false;
        if(main.shared)main.shared[side]=false;
        main.capture.rows=[];main.capture.held=false;
      }else{
        if(side!=='guest'&&b.shared===undefined)main.pair[side]=true;
        const now=link(b.id,v)?.mesh.id;
        if(now&&b.shared===now){
          if(main.shared?.id!==now)main.shared={id:now,patient:false,peer:false,guest:false};
          main.shared[side]=true;if(side!=='guest')main.pair[side]=true;
        }
      }
      const a=main.shared||{};
      if(!main.capture.stopped){
        set(main.capture,!!a.patient,!!(a.peer&&a.guest));
        for(const [,g] of guests(first))set(g.capture,!!(a.patient&&a.peer),!!a.guest);
      }
      return {patient:v.capture.patient,peer:v.capture.peer};
    },
    // The first call holds one common transcript, with the third person marked.
    sink:(key,v)=>v.group?{key:v.group,call:calls.get(v.group),speaker:{speaker:'guest'}}:{key,call:v,speaker:{}},
    // After the guest leaves, the original pair's own choices apply again.
    released(v){
      const main=v?.group&&calls.get(v.group);
      if(!main)return;
      main.shared=null;
      if(main.capture&&!main.capture.stopped)set(main.capture,!!main.pair?.patient,!!main.pair?.peer);
    },
    invite(key,v,device){
      const found=link(key,v);
      return !found?{}:device?{shared:found.mesh.id}:{mesh:{id:found.mesh.id,offer:found.side==='main'}};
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
