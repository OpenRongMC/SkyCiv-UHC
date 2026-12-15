#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

if [[ -z "${JAVA_HOME:-}" ]]; then
  for candidate in /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-26-openjdk /usr/lib/jvm/java-21-zulu /usr/lib/jvm/default; do
    if [[ -x "$candidate/bin/java" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi
JAVA="${JAVA_HOME:-}/bin/java"
[[ -x "$JAVA" ]] || JAVA="$(command -v java)"

MEM="${MEM:-4G}"
PORT="$(grep -E '^server-port=' server.properties | cut -d= -f2 || echo 25566)"
echo "Java: $JAVA"
echo "Memory: $MEM"
echo "Connect: localhost:${PORT}"
"$JAVA" -version
exec "$JAVA" -Xms"$MEM" -Xmx"$MEM" \
  -XX:+UseG1GC \
  -XX:+ParallelRefProcEnabled \
  -XX:MaxGCPauseMillis=200 \
  -Dfile.encoding=UTF-8 \
  -jar paper.jar --nogui
