import test from 'node:test';
import assert from 'node:assert/strict';
import E from '../app/src/main/assets/calls/play-engine.js';

test('a joint board counts only the tablet turns, with help separate',()=>{
 for(const kind of ['objects','shapes','routine','sorting']){
  const g=E.start(kind,2);
  for(let turn=0;turn<6;turn++){
   const player=g.turn;
   assert.equal(E.move(g,1-player,g.answer),false);
   assert.equal(E.move(g,player,g.answer),true);
  }
  assert.ok(g.done);
  assert.deepEqual(E.contribution(E.view(g,0),1),{attempts:3,correct:3,errors:0,help:1});
 }
});
test('a guided lesson excludes teacher prompts, counts retries and pauses',()=>{
 const g=E.start('lesson',2);
 for(let i=0;i<6;i++){
  assert.ok(E.move(g,1,E.legal(g)[0]));
  g.paused=true;assert.equal(E.move(g,0,g.answer),false);g.paused=false;
  if(i===0)assert.ok(E.move(g,0,E.legal(g).find(x=>x!==g.answer)));
  assert.ok(E.move(g,0,g.answer));
 }
 assert.ok(g.done);
 assert.deepEqual(E.contribution(E.view(g,0)),{attempts:7,correct:6,errors:1,help:1});
});
test('a memory match by the other player and a card trick are not personal hits',()=>{
 assert.deepEqual(E.contribution({kind:'memory',round:6,attempts:2,errors:1,score:[1,4]}),
  {attempts:2,correct:1,errors:1,help:0});
 for(const kind of ['durak','easy']){
  const game=E.start(kind,2);
  const own=game.turn===0;
  assert.ok(E.move(game,game.turn,E.legal(game)[0]));
  assert.equal(E.contribution(game).attempts,own?1:0);
  assert.equal(E.contribution(game).correct,0);
 }
});

test('choose the difficulty at acceptance, never reuse a stale role from invitation time',()=>{
  let authorized=true;
  const check=()=>authorized;
  for(const broken of [undefined,()=>1,()=>{throw new Error('closed')}])
    assert.equal(E.approvedLevel(3,broken),2);
  assert.equal(E.approvedLevel(3,check),3);
  assert.equal(E.approvedLevel(2,check),2);
  for(const by of [0,1]){
    authorized=true;
    const pending=E.session(11,'memory',by,3,check);
    authorized=false;
    assert.ok(pending.act(1-by,{id:11,rev:0,action:'accept'}));
    assert.equal(pending.state(0).game.level,2);
    authorized=true;
    const fresh=E.session(12,'memory',by,3,check);
    assert.ok(fresh.act(1-by,{id:12,rev:0,action:'accept'}));
    authorized=false;
    assert.equal(fresh.state(0).game.level,3);
  }
});
