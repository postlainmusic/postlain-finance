import os,json,urllib.request,urllib.parse
origin='https://postlain-finance-release.postlain-music.workers.dev'
class NoRedirect(urllib.request.HTTPRedirectHandler):
    def redirect_request(self,*args): raise RuntimeError('unexpected redirect')
def request(path,body=b'',digest=None):
    opener=urllib.request.build_opener(NoRedirect)
    aud=origin+path+('/'+digest if digest else '')
    url=os.environ['ACTIONS_ID_TOKEN_REQUEST_URL']+'&audience='+urllib.parse.quote(aud,safe='')
    req=urllib.request.Request(url,headers={'User-Agent':'PostlainRelease/2.0','Authorization':'Bearer '+os.environ['ACTIONS_ID_TOKEN_REQUEST_TOKEN']})
    with opener.open(req,timeout=30) as r: token=json.load(r)['value']
    headers={'User-Agent':'PostlainRelease/2.0','Authorization':'Bearer '+token,'Content-Type':'application/octet-stream'}
    if digest:headers['X-APK-SHA256']=digest
    req=urllib.request.Request(origin+path,data=body,headers=headers,method='PUT' if digest else 'POST')
    with opener.open(req,timeout=110) as r:return r.read()
