#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
if [[ -z "${JAVA_HOME:-}" ]]; then
  for candidate in /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-26-openjdk /usr/lib/jvm/default; do
    if [[ -x "$candidate/bin/javac" ]]; then
      export JAVA_HOME="$candidate"
      break
    fi
  done
fi
export PATH="${JAVA_HOME}/bin:$PATH"
export ALL_PROXY="${ALL_PROXY:-socks5://127.0.0.1:7890}"

build() {
  local dir="$1"
  echo ">> building $dir"
  (cd "$ROOT/$dir" && gradle jar --no-daemon -q)
  ls -la "$ROOT/$dir/build/libs/"
}

build plugins/skyciv-schedule
build plugins/skyciv-spawner
build plugins/skyciv-beacon
echo OK
