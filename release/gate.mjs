const issuer='https://token.actions.githubusercontent.com'
const repo='postlainmusic/postlain-finance'
const origin='https://postlain-finance-release.postlain-music.workers.dev'
const main='refs/heads/main'
const decoder=new TextDecoder()
const bytes=x=>Uint8Array.from(atob(x.replaceAll('-','+').replaceAll('_','/')),c=>c.charCodeAt(0))
const part=x=>JSON.parse(decoder.decode(bytes(x)))
export function claims(c,aud,env,now){
  return c.iss===issuer && c.aud===aud && c.repository===repo && c.repository_id==='1506159974' &&
    c.repository_owner_id==='247031064' && c.ref===main && c.event_name==='push' &&
    c.environment===env && c.runner_environment==='github-hosted' &&
    c.workflow_ref===repo+'/.github/workflows/android.yml@'+main &&
    c.workflow_sha===c.sha && /^[0-9a-f]{40}$/.test(c.sha) &&
    Number.isInteger(c.exp) && c.exp>now && Number.isInteger(c.nbf) && c.nbf<=now+10 &&
    Number.isInteger(c.iat) && c.iat<=now+10 && c.iat>now-300
}
async function verify(req,audience,env){
  const auth=req.headers.get('authorization')||''
  if(!auth.startsWith('Bearer ')||auth.length>16000)return null
  const jwt=auth.slice(7).split('.')
  if(jwt.length!==3)return null
  const [h,p,s]=jwt,header=part(h),payload=part(p)
  if(header.alg!=='RS256'||!claims(payload,audience,env,Date.now()/1000))return null
  const keys=await (await fetch(issuer+'/.well-known/jwks',{redirect:'error'})).json()
  const jwk=keys.keys.find(k=>k.kid===header.kid && k.kty==='RSA' && k.use==='sig')
  if(!jwk)return null
  const key=await crypto.subtle.importKey('jwk',jwk,{name:'RSASSA-PKCS1-v1_5',hash:'SHA-256'},false,['verify'])
  if(!await crypto.subtle.verify('RSASSA-PKCS1-v1_5',key,bytes(s),new TextEncoder().encode(h+'.'+p)))return null
  return payload
}
const response=(body,status=200)=>new Response(body,{status,headers:{'Cache-Control':'private, no-store','Content-Type':'application/json','X-Content-Type-Options':'nosniff'}})
export default {async fetch(req,env){
 try{
    const url=new URL(req.url)
    if(url.origin!==origin)return response(null,403)
    const old=await env.FILES.head('latest.apk')
    const current=Number(old.customMetadata.versionCode??old.customMetadata.versioncode)
    if(req.method==='POST' && url.pathname==='/sign'){
      const c=await verify(req,origin+'/sign','finance-sign')
      if(!c)return response(null,401)
      if(!(Number(c.run_number)+11>current))return response(null,409)
      return response(env.SIGNING)
    }
    if(req.method==='PUT' && url.pathname==='/publish'){
      const sha=req.headers.get('X-APK-SHA256')
      if(!/^[0-9a-f]{64}$/.test(sha))return response(null,400)
      const c=await verify(req,origin+'/publish/'+sha,'finance-publish')
      if(!c)return response(null,403)
      const versionCode=Number(c.run_number)+11
      const length=Number(req.headers.get('content-length'))
      if(!Number.isSafeInteger(versionCode)||!(versionCode>current)||!(length>0 && length<=150000000))return response(null,409)
      const customMetadata={version:'2.0.'+(versionCode-12),versionCode:String(versionCode),sha256:sha}
      const done=await env.FILES.put('latest.apk',req.body,{onlyIf:{etagMatches:old.etag},sha256:sha,customMetadata})
      return response(null,done?200:409)
    }
    return response(null,404)
 }catch{return response(null,403)}
}}
