import assert from 'node:assert/strict'
import {report} from './worker.mjs'
const items=Array.from({length:100},(_,i)=>({type:'budget',value:1000000,funded:1000000,name:String(i)}))
const cycle={id:'sample',start:'2026-01-05',next:'2026-02-05',plan:{total:150000000,shared:110000000,items}}
const rows=Array.from({length:100000},(_,i)=>({kind:i%5===0?'transfer':i%5===1?'income':'expense',value:1000,date:'2026-01-15',category:String(i%100)}))
for(let i=0;i<3;i++){
 const t=performance.now()
 const r=report(cycle,rows,'2026-01-16',0,[])
 assert.equal(r.income,170000000)
 assert.equal(r.spent,60000000)
 assert.equal(r.balance,70000000)
 assert.equal(r.free,70000000)
 assert.equal(r.items.reduce((v,x)=>v+x.used,0),60000000)
 console.log('PASS report only, 100k rows / 100 groups, ms',Math.round(performance.now()-t))
}
