import assert from 'node:assert/strict'
import {pbkdf2Sync,createHash,randomBytes,randomUUID} from 'node:crypto'
import {DatabaseSync} from 'node:sqlite'
import {readFileSync} from 'node:fs'
import worker,{report,runScheduled} from './worker.mjs'
const live=process.argv.includes('--live')
const url='https://postlain-finance.postlain-music.workers.dev'
const sqlite=new DatabaseSync(':memory:')
sqlite.exec(readFileSync(new URL('./schema.sql',import.meta.url),'utf8'))
sqlite.exec(readFileSync(new URL('./accounts.sql',import.meta.url),'utf8'))
sqlite.exec(readFileSync(new URL('./migrations/002_v2.sql',import.meta.url),'utf8'))
const DB={
  prepare(sql){
    const stmt=sqlite.prepare(sql)
    function bind(...values){
      return {first:()=>stmt.get(...values),all:()=>({results:stmt.all(...values)}),
        run:()=>({meta:stmt.run(...values)})}
    }
    return {...bind(),bind}
  },
  async batch(stmts){
    const out=[]
    sqlite.exec('BEGIN')
    try {
      for(const s of stmts) out.push(s.run())
      sqlite.exec('COMMIT')
    } catch(e){
      sqlite.exec('ROLLBACK')
      throw e
    }
    return out
  }
}
const key=()=>randomBytes(32).toString('hex')
const C=key()
let extra={}
async function call(k,path,body,status=200){
  const req=new Request(url+path,{method:body?'POST':'GET',headers:{Authorization:'Bearer '+k,
    'Content-Type':'application/json'},body:body?JSON.stringify(body):undefined})
  const r=live?await fetch(req):await worker.fetch(req,{DB,...extra})
  const result=await r.json()
  assert.equal(r.status,status,path+' '+(body?.op??'')+' '+r.status+' '+(result.error??''))
  return result
}
assert.equal((await call(C,'/health')).ok,1)
await call(C,'/sync',null,401)
await call(C,'/register',{},404)
if(live) {
  await call(C,'/login',{login:'husband',proof:C,code:'invalid'},401)
  console.log('PASS live closed registration and unauthorized access')
  process.exit(0)
}
async function signIn(login,proof){
  const salt=key()
  sqlite.prepare('UPDATE accounts SET salt=?,verifier=? WHERE login=?').run(salt,pbkdf2Sync(proof,salt,100000,32,'sha256').toString('base64'),login)
  await call(C,'/login',{login,proof:key()},401)
  return (await call(C,'/login',{login,proof})).session
}
const proof=pbkdf2Sync('7','postlain-finance-v1/wife',600000,32,'sha256').toString('hex'),A=await signIn('husband',key()),B=await signIn('wife',proof)
console.log('PASS password-only login and rejection of invalid credentials')
let base=0
async function write(k,op,fields={},status=200){
  const body={base,scope:'shared',nonce:randomUUID(),op,...fields}
  const result=await call(k,'/write',body,status)
  if(status===200 && result.version && body.scope==='shared') base=result.version
  return result
}
await write(A,'salary',{date:'2026-01-30',value:25000000})
await write(A,'plan',{items:[]},409)
await write(B,'salary',{date:'2026-02-05',value:15000000})
const items=[{name:'Nhà',type:'bill',value:10000000},{name:'Ăn',type:'budget',value:4000000},
  {name:'Dự phòng',type:'reserve',value:6000000,target:30000000}]
await write(A,'plan',{items})
await write(A,'approve')
await write(A,'approve',{},409)
await write(B,'approve')
const sync=k=>call(k,'/sync')
let s=await sync(A)
assert.equal(s.cycles[0].start,'2026-02-05')
assert.equal(s.cycles[0].next,'2026-03-05')
assert.deepEqual(s.cycles[0].plan.contribution,{A:12500000,B:7500000})
assert.equal(s.reports[0].free,4000000)
console.log('PASS salary dates, dual approval, protected bills, exact split')
const tx={kind:'expense',value:450000,date:'2026-02-06',category:'Ăn'}
const once={...tx,base,nonce:randomUUID()}
const first=await write(A,'put',once)
assert.equal((await write(A,'put',once)).replayed,true)
await write(B,'put',{...tx,base:1},409)
await write(B,'delete',{id:first.event.id},403)
await write(A,'put',{...tx,scope:'personal',base:0,note:'private-marker'})
assert.ok(!JSON.stringify(await sync(B)).includes('private-marker'))
assert.equal((await sync(A)).personal.balance,12050000)
await write(B,'put',{...tx,kind:'transfer',to:'MoMo'})
assert.equal((await sync(B)).reports[0].free,3550000)
const imported={...tx,source:'MOMO',externalId:'fixture'}
assert.deepEqual((await write(A,'match',imported)).matches,[first.event.id])
await write(A,'put',{...imported,confirm:true},409)
await write(A,'put',{...imported,id:first.event.id,confirm:true})
await write(A,'put',{...imported,distinct:true,confirm:true},409)
console.log('PASS idempotency, stale edit, private scope, transfers and reconciliation')
await write(A,'put',{...tx,value:0.1},400)
await write(A,'put',{...tx,date:'2026-02-30'},400)
await write(A,'put',{...tx,value:5000000})
assert.ok((await sync(B)).reports[0].alerts.some(a=>a.level==='CRITICAL'))
await write(B,'salary',{date:'2026-03-05',value:0})
await write(A,'salary',{date:'2026-02-28',value:8000000})
await write(A,'plan',{items})
await write(A,'approve',{},422)
for(const k of [A,B]) await write(k,'approve',{acceptGap:true})
s=await sync(B)
assert.equal(s.cycles[0].end,'2026-03-05')
assert.equal(s.cycles[1].plan.gap,2000000)
assert.deepEqual(s.reports,(await sync(A)).reports)
assert.equal((await call(B,'/sync?shared='+base)).changes.length,0)
const next=key()
const newKey=(await call(B,'/password',{login:'wife',proof,next})).session
await call(B,'/sync',null,401)
await call(C,'/login',{login:'wife',proof},401)
const another=(await call(C,'/login',{login:'wife',proof:next})).session
await call(another,'/logout',{})
await call(another,'/sync',null,401)
assert.equal((await sync(newKey)).by,'B')
console.log('PASS overspend, zero income, rollover, sync cursors and key rotation',live?'live':'local')

