const test=require('node:test');
const assert=require('node:assert/strict');
const E=require('../../app/src/main/assets/calls/play-engine.js');
for(const kind of E.kinds)test(kind+' invitation, turn and replay',()=>{
 for(const inviter of [0,1]){
  const room=E.session(12,kind,inviter,2);
  const act=(p,action,rev,x,id=12)=>room.act(p,{id,action,rev,x});
  assert.equal(act(inviter,'accept',0),false);
  assert.equal(act(1-inviter,'accept',0),true);
  assert.equal(act(1-inviter,'accept',0),false);
  const turn=room.state(0).game.turn;
  const g=room.state(turn).game;
  assert.equal(room.state(1-turn).game.moves.length,0);
  assert.equal(act(1-turn,'move',1,g.moves[0]),false);
  assert.equal(act(turn,'move',1,g.moves[0],11),false);
  assert.equal(act(turn,'move',1,g.moves[0]),true);
  assert.equal(act(turn,'move',1,g.moves[0]),false);
  assert.equal(room.state(0).rev,room.state(1).rev);
  assert.equal(act(1,'exit',2),true);
  assert.equal(act(0,'move',3,0),false);
 }
});
test('reject and no automatic acceptance',()=>{
 const r=E.session(1,'memory',0);
 assert.equal(r.state(0).game,null);
 assert.ok(r.act(1,{id:1,rev:0,action:'exit'}));
 assert.ok(!r.act(1,{id:1,rev:1,action:'accept'}));
});
test('hidden information stays on tablet',()=>{
 const g=E.view(E.start('durak'),1);
 assert.equal(g.hand.length,6);assert.ok(!g.hands&&!g.deck);
 assert.ok(E.view(E.start('memory'),1).tiles.every(v=>v===null));
 assert.ok(!('answer' in E.view(E.start('sorting'),1)));
});
test('take, throw in, refill and defend with trump',()=>{
 const g={kind:'durak',hands:[[1,10,20],[3,6,12]],turn:0,attack:0,board:[],deck:[24,25,26,27],limit:3,trump:27};
 assert.ok(E.move(g,0,1));assert.ok(!E.move(g,1,12));assert.ok(E.move(g,1,-2));
 assert.ok(E.move(g,0,10));assert.ok(!E.move(g,0,20));assert.ok(E.move(g,0,-1));
 assert.equal(g.turn,0);assert.equal(g.hands[1].length,5);
 assert.ok(E.move(g,0,27));assert.deepEqual(E.legal(g),[-2]);
});
test('200 seeded card games preserve deck and restart from JSON',()=>{
 let seed=12345678;
 const old=Math.random;
 Math.random=()=>((seed=(1664525*seed+1013904223)>>>0)/4294967296);
 try{
  for(let i=0;i<200;i++){
   let g=E.start(i%2?'easy':'durak',i%3?2:3);
   for(let j=0;!g.done&&j<3000;j++){
    if(j===15)g=JSON.parse(JSON.stringify(g));
    const cards=g.hands.flat().concat(g.board,g.deck);
    assert.equal(cards.length,new Set(cards).size);
    assert.ok(E.move(g,g.turn,E.bot(g)));
    assert.ok(g.board.length<=12);
   }
   assert.ok(g.done);
  }
 }finally{Math.random=old;}
});

test('lesson is guided, pause cannot be overridden, retry never answers for patient',()=>{
 const r=E.session(8,'lesson',1,3);
 const step=(p,action,x)=>r.act(p,{id:8,rev:r.state(0).rev,action,x});
 assert.ok(step(0,'accept'));
 for(let i=0;i<6;i++){
  assert.ok(step(1,'move',i));
  assert.equal(step(1,'move',i),false);
  assert.ok(step(0,'pause'));
  assert.equal(step(1,'pause'),false);
  assert.equal(step(0,'move',i),false);
  assert.ok(step(0,'pause'));
  const opts=r.state(0).game.moves;
  assert.equal(opts.length,3);
  assert.ok(step(0,'move',opts.find(x=>x!==i)));
  assert.equal(r.state(0).game.round,i);
  assert.ok(step(0,'move',i));
 }
 const g=r.state(0).game;
 assert.equal(g.done,true);assert.equal(g.assisted,6);assert.equal(g.errors,6);
});

