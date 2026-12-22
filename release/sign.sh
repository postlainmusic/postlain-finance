set -euo pipefail
umask 077
key=$(mktemp)
trap 'rm -f "$key"' EXIT
printf %s "${FINANCE_P12:?Missing signing secret}" | base64 -d > "$key"
"$ANDROID_HOME/build-tools/35.0.0/apksigner" sign --ks "$key" --ks-type PKCS12 --ks-key-alias postlain --ks-pass env:FINANCE_PASS --out release.apk package/finance.apk
python release/publish.py release.apk --check