if(!live){
  sqlite.exec('DELETE FROM events; DELETE FROM transactions; DELETE FROM life_items; DELETE FROM smart_alerts; DELETE FROM sync_state;')
  const X=A,Y=newKey
  base=0
  await write(X,'salary',{value:25000000,date:'2026-01-30'})
  await write(Y,'salary',{value:15000000,date:'2026-02-05'})
  const auto=(await sync(X)).suggestion
  assert.equal(auto.shared+auto.personal.A+auto.personal.B,40000000)
  for(const [mode,a] of [['equal',10000000],['custom',14000000],['fixed',9000000]]){
    const draft=await write(X,'plan',{items,mode,bps:7000,a})
    assert.equal(draft.event.plan.contribution.A,a)
  }
  await write(X,'approve')
  await write(Y,'salary',{value:15000000,date:'2026-02-05'})
  await write(Y,'approve',{},409)
  await write(Y,'plan',{items})
  await write(Y,'approve')
  await write(X,'approve')
  const row=await write(X,'put',tx)
  await write(X,'put',{...tx,id:row.event.id,value:200000})
  assert.equal((await sync(Y)).reports[0].spent,200000)
  await write(X,'delete',{id:row.event.id})
  assert.equal((await sync(Y)).reports[0].spent,0)
  const parallel=await Promise.all([X,Y].map(k=>worker.fetch(new Request(url+'/write',{
    method:'POST',headers:{Authorization:'Bearer '+k},
    body:JSON.stringify({...tx,scope:'shared',base,nonce:randomUUID(),op:'put'})}),{DB})))
  assert.deepEqual(parallel.map(r=>r.status).sort(),[200,409])
  console.log('PASS proposals, all split modes, invalidation, edit, delete and concurrent writers')
}
const snapshot=s.cycles[0]
const atStart=report({...snapshot,end:null},[],'2026-02-05',0,[])
assert.equal(atStart.safeToday,142857)
const billsPaid=report({...snapshot,end:null},
  [{...tx,category:'Nhà',value:10000000,date:'2026-02-05'}],'2026-02-05',0,[])
assert.equal(billsPaid.safeToday,atStart.safeToday)
const midday=report({...snapshot,end:null},
  [{...tx,value:100000,date:'2026-02-05'}],'2026-02-05',0,[])
