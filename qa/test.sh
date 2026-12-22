set -eu
node qa/server.mjs &
server=$!
trap 'kill "$server"' EXIT
adb reverse tcp:9887 tcp:9887
gradle :app:connectedDebugAndroidTest --build-cache
