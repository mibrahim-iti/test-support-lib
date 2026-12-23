#!/usr/bin/env bash
# Prints the version of the next release. From the root of the repository:
#   release/next-version.sh [patch|minor|major]
# The public API is compared with the last release on Maven Central: something removed or changed raises the major version, something added the minor one and
# anything else the patch version. The argument is the least to raise, for a change that no comparison of the API can see. Without a release on Central the
# version is the one of the pom. LAST_RELEASE replaces the question to Central; the test of this script uses it.
set -euo pipefail

at_least="${1:-patch}"
central=https://repo.maven.apache.org/maven2/io/github/mibrahim-iti/test-support-lib-containers/maven-metadata.xml
log="${RUNNER_TEMP:-/tmp}/next-version.log"

last_release() {
  metadata=$(mktemp)
  status=$(curl --silent --location --retry 5 --output "$metadata" --write-out '%{http_code}' "$central")
  case "$status" in
    200) sed -n 's:.*<release>\(.*\)</release>.*:\1:p' "$metadata" ;;
    404) ;;
    # Any other answer must not look like "nothing was released yet"
    *) echo "Maven Central answered $status to $central" >&2; return 1 ;;
  esac
}

raise() {
  IFS=. read -r major minor patch <<< "$1"
  case "$2" in
    major) echo "$((major + 1)).0.0" ;;
    minor) echo "$major.$((minor + 1)).0" ;;
    patch) echo "$major.$minor.$((patch + 1))" ;;
    *) echo "Unknown step $2, known are patch, minor and major" >&2; return 1 ;;
  esac
}

if [ -z "${LAST_RELEASE+set}" ]; then LAST_RELEASE=$(last_release); fi
if [ -z "$LAST_RELEASE" ]; then
  echo "Nothing was released yet, so the version is the one of the pom" >&2
  sed -n 's:.*<version>\(.*\)-SNAPSHOT</version>.*:\1:p' pom.xml | head -1
  exit
fi
if ! [[ "$LAST_RELEASE" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then echo "The last release has no version of three numbers: $LAST_RELEASE" >&2; exit 1; fi
lowest=$(raise "$LAST_RELEASE" "$at_least")

result=test-support-lib-containers/target/nextVersion.txt
rm -f "$result"
if ! mvn --batch-mode --no-transfer-progress package semver-check:check -Dmaven.test.skip=true -Dmaven.javadoc.skip=true > "$log" 2>&1; then
  cat "$log" >&2
  exit 1
fi
# The plugin only says so in its log when it does not find the last release, and would then compare with nothing
if ! grep -q "Checking SemVer against last known version $LAST_RELEASE\$" "$log"; then
  cat "$log" >&2
  echo "The library was not compared with the last release $LAST_RELEASE" >&2
  exit 1
fi
sed -n '/semver-check.*test-support-lib-containers/,/Determined SemVer/p' "$log" >&2

# The higher of the two, so the argument can raise the version but never lower it
printf '%s\n' "$lowest" "$(cat "$result")" | sort --version-sort | tail -1