assert.equal(midday.safeToday,42857)
assert.equal(midday.projected,1200000)
console.log('PASS daily allowance, bill settlement and forecast')
if(!live){
  const state=await sync(A)
  const cursor=[state.today,state.versions.shared,state.versions.personal].join(':')
  assert.equal((await call(A,'/sync?since='+cursor)).unchanged,true)
  base=state.versions.shared
  const entry=await write(A,'put',tx)
  await write(A,'delete',{id:entry.event.id})
  await write(A,'restore',{id:entry.event.id})
  const item=await write(A,'record',{name:'Rent',kind:'bill',value:5000000})
  assert.ok((await sync(newKey)).shared.records.length)
  await write(newKey,'remove',{id:item.event.id},403)
  await write(A,'remove',{id:item.event.id})
  const job=await write(A,'record',{kind:'shopping',name:'Việc nhà · Vợ · 18:00 Đi chợ',due:'2026-12-22',value:0})
  const shared=(await sync(newKey)).shared.records.find(v=>v.id===job.event.id)
  assert.equal(shared.due,'2026-12-22')
  await write(newKey,'record',{...shared,done:true})
  assert.equal((await sync(A)).shared.records.find(v=>v.id===shared.id).done,true)
  console.log('PASS shared task assigned, synced, completed by partner')
  const domains=['time','household','health','career','relationship','shopping','goals','vault','lifestyle','automation','knowledge']
  for(const domain of domains){
    const data={kind:'life',domain,assignee:'both',name:'Fixture '+domain,note:'test',time:'18:00',repeat:'none',remind:true,due:'2026-01-01',value:0}
    const r=await write(A,'record',data)
    const record=(await sync(newKey)).shared.records.find(v=>v.id===r.event.id)
    assert.equal(record.domain,domain)
    await write(newKey,'record',{...record,name:'Forbidden edit'},403)
    await write(newKey,'record',{...record,done:true})
    assert.equal((await sync(A)).shared.records.find(v=>v.id===record.id).done,true)
  }
  const repeat=await write(A,'record',{kind:'life',domain:'household',assignee:'both',name:'Repeat fixture',repeat:'weekly',due:'2026-01-01',value:0})
  await write(newKey,'record',{...repeat.event.record,done:true})
  assert.equal((await sync(A)).shared.records.find(v=>v.id===repeat.event.id).due,'2026-01-08')
  const privateBase=(await sync(A)).versions.personal
  await write(A,'record',{base:privateBase,scope:'personal',kind:'life',domain:'health',assignee:'private',name:'Private fixture',value:0})
  assert.ok(!(await sync(newKey)).personal.records.some(v=>v.name==='Private fixture'))
  await call(C,'/document-read',{scope:'shared',attachment:'bad'},401)
  assert.ok((await sync(A)).advice.length>0)
  console.log('PASS eleven life modules, due recurrence, partner ACL, private data and ambient advice')
  const files=new Map()
  extra={DOCUMENTS:{put:async(k,bytes,meta)=>files.set(k,{arrayBuffer:async()=>bytes.buffer,customMetadata:meta.customMetadata}),get:async k=>files.get(k)}}
  const doc=await call(A,'/document-upload',{scope:'personal',mime:'text/plain',content:btoa('test document')})
  assert.equal(atob((await call(A,'/document-read',{scope:'personal',attachment:doc.attachment})).content),'test document')
  await call(newKey,'/document-read',{scope:'personal',attachment:doc.attachment},404)
  const common=await call(A,'/document-upload',{scope:'shared',mime:'text/plain',content:btoa('shared')})
  assert.equal(atob((await call(newKey,'/document-read',{scope:'shared',attachment:common.attachment})).content),'shared')
  console.log('PASS private/shared document isolation')
  await call(A,'/revoke',{})
  console.log('PASS sync cursor, trash, household records and ownership')

  // --- Backend v2 verification ---
  const boot=await call(A,'/v2/bootstrap')
  assert.equal(boot.version,2)
  assert.ok(boot.hero && typeof boot.hero.safeToday==='number')
  assert.ok(boot.fairness && typeof boot.fairness.contribution.shareABps==='number')
  assert.ok(Array.isArray(boot.smartAlerts))

  const txPage=await call(A,'/v2/transactions?lane=shared&limit=10')
  assert.ok(Array.isArray(txPage.items))
  assert.equal(txPage.lane,'shared')
  const syncedA=await sync(A)
  assert.equal(txPage.items.length,syncedA.shared.rows.length,'transactions projection must match event replay')

  const ins=await call(A,'/v2/insights')
  assert.ok(Array.isArray(ins.insights) && ins.insights.length>0)
  const targetAlert=ins.insights[0]
  await call(A,`/v2/alerts/${targetAlert.id}/ack`,{action:'dismiss',fingerprint:targetAlert.fingerprint})
  const insAfter=await call(A,'/v2/insights')
  assert.ok(!insAfter.insights.some(a=>a.fingerprint===targetAlert.fingerprint),'dismissed alert must stay suppressed')

  // Soft-delete life item + restore_record
  base=(await sync(A)).versions.shared
  const tmpLife=await write(A,'record',{kind:'life',domain:'household',assignee:'both',name:'Soft delete test',value:0})
  await write(A,'remove',{id:tmpLife.event.id})
  assert.ok(!(await sync(A)).shared.records.some(r=>r.id===tmpLife.event.id))
  const trashView=await call(A,'/v2/trash')
  assert.ok(trashView.shared.records.some(r=>r.id===tmpLife.event.id))
  await write(newKey,'restore_record',{id:tmpLife.event.id},403)
  await write(A,'restore_record',{id:tmpLife.event.id})
  assert.ok((await sync(A)).shared.records.some(r=>r.id===tmpLife.event.id))

  // Device registration, stream hook, export, and Cron trigger
  assert.equal((await call(A,'/v2/device/register',{deviceId:'qa-pixel',pushToken:'tok',appVersion:'5.0.0'})).ok,true)
  assert.equal((await call(A,'/v2/stream')).mode,'polling')
  const exp=await call(A,'/v2/export')
  assert.equal(exp.version,2)
  assert.equal(exp.by,'A')
  const sched=await runScheduled({DB})
  assert.equal(sched.ok,true)
  assert.equal(sched.evaluated,2)
  console.log('PASS Backend v2: bootstrap, O(1) projections, insights/ack, life_items soft-delete/restore, device/stream/export, cron')
}
