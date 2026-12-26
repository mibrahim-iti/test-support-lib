#!/usr/bin/env bash
# Tests compare.sh with stand-ins for docker, mvn and the programs of a Mac, so it runs anywhere and in some seconds. From the root of the repository:
#   compare-runtimes/test-compare.sh
set -euo pipefail

WORK="$(mktemp -d)"
export WORK HOME="$WORK" PATH="$WORK/bin:$PATH"
mkdir "$WORK/bin"
stand_in() { cat > "$WORK/bin/$1"; chmod +x "$WORK/bin/$1"; }

# BUSY: a container that runs in desktop-linux. COMES_BACK: it starts together with the runtime. DOWN: a runtime that does not answer
stand_in docker << 'END'
#!/usr/bin/env bash
case "$1 ${2:-}" in
  "context inspect") case "$3" in desktop-linux | kiri | third) echo "unix:///sock/$3" ;; same) echo "unix:///sock/kiri" ;; *) exit 1 ;; esac ;;
  inspect*) echo always ;;
  "desktop restart") echo desktop >> "$WORK/restarts" ;;
  info*) [ "$DOCKER_HOST" != "unix:///sock/${DOWN:-}" ] || exit 1
    case "${3:-}" in
      "{{.NCPU}}") if [[ $DOCKER_HOST == *kiri ]]; then echo 2; else echo 14; fi ;;
      "{{.MemTotal}}") echo 8318910464 ;;
      "- "*) echo "$3" ;;
    esac ;;
  ps*)
    # Every question takes one of the containers that an earlier test run has left behind
    if [[ $DOCKER_HOST == *desktop* ]] && [ -s "$WORK/leftovers" ]; then
      tail -1 "$WORK/leftovers"
      sed -i.old '$d' "$WORK/leftovers"
      exit
    fi
    [[ "$*" != *testcontainers* ]] || exit 0
    if [[ $DOCKER_HOST == *desktop* ]] && { [ -n "${BUSY:-}" ] || { [ -n "${COMES_BACK:-}" ] && [ -s "$WORK/restarts" ]; }; }; then
      echo docker-mongo-1
    fi ;;
esac
END
# FLAKY: a test fails on desktop-linux. WRONG: Testcontainers has taken another Docker
stand_in mvn << 'END'
#!/usr/bin/env bash
[[ "$*" == *verify* ]] || exit 0
[[ "$*" == *--offline* ]] && sleep "${TAKES:-0}"
host="$DOCKER_HOST"; [ -z "${WRONG:-}" ] || host=unix:///var/run/docker.sock
echo "Found Docker environment. Resolved dockerHost=$host"
echo "[INFO] Tests run: 1, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 2.345 s -- in com.example.FastTest"
if [ -n "${FLAKY:-}" ] && [[ $DOCKER_HOST == *desktop* && "$*" == *--offline* ]]; then
  echo "[ERROR] Tests run: 1, Failures: 0, Errors: 1, Skipped: 0, Time elapsed: 1,052.3 s <<< FAILURE! -- in com.example.SlowTest"
  echo "[ERROR]   SlowTest.shouldConnect:23 No connection"
  exit 1
fi
END
stand_in uname << 'END'
#!/usr/bin/env bash
if [ $# -eq 0 ]; then echo "${SYSTEM:-Darwin}"; else echo "Linux x86_64"; fi
END
stand_in sysctl << 'END'
#!/usr/bin/env bash
case "$2" in hw.memsize) echo 25769803776 ;; *) echo "Some processor" ;; esac
END
stand_in sw_vers <<< $'#!/usr/bin/env bash\necho 27.0'
stand_in kiri <<< $'#!/usr/bin/env bash\necho kiri >> "$WORK/restarts"'
vm=/System/Library/com.apple.Virtualization.VirtualMachine
stand_in ps << END
#!/usr/bin/env bash
printf '%s\n' "  100 /Applications/Docker.app/Contents/MacOS/com.docker.backend" "  101 $vm" "  102 $vm" "  103 $vm" "  104 kiri" "  105 /usr/bin/java"
END
stand_in top <<< $'#!/usr/bin/env bash\nprintf "PID MEM\\n100 200M+\\n101 2G\\n102 300M-\\n103 5G\\n104 51200K\\n105 900M\\n"'
# 103 is the virtual machine of another program. It has a file open whose name has "kiri" in it
stand_in lsof << 'END'
#!/usr/bin/env bash
case "$3" in
  101) echo "n/Users/me/Library/Containers/com.docker.docker/Data/vms/0/data/Docker.raw" ;;
  102) echo "n/Users/me/Library/Application Support/Kiri/disk.img" ;;
  103) echo "n/Users/me/work/round-1-kiri.log" ;;
