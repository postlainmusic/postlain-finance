import {pbkdf2Sync,createHash,randomBytes,randomUUID} from 'node:crypto'
import {DatabaseSync} from 'node:sqlite'
import {readFileSync} from 'node:fs'
import worker,{report} from '../backend/worker.mjs'
const sqlite=new DatabaseSync(':memory:')
sqlite.exec(readFileSync(new URL('../backend/schema.sql',import.meta.url),'utf8'))
sqlite.exec(readFileSync(new URL('../backend/accounts.sql',import.meta.url),'utf8'))
const DB={prepare(sql){
  const stmt=sqlite.prepare(sql)
  function bind(...values){
    return {first:()=>stmt.get(...values),all:()=>({results:stmt.all(...values)}),
      run:()=>({meta:stmt.run(...values)})}
  }
  return {...bind(),bind}
}}
import {createServer} from 'node:http'
for(const login of ['husband','wife']){
  const proof=pbkdf2Sync(login==='wife'?'7':'x','postlain-finance-v1/'+login,600000,32,'sha256').toString('hex')
  const salt=randomBytes(32).toString('hex')
  sqlite.prepare('UPDATE accounts SET salt=?,verifier=? WHERE login=?').run(salt,pbkdf2Sync(proof,salt,100000,32,'sha256').toString('base64'),login)
}
let outage=true
createServer(async(req,res)=>{
  let body=''
  for await(const chunk of req)body+=chunk
  if(req.url==='/resume'){outage=false;res.end('ok');return}
  const r=await worker.fetch(new Request('http://localhost'+req.url,{method:req.method,headers:req.headers,body:body||undefined}),{DB})
  // Simulate a committed write followed by a dropped response.
  if(req.url==='/write' && outage){res.destroy();return}
  res.writeHead(r.status)
  res.end(await r.text())
}).listen(9887,'127.0.0.1')
