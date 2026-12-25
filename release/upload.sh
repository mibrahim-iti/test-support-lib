#!/usr/bin/env bash
# Sends the bundle to Maven Central and waits until Central has checked it. It does not publish: that is a button on central.sonatype.com.
# CENTRAL_USERNAME and CENTRAL_PASSWORD hold the user token. CENTRAL_URL replaces the address of Central in a test.
#   release/upload.sh <version> <bundle>
set -euo pipefail

"$(dirname "$0")/require-version.sh" "$1"

api="${CENTRAL_URL:-https://central.sonatype.com}/api/v1/publisher"
token=$(printf '%s:%s' "$CENTRAL_USERNAME" "$CENTRAL_PASSWORD" | base64 --wrap=0)
# The token goes in through a file descriptor, because the arguments of a program can be seen by others on the machine
call() {
  curl --silent --show-error --fail-with-body --request POST --header @<(echo "Authorization: Bearer $token") "$@"
}

deployment=$(call --form "bundle=@$2" "$api/upload?name=test-support-lib-$1&publishingType=USER_MANAGED") || { echo "Upload refused: $deployment" >&2; exit 1; }
echo "Uploaded as deployment $deployment"

for _ in $(seq "${ATTEMPTS:-60}"); do
  answer=$(call "$api/status?id=$deployment") || { echo "No status: $answer" >&2; exit 1; }
  state=$(jq --raw-output .deploymentState <<< "$answer")
  case "$state" in
    VALIDATED) echo "Central has checked the bundle and holds it"; exit ;;
    PENDING | VALIDATING) sleep "${PAUSE:-10}" ;;
    *) echo "Central says $state:" >&2; jq . <<< "$answer" >&2; exit 1 ;;
  esac
done
echo "Central had not finished its check in time. The state is on https://central.sonatype.com/publishing/deployments" >&2
exit 1
