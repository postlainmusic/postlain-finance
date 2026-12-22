import {createHash,randomBytes,randomUUID} from 'node:crypto'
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
  sqlite.prepare('UPDATE accounts SET activation=? WHERE login=?').run(createHash('sha256').update('fixture-'+login).digest('hex'),login)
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
