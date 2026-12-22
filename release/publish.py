import os, json, hashlib, urllib.request, re, subprocess, pathlib, sys
host='https://finance.postlain.com'
def get(path):
    with urllib.request.urlopen(host+path,timeout=90) as resp:
        if resp.geturl()!=host+path: raise RuntimeError('redirect')
        return resp.read()
def require(ok):
    if not ok: raise RuntimeError("release mismatch")
apk=pathlib.Path(sys.argv[1])
tools=pathlib.Path(os.environ['ANDROID_HOME'])/'build-tools/35.0.0'
def run(*args):return subprocess.check_output(args,text=True)
cert=run(tools/'apksigner','verify','--print-certs',apk)
require(re.findall(r'Signer #\d+ certificate SHA-256 digest: (\w+)',cert)==['abffd725b951d492acd44e14a5a189c6e3c1498912e9860cd5ef609f0de6eb0b'])
pkg,ver,name=re.search(r"package: name='([^']+)' versionCode='(\d+)' versionName='([^']+)'",run(tools/'aapt','dump','badging',apk)).groups()
require(pkg=='com.postlain.finance.family' and re.fullmatch(r'\d+\.\d+\.\d+',name))
payload=apk.read_bytes()
require(0<len(payload)<=150000000)
sha=hashlib.sha256(payload).hexdigest()
meta=dict(version=name,versionCode=ver,sha256=sha)
old=json.loads(get('/latest.json'))
require(old['package']==pkg and old['versionCode']<int(ver))
if '--check' in sys.argv:
    print(name,ver,sha)
    sys.exit()
import boto3
client=boto3.client('s3',endpoint_url='https://5da953b3d1c0e1c733cf2285f8e7ab39.r2.cloudflarestorage.com',region_name='auto')
key=dict(Bucket='postlain-finance-releases',Key='latest.apk')
head=client.head_object(**key)
require(head['Metadata']['sha256']==old['sha256'])
client.put_object(**key,Body=payload,Metadata=meta,IfMatch=head['ETag'],ContentType='application/vnd.android.package-archive')
live=json.loads(get('/latest.json'))
require(live==dict(meta,versionCode=int(ver),package=pkg,size=len(payload),url=host+'/download'))
require(get('/download')==payload)
