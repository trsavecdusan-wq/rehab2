// Isolated single-owner service. Keep the key outside the DB and its backups.
// Only encrypted, versioned state reaches SQLite. SDP stays in the media adapter.
import {DatabaseSync} from 'node:sqlite';
import {createCipheriv,createDecipheriv,randomBytes} from 'node:crypto';

export function workspaceDb(path,key){
  if(!Buffer.isBuffer(key)||key.length!==32||!path)throw Error('Storage configuration required');
  const db=new DatabaseSync(path),secret=Buffer.from(key);
  let read,save,closed=false;
  function close(){if(!closed){closed=true;secret.fill(0);db.close()}}
  function decode(row){
    if(!row)return {};
    if(row.ver!==1)throw Error('Unsupported database');
    const data=Buffer.from(row.packet);
    const d=createDecipheriv('aes-256-gcm',secret,data.subarray(0,12));
    d.setAAD(Buffer.from('novarehab/workspace/v1'));
    d.setAuthTag(data.subarray(12,28));
    return JSON.parse(Buffer.concat([d.update(data.subarray(28)),d.final()]).toString());
  }
  async function tx(fn){
    if(closed)throw Error('Storage closed');
    db.exec('BEGIN IMMEDIATE');
    try{
      const row=read.get(),state=decode(row),before=JSON.stringify(state);
      const value=fn(state);
      if(value?.then)throw Error('Synchronous transaction required');
      const result=structuredClone(value),json=JSON.stringify(state);
      if(!row||before!==json){
        if(Buffer.byteLength(json)>32*1024*1024)throw Error('Storage limit');
        const iv=randomBytes(12),c=createCipheriv('aes-256-gcm',secret,iv);
        c.setAAD(Buffer.from('novarehab/workspace/v1'));
        const packet=Buffer.concat([c.update(json),c.final()]);
        save.run(Buffer.concat([iv,c.getAuthTag(),packet]));
      }
      db.exec('COMMIT');
      return result;
    }catch(error){db.exec('ROLLBACK');throw error}
  }
  try{
    db.exec('PRAGMA busy_timeout=3000; PRAGMA synchronous=FULL; CREATE TABLE IF NOT EXISTS workspace_v1 (id INTEGER PRIMARY KEY CHECK(id=1),ver INTEGER NOT NULL,packet BLOB NOT NULL)');
    read=db.prepare('SELECT ver,packet FROM workspace_v1 WHERE id=1');
    save=db.prepare('INSERT OR REPLACE INTO workspace_v1 VALUES (1,1,?)');
    decode(read.get());
    return {tx,close};
  }catch{close();throw Error('Cannot open workspace')}
}
