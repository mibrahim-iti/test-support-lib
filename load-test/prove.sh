#!/usr/bin/env bash
# Runs the load test in both modes against the broken library and says whether it noticed. The job is green when the result is the expected one.
#   load-test/prove.sh <fault> <caught|clean>
set -u
fault="$1"
expected="$2"
summary="${GITHUB_STEP_SUMMARY:-/dev/null}"

run() {
  mode="$1"
  shift
  GITHUB_STEP_SUMMARY=/dev/null timeout --kill-after=30s 20m load-test/run.sh "$mode" "$@" > "load-test/target/$mode-result.txt" 2>&1
  status=$?
  case "$status" in
    0) result=green ;;
    124 | 137) result="red (stopped after 20 minutes)" ;;
    *) result=red ;;
  esac
  log="load-test/target/$mode.log"
  # A build that does not compile would be red as well and prove nothing
  if ! grep -q "T E S T S" "$log"; then result="broken build"; fi
  echo "- $mode: **$result**. $(grep -E '^- (Tests run|containers left|counted before)' "load-test/target/$mode-result.txt" | sed 's/^- //' | paste -sd ';' -)"
  grep -hoE "(AssertionFailedError|AssertionError|IllegalStateException|JDBCConnectionException|[A-Za-z]*Exception): .{0,170}" "$log" \
    | sed -E 's/Scenario[0-9]+[A-Za-z]*/ScenarioN/g; s/[0-9a-f]{64}/ID/g; s/:[0-9]{4,5}/:PORT/g' | sort | uniq -c | sort -rn | head -4 | sed 's/^/    /'
  case "$result" in red*) caught=true ;; "broken build") broken=true ;; esac
}

caught=false
broken=false
mkdir -p load-test/target
{
  echo "### $fault (expected: $expected)"
  echo ""
} > load-test/target/verdict.txt
run default >> load-test/target/verdict.txt
sleep 15
run kept -Dtest-support-lib.keep-containers=true >> load-test/target/verdict.txt

if [ "$broken" = true ]; then verdict="no verdict, the build is broken"; elif [ "$caught" = true ]; then verdict=caught; else verdict=clean; fi
{ echo ""; echo "VERDICT $fault: $verdict"; echo ""; } >> load-test/target/verdict.txt
cat load-test/target/verdict.txt | tee -a "$summary"
[ "$verdict" = "$expected" ]