test('only the guide can change pages while choosing a prompt',()=>{
 const r=E.session(91,'lesson',0,2);
 const step=(p,action,x)=>r.act(p,{id:91,rev:r.state(0).rev,action,x});
 assert.ok(step(1,'accept'));
 assert.equal(step(0,'page'),false);
 assert.ok(step(1,'page'));
 assert.deepEqual(r.state(1).game.moves,Array.from({length:12},(_,i)=>12+i));
 assert.equal(step(1,'move',0),false);
 assert.ok(step(1,'move',22));
 assert.equal(step(1,'page'),false);
 assert.equal(r.state(0).game.prompt,'🪥');
 assert.ok(step(0,'move',22));
 assert.ok(step(1,'page'));
 assert.equal(r.state(1).game.moves[0],0);
});
test('puzzle levels require two or five swaps and only count patient attempts',()=>{
 for(const level of [2,3]){
  const g=E.start('puzzle',level);
  let count=0;
  while(!g.done&&count<7){
   const p=g.turn,i=E.legal(g)[0],j=g.tiles.indexOf(i);
   assert.ok(E.move(g,p,i));assert.ok(E.move(g,p,j));count++;
  }
  assert.equal(count,level===3?5:2);assert.equal(g.attempts,Math.ceil(count/2));
  assert.equal(g.errors||0,0);
 }
});

test('memory counts patient attempts independently of a partner finishing the board',()=>{
 const g=E.start('memory',2);
 g.tiles=['a','a','b','b','c','c','d','d'];
 assert.equal(E.move(g,0,0),true);
 assert.equal(g.attempts,0);
 assert.equal(E.move(g,0,2),true);
 for(let i=0;i<8;i++)assert.equal(E.move(g,1,i),true);
 const v=E.view(g,0);
 assert.ok(v.done);
 assert.equal(v.attempts,1);
 assert.equal(v.errors,1);
 assert.deepEqual(v.score,[0,4]);
 assert.equal(v.round,5);
});
const seats=[0,1,2];
for(const kind of E.kinds.filter(k=>!E.cards({kind:k})))test(kind+' passes the turn around three people and survives the guest leaving',()=>{
 for(const inviter of seats){
  const room=E.session(5,kind,inviter,2,undefined,()=>3);
  const act=(p,action,x)=>room.act(p,{id:5,rev:room.state(0).rev,action,x});
  // Only the invited side starts it: the patient for a contact, any contact for the patient.
  assert.equal(act(inviter,'accept'),false);if(inviter)assert.equal(act(3-inviter,'accept'),false);
  assert.equal(act(inviter?0:2,'accept'),true);
  const seen=new Set();
  for(let i=0;i<60&&!room.state(0).game.done;i++){
   // Seat 2 is shown to itself as seat 1.
   const views=seats.map(p=>room.state(p).game),mine=[views[0].turn===0,views[1].turn===1,views[2].turn===1];
   assert.equal(mine.filter(Boolean).length,1);const p=mine.indexOf(true);seen.add(p);
   for(const q of seats)if(q!==p){assert.equal(views[q].moves.length,0);assert.equal(act(q,'move',views[p].moves[0]),false);}
   const m=views[p].moves;act(p,'move',m[Math.floor(Math.random()*m.length)]);
  }
  // A short puzzle can be solved before the third turn.
  assert.ok(seen.size===3||kind==='puzzle'&&seen.size>=1,kind);
 }
 const room=E.session(5,kind,0,2,undefined,()=>3);const act=(p,action,x)=>room.act(p,{id:5,rev:room.state(0).rev,action,x});
 act(1,'accept');assert.ok(room.state(2).game);assert.ok(act(2,'exit'));
 assert.equal(room.state(2),null);assert.equal(room.state(0).ended,false);assert.equal(act(2,'move',0),false);
 for(let i=0;i<20&&!room.state(0).game.done;i++){const p=room.state(0).game.turn;assert.ok(p<2);act(p,'move',room.state(p).game.moves[0]);}
});
test('shared learning alternates the two contacts as teachers',()=>{
 const room=E.session(5,'lesson',1,2,undefined,()=>3);const act=(p,action,x)=>room.act(p,{id:5,rev:room.state(0).rev,action,x});
 act(0,'accept');const teachers=[];
 while(!room.state(0).game.done){
  const p=room.state(1).game.turn===1?1:2;teachers.push(p);assert.ok(act(p,'move',room.state(p).game.moves[0]));
  const g=room.state(0).game;assert.equal(g.turn,0);assert.ok(act(0,'move',g.options.find(o=>o[1]===g.prompt)[0]));
 }
 assert.deepEqual(teachers,[1,2,1,2,1,2]);
});
test('cards stay a game for two and hide everything from the guest',()=>{
 const room=E.session(5,'durak',0,2,undefined,()=>3);
 room.act(1,{id:5,rev:0,action:'accept'});assert.equal(room.state(2),null);assert.equal(room.act(2,{id:5,rev:1,action:'exit'}),false);assert.equal(room.leave(),false);
});
test('the other side accepts whether the patient, a contact or the guest starts',()=>{
 for(const inviter of [0,1,2]){
  const room=E.session(9,'shapes',inviter,2,undefined,()=>3);
  for(const p of [0,1,2])assert.equal(room.state(p).inviter,inviter?1:0);
  assert.equal(room.act(inviter?0:1,{id:9,rev:0,action:'accept'}),true);
 }
});
