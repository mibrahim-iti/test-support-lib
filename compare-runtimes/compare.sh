#!/usr/bin/env bash
# Runs the tests of the consumer projects on two container runtimes, in turns, and compares how long they take or how much memory they need.
# See README.md in this folder. It refuses to start when something would make the comparison unfair, and it deletes nothing.
set -euo pipefail
export LC_ALL=C

HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
ROOT="${ROOT:-$(dirname "$HERE")}"
PROJECTS=plain-junit,spring-boot-app
PROFILE=boot-4.2
SLOW=15
STARTS=10

usage() {
  cat <<'TEXT'
compare.sh check  [CONTEXT CONTEXT]                  only looks whether a comparison would be fair
compare.sh speed  [--rounds 5] [CONTEXT CONTEXT]     how long the tests take
compare.sh memory [--rounds 3] [--wait 360] [--yes]  how much memory both need, on a Mac with Docker Desktop and Kiri

CONTEXT is a name from "docker context ls". Without two of them: desktop-linux kiri
--yes  restarts both runtimes for "memory" without asking first
TEXT
}

fail() {
  printf '\n%s\n' "$*" >&2
  exit 1
}

number() {
  [[ "${2:-}" =~ ^[1-9][0-9]*$ ]] || fail "$1 needs a number of 1 or more, not '${2:-}'"
  echo "$2"
}

MODE="${1:-}"
case "$MODE" in
  check) ROUNDS=0 ;;
  speed) ROUNDS=5 ;;
  memory) ROUNDS=3 ;;
  -h | --help) usage; exit 0 ;;
  *) usage; exit 1 ;;
esac
shift
WAIT=360
YES=false
CONTEXTS=()
while [ $# -gt 0 ]; do
  case "$1" in
    --rounds) ROUNDS="$(number "$1" "${2:-}")"; shift 2 ;;
    --wait) WAIT="$(number "$1" "${2:-}")"; shift 2 ;;
    --yes) YES=true; shift ;;
    -*) usage; exit 1 ;;
    *) CONTEXTS+=("$1"); shift ;;
  esac
