#!/usr/bin/env bash
# Runs the generated scenarios once and reports the result. Used by the workflow "Load test"; from the root of the repository it also runs by hand:
#   load-test/run.sh default
#   load-test/run.sh kept -Dtest-support-lib.keep-containers=true
set -u

mode="$1"
shift
log="load-test/target/$mode.log"
mkdir -p load-test/target
rm -f load-test/target/load-test-summary.txt

started=$(date +%s)
# The mode says what the run expects, the arguments set the library up. The scenarios check the one against the other
expect_kept=$([ "$mode" = kept ] && echo true || echo false)
mvn --batch-mode --no-transfer-progress --file load-test/pom.xml test -Dload.seed="${SEED:-1}" -Dexpect.kept="$expect_kept" "$@" > "$log" 2>&1
status=$?
# The JVM has ended, so the containers it started have to be gone. This is counted at once: Ryuk, the reaper of Testcontainers, removes what is left ten
# seconds after the JVM, so a container that is gone while Ryuk still runs was stopped by the library. Without Ryuk the count would prove nothing,
# because Testcontainers then removes the containers itself in a shutdown hook.
running=$(docker ps --filter label=org.testcontainers=true --format '{{.Image}} {{.Names}} {{.Status}}')
survivors=$(echo "$running" | grep -v ' testcontainers-ryuk-' | sed '/^$/d')
left=$(echo "$survivors" | sed '/^$/d' | wc -l | tr -d ' ')
counted_before_ryuk=$(echo "$running" | grep -q ' testcontainers-ryuk-' && echo true || echo false)
seconds=$(( $(date +%s) - started ))
# The next run writes its reports to the same place
rm -rf "load-test/target/surefire-reports-$mode"
cp -r load-test/target/surefire-reports "load-test/target/surefire-reports-$mode" 2> /dev/null

tests=$(grep -E "^\[(INFO|WARNING|ERROR)\] Tests run: [0-9]+, Failures: [0-9]+, Errors: [0-9]+, Skipped: [0-9]+$" "$log" | tail -1 | sed 's/^\[[A-Z]*\] //')
{
  echo "### $mode"
  echo ""
  echo "- result: $([ "$status" -eq 0 ] && echo passed || echo FAILED)"
  echo "- ${tests:-no test result was printed}"
  echo "- time: ${seconds} s"
  echo "- containers left after the run: $left"
  echo "- counted before Ryuk removed anything: $counted_before_ryuk"
  if [ -f load-test/target/load-test-summary.txt ]; then
    sed 's/^/- /' load-test/target/load-test-summary.txt
  fi
  echo ""
} | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"

if [ "$status" -ne 0 ]; then
  echo "The last lines of $log:"
  grep -E "ERROR|FAIL|Tests run:.*(Failures: [1-9]|Errors: [1-9])" "$log" | head -60
  tail -40 "$log"
fi
if [ "$left" -ne 0 ]; then
  echo "Containers that are still there:"
  echo "$survivors"
fi
if [ "$counted_before_ryuk" = false ]; then
  echo "Ryuk did not run any more when the containers were counted, so the count does not show who removed them."
fi

[ "$status" -eq 0 ] && [ "$left" -eq 0 ] && [ "$counted_before_ryuk" = true ]
