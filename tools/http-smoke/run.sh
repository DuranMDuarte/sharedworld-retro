#!/bin/bash
# Compiles the transport classes (real sources, --release 8) plus the smoke tests and runs them.
# Usage: tools/http-smoke/run.sh   (needs a JDK; runtime is whatever `java` is on PATH)
set -e
HERE="$(cd "$(dirname "$0")" && pwd)"
ROOT="$(cd "$HERE/../.." && pwd)"
SRC="$ROOT/src/main/java/link/sharedworld"
GSON=/opt/gradle-8.14.3/lib/gson-2.10.jar
OUT="${TMPDIR:-/tmp}/sw-http-smoke-$$"
mkdir -p "$OUT"
javac -encoding UTF-8 --release 8 -nowarn -proc:none -cp "$GSON" -d "$OUT" \
  "$SRC/api/HttpTransport.java" "$SRC/api/ResumableBlobUploader.java" \
  "$SRC/realtime/SimpleWebSocketConnector.java" "$SRC/realtime/SharedWorldPushChannel.java" \
  "$SRC/api/SharedWorldModels.java" \
  "$SRC/util/J8.java" "$SRC/util/RetryPolicy.java" "$SRC/util/TransferWatchdog.java" \
  "$SRC/util/DevProperties.java" "$SRC/util/MonotonicClock.java" \
  "$HERE/stub/link/sharedworld/api/SharedWorldApiClient.java" \
  $(find "$ROOT/stubs" -name '*.java') \
  "$HERE"/test/*.java
STATUS=0
# On Java 8 (the real runtime) reflection into the JDK is unrestricted; on newer JVMs the harness has to open
# the internals that HttpTransport reaches (PATCH method override and plain-http socket access).
# Set SW_NO_OPENS=1 to see the strict-JVM fallbacks instead.
JAVA_OPENS="--add-opens java.base/java.net=ALL-UNNAMED --add-opens java.base/sun.net.www.protocol.http=ALL-UNNAMED --add-opens java.base/sun.net.www.protocol.https=ALL-UNNAMED --add-opens java.base/sun.net.www.http=ALL-UNNAMED --add-opens java.base/sun.net=ALL-UNNAMED"
[ -n "$SW_NO_OPENS" ] && JAVA_OPENS=""
for t in link.sharedworld.api.HttpSmoke link.sharedworld.realtime.WsSmoke; do
  echo "=== $t ==="
  java $JAVA_OPENS -Dsharedworld.transferStallTimeoutMs=1500 -cp "$OUT:$GSON" "$@" $t || STATUS=1
done
rm -rf "$OUT"
exit $STATUS