esac
END

runs=0
run() { runs=$((runs + 1)); OUT="$WORK/out-$runs" compare-runtimes/compare.sh "$@" > "$WORK/log" 2>&1 < /dev/null; }
wrong() { echo "FAILED: $1"; cat "$WORK/log"; exit 1; }
says() { grep -qF -- "$1" "$WORK/log" || wrong "it should say '$1'"; }

run check || wrong "a check with nothing in the way passes"
says "Nothing is in the way"
says "different number of processors"
says "7.7 GB of memory"
[ ! -e "$WORK/out-1" ] || wrong "a check writes nothing"

if BUSY=1 run check; then wrong "a running container stops the check"; fi
says "docker --context desktop-linux stop docker-mongo-1"
if BUSY=1 run speed; then wrong "a running container stops the measurement"; fi
printf 'beautiful_murdock\ntestcontainers-ryuk-1\n' > "$WORK/leftovers"
run check || wrong "it waits for the containers of a test run that was stopped halfway"
says "Waiting for the containers of an earlier test run to go"
if DOWN=kiri run check; then wrong "a runtime that does not answer stops the check"; fi
says "kiri does not answer"
if run check kiri nowhere; then wrong "a context that does not exist stops the check"; fi
says "There is no Docker context 'nowhere'"
if run check kiri same; then wrong "two names for one runtime stop the check"; fi
says "the same runtime"
if run speed --rounds none; then wrong "rounds have to be a number"; fi
if run; then wrong "without a mode it explains itself"; fi
says "compare.sh speed"

run speed --rounds 3 kiri third || wrong "any two contexts can be compared"
says "round 3, third"
says "| Runs with failed tests, out of 3 | 0 | 0 |"
SYSTEM=Linux run speed --rounds 1 || wrong "the speed can be measured without a Mac"
FLAKY=1 run speed --rounds 2 || wrong "a failed run does not end the measurement"
says "with failed tests, does not count"
says "com.example.SlowTest took 1052.3 s"
says "failed: SlowTest.shouldConnect:23"
says "| Tests, median of the runs that passed, in seconds | - |"
says "| Runs with failed tests, out of 2 | 2 | 0 |"
if WRONG=1 run speed --rounds 1; then wrong "tests on another Docker stop the measurement"; fi
says "/var/run/docker.sock"

if SYSTEM=Linux run memory --yes; then wrong "the memory needs a Mac"; fi
if run memory kiri third; then wrong "the memory needs the runtimes that the script knows"; fi
if run memory; then wrong "nobody has allowed the restart"; fi
says "Add --yes"
[ ! -e "$WORK/restarts" ] || wrong "without permission nothing is restarted"
TAKES=2 run memory --yes --rounds 1 --wait 1 || wrong "the memory is measured"
[ "$(sort "$WORK/restarts" | tr '\n' ' ')" = "desktop kiri " ] || wrong "both are restarted once"
says "| At rest, before the tests | 2248 | 350 |"
says "| Highest while the tests ran | 2248 | 350 |"
says "| 1 s after the tests | 2248 | 350 |"
TAKES=2 FLAKY=1 run memory --yes --rounds 1 --wait 1 || wrong "a failed run does not end the measurement of the memory"
says "| Highest while the tests ran | - | 350 |"
: > "$WORK/restarts"
if COMES_BACK=1 run memory --yes --rounds 1 --wait 1; then wrong "a container that comes back with its runtime stops the measurement"; fi
says "docker --context desktop-linux update --restart no docker-mongo-1"
says "docker --context desktop-linux update --restart always docker-mongo-1"

echo "All checks of compare.sh passed"
