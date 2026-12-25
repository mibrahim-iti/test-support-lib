#!/usr/bin/env bash
# Writes the version of a release into the poms of the library. The change stays on the machine that builds the release and is not committed.
#   release/set-version.sh 1.2.3
set -euo pipefail

"$(dirname "$0")/require-version.sh" "$1"

poms="pom.xml test-support-lib-containers/pom.xml"
for pom in $poms; do
  # Only the version of the library ends in -SNAPSHOT
  if [ "$(grep -c -- '-SNAPSHOT</version>' "$pom")" != 1 ]; then echo "$pom does not have exactly one version that ends in -SNAPSHOT" >&2; exit 1; fi
  sed -i "s:<version>.*-SNAPSHOT</version>:<version>$1</version>:" "$pom"
done
