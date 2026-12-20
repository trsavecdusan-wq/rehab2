// The adapter delivers only an opaque device target + wake/clear, never a
// patient identifier or content. Wake is a hint: the dashboard revalidates.
export function wardNotifications(desk,notify,durable=false){
  const lanes=new Map(),notified=new Map();
  async function refresh(org,ward){
    const {offers,prior}=await desk.run(org,ward,w=>{
      const active={};
      for(const c of Object.values(w.jobs))if(c.state==='waiting'){
        for(const target of c.ringing)active[target]=c.id+'/'+c.generation;
      }
      if(durable){
        w.delivery??={};
        for(const target of Object.keys(active))w.delivery[target]??=null;
      }
      return {offers:active,prior:durable?w.delivery:{}};
    });
    const prefix=org+'/'+ward+'/';
    const targets=new Set([...Object.keys(offers),...Object.keys(prior)]);
    for(const key of notified.keys())if(key.startsWith(prefix))targets.add(key.slice(prefix.length));
    const failed=[];
    await Promise.all([...targets].map(async target=>{
      const key=prefix+target,next=offers[target];
      if((durable?prior[target]:notified.get(key))===next)return;
      // Remember unacknowledged sends so even a lost reply gets a clear.
      notified.set(key,null);
      try{
        if(durable){
          await notify(target,next?'refresh':'clear',org,ward);
          await desk.run(org,ward,w=>{
            if(next)w.delivery[target]=next;else delete w.delivery[target];
          });
        }else await notify(target,next?'refresh':'clear');
        if(next)notified.set(key,next);else notified.delete(key);
      }catch{failed.push(target)}
    }));
    return {failed:failed.length};
  }
  function pulse(org,ward){
    const key=org+'/'+ward;
    const run=()=>refresh(org,ward);
    const task=(lanes.get(key)??Promise.resolve()).then(run,run);
    lanes.set(key,task);
    const clear=()=>{if(lanes.get(key)===task)lanes.delete(key)};
    task.then(clear,clear);
    return task;
  }
  // Start only on explicitly configured wards. The host owns the lifetime
  // and supplies a bounded notification transport and a metadata-only alarm.
  function watch(org,ward,alarm,{schedule=setInterval,cancel=clearInterval}={}){
    let stopped=false,running=false;
    const run=async()=>{
      if(stopped||running)return;
      running=true;
      try{
        if((await pulse(org,ward)).failed)alarm('DELIVERY_RETRY');
      }catch{alarm('QUEUE_UNAVAILABLE')}
      finally{running=false}
    };
    const timer=schedule(run,2000);
    timer?.unref?.();
    return ()=>{if(!stopped){stopped=true;cancel(timer)}};
  }
  return {pulse,watch};
}
