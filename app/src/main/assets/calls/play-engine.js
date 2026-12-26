'use strict';
// Integer actions only. The tablet is authoritative; never send a deck, face-down
// memory tile or another player's hand to the other endpoint.
const PlayEngine = (() => {
 const kinds = ['durak','easy','memory','objects','sorting','shapes','routine','puzzle','lesson'];
 const symbols = ['🍎','🍌','🍓','🥕','🍅','🥦','🚗','🚲','🚌','🐈','🐕','🐘'];
 // Same object-learning permission, with a second page of everyday objects.
 const lessonPages=[symbols,['🥄','🥛','🍞','🧀','🥚','🍐','🧦','👟','👕','🧤','🪥','🧼']];
 const lessonOptions=page=>lessonPages[page].map((s,i)=>[page*12+i,s]);
 const shapes = ['🟢','🔵','🟥','🟨','🔺','🔶'];
 const routines = [['🪥','🦷'],['🛏️','🌙'],['🥄','🍲'],['🧤','🖐️'],['☔','🌧️'],['🧼','🚿']];
 const faces = ['6','7','8','9','10','J','Q','K','A'];
 const suit = c => Math.floor(c / 9);
 const card = c => faces[c % 9] + '♣♦♥♠'[suit(c)];
 const cards = g => g.kind==='durak'||g.kind==='easy';
 // Cards stay a game for two. Every other game can pass the turn around three seats:
 // 0 is the patient, 1 the first contact, 2 the guest.
 const next=(g,p)=>g.players===3?(p+1)%3:1-p;
 function shuffle(a) {
  for(let i=a.length-1;i>0;i--) {const j=Math.floor(Math.random()*(i+1));[a[i],a[j]]=[a[j],a[i]];}
  return a;
 }
 function question(g) {
  const size=g.kind==='objects'?12:g.kind==='sorting'?4:6;
  const set=shuffle(Array.from({length:size},(_,i)=>i)).slice(0,g.level);
  g.answer=set[0];
  const pic=i=>g.kind==='sorting'?symbols[i*3+1]:g.kind==='routine'?routines[i][1]:g.kind==='shapes'?shapes[i]:symbols[i];
  g.prompt=g.kind==='sorting'?symbols[set[0]*3]:g.kind==='routine'?routines[set[0]][0]:pic(set[0]);
  g.options=shuffle(set).map(i=>[i,pic(i)]);
 }
 function start(kind,level=2,players=2) {
  if(!kinds.includes(kind))throw Error('game');
  const g={kind,level:level===3?3:2,turn:0,round:0,done:false};
  if(players===3&&!cards(g))g.players=3;
  if(cards(g)){
   const deck=shuffle(Array.from({length:36},(_,i)=>i));
   g.hands=[deck.splice(0,6),deck.splice(0,6)];g.deck=deck;g.trump=deck[deck.length-1];
   const low=h=>Math.min(99,...h.filter(c=>suit(c)===suit(g.trump)));
   g.attack=g.turn=low(g.hands[1])<low(g.hands[0])?1:0;
   g.board=[];g.limit=kind==='easy'?1:6;g.taking=false;
  }else if(kind==='lesson'){
   g.turn=1;g.prompt='';g.page=0;g.options=lessonOptions(0);
   g.helped=false;g.assisted=0;g.errors=0;g.paused=false;
  }else if(kind==='memory'){
   const pairs=shuffle(symbols.slice()).slice(0,level*2);
   g.tiles=shuffle(pairs.concat(pairs));g.open=[];g.found=[];g.score=g.players===3?[0,0,0]:[0,0];g.attempts=0;
  }else if(kind==='puzzle'){
   // The simple puzzle needs two disjoint swaps. Advanced needs five.
   const order=shuffle([0,1,2,3,4,5]);g.tiles=[0,1,2,3,4,5];
   const swap=(i,j)=>{[g.tiles[i],g.tiles[j]]=[g.tiles[j],g.tiles[i]];};
   if(g.level===3){for(let i=1;i<6;i++)swap(order[0],order[i]);}
   else{swap(order[0],order[1]);swap(order[2],order[3]);}
   g.attempts=0;
   g.open=[];
  }else question(g);
  return g;
 }
 function legal(g){
  if(g.done||g.paused)return [];
  if(!cards(g)){
   if(g.options)return g.options.map(x=>x[0]);
   return g.tiles.map((_,i)=>i).filter(i=>g.kind==='memory'?!g.found.includes(i)&&(g.open.length===2||!g.open.includes(i)):g.tiles[i]!==i);
  }
  const h=g.hands[g.turn], b=g.board;
  if(g.turn===g.attack){
   if(!b.length)return h.slice();
   const ranks=b.map(c=>c%9);
   return [-1,...(b.length<2*g.limit?h.filter(c=>ranks.includes(c%9)):[])];
  }
  const c=b[b.length-1];
  return [-2,...h.filter(x=>suit(x)===suit(c)?x>c:suit(x)===suit(g.trump))];
 }
 function finishTrick(g){
  const a=g.attack,d=1-a;
  if(g.taking)g.hands[d].push(...g.board);
  for(const p of [a,d])while(g.deck.length&&g.hands[p].length<6)g.hands[p].push(g.deck.shift());
  if(!g.taking)g.attack=d;
  g.turn=g.attack;g.taking=false;g.board=[];g.round++;
  g.limit=Math.min(g.kind==='easy'?1:6,g.hands[1-g.attack].length);
  g.done=g.hands.some(h=>!h.length);
 }
 function move(g,p,x){
  if(g.paused||p!==g.turn||!Number.isInteger(x)||!legal(g).includes(x))return false;
  if(p===0&&g.kind!=='memory'&&g.kind!=='puzzle')g.attempts=(g.attempts||0)+1;
  if(cards(g)){
   if(x===-1)finishTrick(g);
   else if(x===-2){g.taking=true;g.turn=g.attack;}
   else {
    g.hands[p].splice(g.hands[p].indexOf(x),1);g.board.push(x);
    if(!g.taking)g.turn=1-p;
   }
   if(!g.done&&g.turn===g.attack&&(g.board.length>=g.limit*2||!g.hands[g.attack].length))finishTrick(g);
  }else if(g.kind==='lesson'){
   if(p!==0){
    g.teacher=p;g.answer=x;g.prompt=lessonPages[g.page][x%12];g.correct=null;g.turn=0;g.helped=false;
    const others=shuffle(lessonOptions(g.page).map(([id])=>id).filter(i=>i!==x)).slice(0,g.level-1);
    g.options=shuffle([x,...others]).map(i=>[i,lessonPages[g.page][i%12]]);
   }else if(x!==g.answer){
    g.correct=false;g.helped=true;g.errors++;
   }else{
    if(g.helped)g.assisted++;
    g.correct=true;g.round++;g.turn=g.players===3?3-g.teacher:1;g.done=g.round===6;
    g.options=g.done?[]:lessonOptions(g.page);
   }
  }else if(g.kind==='memory'){
   if(g.open.length===2)g.open=[];
   g.open.push(x);
   if(g.open.length===2){
    g.round++;
    if(p===0)g.attempts++;
    if(g.tiles[g.open[0]]===g.tiles[x]){g.found.push(...g.open);g.open=[];g.score[p]++;}
    else {if(p===0)g.errors=(g.errors||0)+1;g.turn=next(g,p);}
   }
   g.done=g.found.length===g.tiles.length;
  }else if(g.kind==='puzzle'){
   if(!g.open.length)g.open=[x];
   else {const i=g.open.pop();if(i!==x){
    if(p===0){g.attempts=(g.attempts||0)+1;if(g.tiles[i]!==x&&g.tiles[x]!==i)g.errors=(g.errors||0)+1;}
    [g.tiles[x],g.tiles[i]]=[g.tiles[i],g.tiles[x]];g.turn=next(g,p);g.round++;}}
   g.done=g.tiles.every((v,i)=>v===i);
  }else{
   g.correct=g.answer===x;
   if(!g.correct&&p===0)g.errors=(g.errors||0)+1;
   if(g.correct){g.round++;g.turn=next(g,p);g.done=g.round===6;if(!g.done)question(g);}
  }
  return true;
 }
 function view(g,p){
  const {hands,deck,answer,...v}=g;
  if(hands)Object.assign(v,{hand:hands[p],other:hands[1-p].length,stock:deck.length});
  if(g.kind==='memory')v.tiles=g.tiles.map((x,i)=>g.open.includes(i)||g.found.includes(i)?x:null);
  v.moves=g.turn===p?legal(g):[];
  if(p===2){
   // Every phone sees itself as seat 1, so an older phone needs no new rules.
   const seat=x=>x===2?1:x===1?2:x;
   v.turn=seat(g.turn);if('pausedBy' in g)v.pausedBy=seat(g.pausedBy);if('teacher' in g)v.teacher=seat(g.teacher);
   if(g.score)v.score=[g.score[0],g.score[2],g.score[1]];
  }
  return JSON.parse(JSON.stringify(v));
 }
 function bot(g){
  const moves=legal(g);
  if(!cards(g))return g.answer??moves[0];
  const cost=x=>x%9+(suit(x)===suit(g.trump)?10:0);
  const choices=moves.filter(c=>c>=0).sort((a,b)=>cost(a)-cost(b));
  if(!choices.length)return moves[0];
  if(g.level===3&&moves.includes(-1)&&g.deck.length&&cost(choices[0])>=10)return -1;
  return g.level===3?choices[0]:choices[Math.floor(Math.random()*choices.length)];
 }
 // Full views are inexpensive; an old action cannot apply to a new turn or a new game.
 function approvedLevel(level,isCurrent){
  if(level!==3)return 2;
  try{return isCurrent()===true?3:2;}catch{return 2;}
 }
 function session(id,kind,inviter,level,isCurrent,seats=()=>2){
  let g=null,rev=0,ended=false,left=false;
  const three=()=>!left&&!cards({kind})&&(g?g.players===3:seats()===3);
  return {
   state:p=>p===2&&!three()?null:({id,kind,inviter:inviter?1:0,rev,ended,game:g?view(g,p):null}),
   // The guest hung up or left the game. The other two continue where they were.
   leave(){
    if(!three())return false;
    left=true;
    if(g){delete g.players;if(g.score)g.score.pop();if(g.turn===2)g.turn=g.kind==='lesson'?1:0;if(g.pausedBy===2){g.paused=false;delete g.pausedBy;}}
    else if(inviter===2)ended=true;
    rev++;return true;
   },
   act(p,m){
    if(ended||m.id!==id||m.rev!==rev||![0,1,2].includes(p)||p===2&&!three())return false;
    if(m.action==='exit'&&p===2&&(g||inviter!==2))return this.leave();
    if(m.action==='exit')ended=true;
    else if(!g&&m.action==='accept'&&(inviter===0?p!==0:p===0))g=start(kind,isCurrent===undefined?level:approvedLevel(level,isCurrent),three()?3:2);
    else if(g?.kind==='lesson'&&!g.done&&!g.paused&&m.action==='page'&&g.turn===p&&p!==0){
     g.page=1-g.page;g.prompt='';g.options=lessonOptions(g.page);
    }
    else if(g?.kind==='lesson'&&!g.done&&m.action==='pause'&&(!g.paused||g.pausedBy===p)){
     g.paused=!g.paused;g.pausedBy=p;
    }
    else if(g?.kind==='lesson'&&!g.done&&!g.paused&&g.turn===0&&m.action==='help'&&!g.helped)g.helped=true;
    else if(!g||m.action!=='move'||!move(g,p,m.x))return false;
    rev++;return true;
   }
  };
 }
 // Only patient-side activity can guide the next game. A partner's turns
 // and the total round count are never a patient's correct answers.
 function contribution(g,hints=0){
  const attempts=g?.attempts||0,errors=g?.errors||0;
  const correct=!g||cards(g)?0:g.kind==='memory'?(g.score?.[0]||0):Math.max(0,attempts-errors);
  return {attempts,correct,errors,help:(g?.assisted||0)+(g?.tips||0)+hints};
 }
 return {start,move,legal,view,bot,approvedLevel,session,kinds,card,cards,contribution};
})();
if(typeof module!=='undefined')module.exports=PlayEngine;
