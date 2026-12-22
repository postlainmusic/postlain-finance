set -euo pipefail
pkg=com.postlain.finance.family
adb install previous.apk
adb shell am start -W -n "$pkg/com.postlain.finance.MainActivity"
uid=$(adb shell dumpsys package "$pkg" | grep -m1 -E 'userId=|appId=' || true)
test -n "$uid"
adb install -r release.apk
adb shell dumpsys package "$pkg" > /tmp/pkg
grep -F "$uid" /tmp/pkg
adb shell am start -W -n "$pkg/com.postlain.finance.MainActivity"
sleep 4
adb shell pidof "$pkg"
