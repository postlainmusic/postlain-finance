set -euo pipefail
umask 077
key=$(mktemp)
pass=$(mktemp)
trap 'rm -f "$key" "$pass"' EXIT
PYTHONPATH=release python - "$key" "$pass" <<'PY'
import base64,json,sys,pathlib
from gate_client import request
credentials=json.loads(request('/sign'))
pathlib.Path(sys.argv[1]).write_bytes(base64.b64decode(credentials['p12'],validate=True))
pathlib.Path(sys.argv[2]).write_text(credentials['password'])
PY
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks "$key" --ks-type PKCS12 --ks-key-alias postlain --ks-pass "file:$pass" --out release.apk package/finance.apk
python release/publish.py release.apk --check