done
if [ ${#CONTEXTS[@]} -eq 0 ]; then CONTEXTS=(desktop-linux kiri); fi
[ ${#CONTEXTS[@]} -eq 2 ] || fail "Name two contexts, or none for desktop-linux and kiri"
FIRST="${CONTEXTS[0]}"
SECOND="${CONTEXTS[1]}"
[ "$FIRST" != "$SECOND" ] || fail "Both names are $FIRST, so there is nothing to compare"
if [ "$MODE" = memory ]; then
  [ "$(uname)" = Darwin ] || fail "The memory can only be measured on a Mac. 'speed' works everywhere"
  [ "$FIRST $SECOND" = "desktop-linux kiri" ] || fail "The memory can only be measured for desktop-linux and kiri: the script has to know their processes"
fi
for tool in docker mvn perl; do command -v "$tool" > /dev/null || fail "$tool is missing"; done

# ---------------------------------------------------------------- the runtimes

# The address, not the context: Testcontainers does not know contexts
host_of() { docker context inspect "$1" --format '{{.Endpoints.docker.Host}}' 2> /dev/null || fail "There is no Docker context '$1'. See: docker context ls"; }
FIRST_HOST="$(host_of "$FIRST")"
SECOND_HOST="$(host_of "$SECOND")"
[ "$FIRST_HOST" != "$SECOND_HOST" ] || fail "$FIRST and $SECOND have the same address, $FIRST_HOST, so they are the same runtime"

address_of() { if [ "$1" = "$FIRST" ]; then echo "$FIRST_HOST"; else echo "$SECOND_HOST"; fi; }

on() { # context, command of docker
  local host
  host="$(address_of "$1")"
  shift
  DOCKER_HOST="$host" docker "$@"
}

require_reachable() {
  local context
  for context in "$FIRST" "$SECOND"; do on "$context" info > /dev/null 2>&1 || fail "$context does not answer. Is it running?"; done
}

# A container that runs next to the tests takes processor time and memory from one side only
require_idle() {
  local context name names busy=false
  for context in "$FIRST" "$SECOND"; do
    names="$(on "$context" ps --format '{{.Names}}')"
    if [ -n "$names" ]; then
      busy=true
      printf '\n%s runs containers, so the comparison would not be fair. Stop them, and start them again afterwards. Their data stays:\n' "$context" >&2
      while read -r name; do echo "  docker --context $context stop $name" >&2; done <<< "$names"
    fi
  done
  if $busy; then exit 1; fi
}

# Stopping such a container does not help: it would come back with the next restart as well
require_none_came_back() {
  local context name names policy back=false
  for context in "$FIRST" "$SECOND"; do
    names="$(on "$context" ps --format '{{.Names}}')"
    [ -n "$names" ] || continue
    back=true
    printf '\nThese containers of %s came back with the restart. Switch that off for the measurement, and on again afterwards:\n' "$context" >&2
    while read -r name; do
      policy="$(on "$context" inspect --format '{{.HostConfig.RestartPolicy.Name}}' "$name")"
      echo "  docker --context $context update --restart no $name && docker --context $context stop $name" >&2
      echo "  docker --context $context update --restart $policy $name && docker --context $context start $name     # afterwards" >&2
    done <<< "$names"
  done
  if $back; then exit 1; fi
}

# The containers of the run before go some seconds after it
wait_until_idle() {
  local second
  for ((second = 0; second < 60; second++)); do
    [ -z "$(on "$FIRST" ps -q)$(on "$SECOND" ps -q)" ] && return
    sleep 1
  done
  require_idle
}

# Tests that were stopped halfway leave containers behind, which Testcontainers itself removes some seconds later
wait_for_leftovers() {
  local second label="label=org.testcontainers=true"
  for ((second = 0; second < 60; second++)); do
    [ -n "$(on "$FIRST" ps -q --filter "$label")$(on "$SECOND" ps -q --filter "$label")" ] || return 0
    [ "$second" -gt 0 ] || echo "Waiting for the containers of an earlier test run to go"
    sleep 1
  done
}

describe() {
  local context memory
  if [ "$(uname)" = Darwin ]; then
    echo "- $(sysctl -n machdep.cpu.brand_string), $(($(sysctl -n hw.memsize) / 1073741824)) GB of memory, macOS $(sw_vers -productVersion)"
  else
    echo "- $(uname -sm)"
  fi
  for context in "$FIRST" "$SECOND"; do
    memory="$(on "$context" info --format '{{.MemTotal}}' | awk '{ printf "%.1f", $1 / 1073741824 }')"
    on "$context" info --format "- $context: engine {{.ServerVersion}}, {{.NCPU}} processors, $memory GB of memory"
  done
  if [ "$(on "$FIRST" info --format '{{.NCPU}}')" != "$(on "$SECOND" info --format '{{.NCPU}}')" ]; then
    echo "- The two may use a different number of processors, so say so when you share the result"
  fi
}

# ---------------------------------------------------------------- the tests

now() { perl -MTime::HiRes=time -e 'printf "%.3f\n", time'; }
since() { awk -v from="$1" -v to="$(now)" 'BEGIN { printf "%.1f", to - from }'; }
median() { sort -n "$1" | awk '{ v[NR] = $1 } END { if (NR) print NR % 2 ? v[(NR + 1) / 2] : (v[NR / 2] + v[NR / 2 + 1]) / 2; else print "-" }'; }
range() { if [ -s "$1" ]; then echo "$(sort -n "$1" | head -1) to $(sort -n "$1" | tail -1)"; else echo -; fi; }

maven() { # context, log file, goals
  local host log
  host="$(address_of "$1")"
  log="$2"
  shift 2
  # Without --fail-at-end a failed test in one project would keep the next one from running, and the run would look quick and small
  DOCKER_HOST="$host" mvn --batch-mode --fail-at-end --file "$ROOT/consumer-tests/pom.xml" --projects "$PROJECTS" --activate-profiles "$PROFILE" "$@" \
    > "$log" 2>&1
}

# Testcontainers takes another Docker when it cannot reach the one it was given, and says nothing
require_used() {
  local used
  used="$(grep -o 'dockerHost=[^ ]*' "$2" | sort -u || true)"
  [ "$used" = "dockerHost=$(address_of "$1")" ] || fail "The tests should have used $(address_of "$1"), but the log says: ${used:-nothing}. See $2"
}

# Test classes that took unusually long and tests that failed. A connection that hangs shows up here and not in the median
remarks() {
  { grep -E 'Tests run:.*Time elapsed: .* -- in ' "$1" || true; } | sed -E 's/.*Time elapsed: ([0-9.,]+) s.* -- in (.*)/\1 \2/' | tr -d , |
    awk -v slow="$SLOW" '$1 > slow { printf "      %s took %s s\n", $2, $1 }'
  { grep -E '^\[ERROR\]   [A-Za-z]' "$1" || true; } | cut -c1-200 | sed 's/^\[ERROR\] */      failed: /'
}

prepare() {
  local context outcome
  echo "Building the library and compiling the tests"
  if ! mvn --batch-mode --file "$ROOT/pom.xml" install -DskipTests -Dspotbugs.skip=true > "$OUT/build.log" 2>&1; then
    tail -20 "$OUT/build.log"
    fail "The library does not build"
  fi
  if ! maven "$FIRST" "$OUT/compile.log" clean test-compile; then
    tail -20 "$OUT/compile.log"
    fail "The tests do not compile"
  fi
  echo "One run on each that does not count. It downloads the images that are missing"
  for context in "$FIRST" "$SECOND"; do
    wait_until_idle
    outcome=passed
    maven "$context" "$OUT/warmup-$context.log" verify || outcome="some tests failed"
    require_used "$context" "$OUT/warmup-$context.log"
    echo "  $context: $outcome"
    remarks "$OUT/warmup-$context.log"
    on "$context" pull -q alpine > /dev/null
  done
}

# In turns: a computer that gets warm must not slow down the same runtime every time
order() { if (($1 % 2)); then echo "$FIRST $SECOND"; else echo "$SECOND $FIRST"; fi; }

# ---------------------------------------------------------------- speed

speed() {
  local round context log began seconds outcome note start
  touch "$OUT/tests-$FIRST.txt" "$OUT/tests-$SECOND.txt" "$OUT/failed-$FIRST.txt" "$OUT/failed-$SECOND.txt"
  echo "$ROUNDS rounds that count"
  for ((round = 1; round <= ROUNDS; round++)); do
    for context in $(order "$round"); do
      wait_until_idle
      log="$OUT/round-$round-$context.log"
      began="$(now)"
      if maven "$context" "$log" --offline verify; then outcome=tests; note=""; else outcome=failed; note=", with failed tests, does not count"; fi
      seconds="$(since "$began")"
      require_used "$context" "$log"
      echo "$seconds" >> "$OUT/$outcome-$context.txt"
      echo "  round $round, $context: $seconds s$note"
      remarks "$log"
    done
  done
  wait_until_idle
  for context in "$FIRST" "$SECOND"; do
    for ((start = 1; start <= STARTS; start++)); do
      began="$(now)"
      on "$context" run --rm alpine true
      awk -v from="$began" -v to="$(now)" 'BEGIN { printf "%.0f\n", (to - from) * 1000 }' >> "$OUT/start-$context.txt"
    done
  done
  {
    echo "| | $FIRST | $SECOND |"
    echo "|---|---|---|"
    echo "| Tests, median of the runs that passed, in seconds | $(median "$OUT/tests-$FIRST.txt") | $(median "$OUT/tests-$SECOND.txt") |"
    echo "| Fastest and slowest run | $(range "$OUT/tests-$FIRST.txt") | $(range "$OUT/tests-$SECOND.txt") |"
    echo "| Runs with failed tests, out of $ROUNDS | $(grep -c . "$OUT/failed-$FIRST.txt" || true) | $(grep -c . "$OUT/failed-$SECOND.txt" || true) |"
    echo "| An empty container, median of $STARTS, in milliseconds | $(median "$OUT/start-$FIRST.txt") | $(median "$OUT/start-$SECOND.txt") |"
  } >> "$OUT/result.md"
}

# ---------------------------------------------------------------- memory

# Several programs have a virtual machine, and macOS gives all of them the same name. The disk that it has open says whose it is
owner_of_vm() {
  local files
  files="$(lsof -nP -p "$1" -Fn 2> /dev/null || true)"
  if grep -q '/Containers/com\.docker\.docker/' <<< "$files"; then
    echo desktop-linux
  elif grep -qE '/Application Support/Kiri/|/\.kiri/' <<< "$files"; then
    echo kiri
  else
    echo other
  fi
}

# One line per process: runtime and megabytes, as the Activity Monitor shows them
processes() {
  local pid program owner
  top -l 1 -stats pid,mem > "$OUT/top.txt"
  ps -axo pid=,comm= | while read -r pid program; do
    case "$program" in
      *com.apple.Virtualization.VirtualMachine*) owner="$(owner_of_vm "$pid")" ;;
      *Docker.app/* | *com.docker.*) owner=desktop-linux ;;
      *Kiri.app/* | */.kiri/* | */kiri | kiri | */kiri-* | kiri-*) owner=kiri ;;
      *) continue ;;
    esac
    awk -v pid="$pid" -v owner="$owner" '
      $1 == pid && $2 ~ /^[0-9.]+[BKMG]/ {
        unit = $2; gsub(/[^BKMG]/, "", unit); factor["B"] = 1 / 1048576; factor["K"] = 1 / 1024; factor["M"] = 1; factor["G"] = 1024
        printf "%s %.1f\n", owner, ($2 + 0) * factor[substr(unit, 1, 1)]
      }' "$OUT/top.txt"
  done
}

memory_of() { processes | awk -v owner="$1" '$1 == owner { sum += $2 } END { printf "%.0f\n", sum }'; }

memory_at_rest() {
  local file="$OUT/rest.txt" _
  : > "$file"
  for _ in 1 2 3 4 5; do
    memory_of "$1" >> "$file"
    sleep 2
  done
  median "$file"
}

# Memory that a virtual machine took for earlier work would count for the tests
restart_both() {
  local kiri second _
  echo "Both runtimes have to start fresh. This restarts Docker Desktop and the engine of Kiri. No container runs in them now"
  if ! $YES; then
    [ -t 0 ] || fail "Nobody is there to ask. Add --yes to allow the restart"
    read -r -p "Press Enter to go on, or Ctrl+C to stop " _
  fi
  docker desktop restart > /dev/null || fail "Docker Desktop did not restart. 'docker desktop restart' needs version 4.37 or newer"
  kiri="$(command -v kiri || echo "$HOME/.kiri/bin/kiri")"
  "$kiri" engine restart > /dev/null || fail "The engine of Kiri did not restart. 'kiri engine restart' needs version 0.3 or newer"
  for ((second = 0; second < 180; second++)); do
    if on "$FIRST" info > /dev/null 2>&1 && on "$SECOND" info > /dev/null 2>&1; then break; fi
    sleep 1
  done
  require_reachable
  require_none_came_back
}

SAMPLER=""
stop_sampler() {
  if [ -n "$SAMPLER" ]; then
    kill "$SAMPLER" 2> /dev/null || true
    wait "$SAMPLER" 2> /dev/null || true
    SAMPLER=""
  fi
}
trap stop_sampler EXIT

memory() {
  local round context log samples peak outcome name moment
  touch "$OUT/peak-$FIRST.txt" "$OUT/peak-$SECOND.txt"
  restart_both
  echo "Waiting $WAIT s, so that both come to rest"
  sleep "$WAIT"
  for context in "$FIRST" "$SECOND"; do
    memory_at_rest "$context" > "$OUT/before-$context.txt"
    [ "$(cat "$OUT/before-$context.txt")" -gt 0 ] || fail "Found no process of $context"
    echo "  $context at rest: $(cat "$OUT/before-$context.txt") MB"
  done
  for ((round = 1; round <= ROUNDS; round++)); do
    for context in $(order "$round"); do
      log="$OUT/round-$round-$context.log"
      samples="$OUT/samples-$round-$context.txt"
      (while true; do memory_of "$context" >> "$samples"; sleep 1; done) &
      SAMPLER=$!
      outcome=""
      # A test that waited in vain or was left out changes what the runtime had to do
      maven "$context" "$log" --offline verify || outcome=", some tests failed, so the highest value does not count"
      stop_sampler
      require_used "$context" "$log"
      peak="$(sort -n "$samples" | tail -1)"
      [ -n "$outcome" ] || echo "$peak" >> "$OUT/peak-$context.txt"
      wait_until_idle
      sleep "$WAIT"
      # Something that was started in the meantime would spoil this value
      require_idle
      memory_at_rest "$context" >> "$OUT/after-$context.txt"
      echo "  round $round, $context: at most $peak MB, $(tail -1 "$OUT/after-$context.txt") MB afterwards$outcome"
      remarks "$log"
    done
  done
  {
    echo "| Memory in MB, median of the runs that passed, out of $ROUNDS | $FIRST | $SECOND |"
    echo "|---|---|---|"
    for moment in before peak after; do
      case "$moment" in
        before) name="At rest, before the tests" ;;
        peak) name="Highest while the tests ran" ;;
        after) name="$WAIT s after the tests" ;;
      esac
      echo "| $name | $(median "$OUT/$moment-$FIRST.txt") | $(median "$OUT/$moment-$SECOND.txt") |"
    done
  } >> "$OUT/result.md"
}

# ---------------------------------------------------------------- and go

require_reachable
wait_for_leftovers
require_idle
SETUP="$(describe)"
echo "$SETUP"
if [ "$MODE" = check ]; then
  echo "Nothing is in the way of a comparison"
  exit 0
fi

# A folder of its own for every measurement, so nothing has to be deleted and older results stay
OUT="${OUT:-$ROOT/target/compare-runtimes/$MODE-$(date +%Y-%m-%d-%H%M%S)}"
mkdir -p "$OUT"
printf '**%s of the tests of test-support-lib, %s**\n\n%s\n\n' "$MODE" "$(date +%Y-%m-%d)" "$SETUP" > "$OUT/result.md"
prepare
"$MODE"
echo
cat "$OUT/result.md"
echo
echo "The same is in $OUT/result.md, ready to share"
