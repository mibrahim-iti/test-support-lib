#!/usr/bin/env bash
# Looks for known vulnerabilities with OSV-Scanner, see decision 30. The tables also go into the summary of a workflow.
#   security/scan.sh dependencies <list of components>   what a user of the library gets. Fails when something is found
#   security/scan.sh images                              the images that the library starts. Only reports, because Renovate proposes newer ones
set -euo pipefail

scanner="${OSV_SCANNER:-osv-scanner}"
root="$(cd "$(dirname "$0")/.." && pwd)"
work=$(mktemp -d)
result="$work/result.json"
trap 'rm -rf "$work"' EXIT

say() { printf '%s\n' "$@" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"; }

# 0 without and 1 with vulnerabilities. Everything else means that nothing was looked at, which must not pass for a good result
scan() {
  local status=0
  "$scanner" scan "$@" --config "$root/security/osv-scanner.toml" --format json --output-file "$result" >&2 || status=$?
  if [ "$status" -gt 1 ]; then echo "The scanner ended with $status for: $*" >&2; exit "$status"; fi
}

dependencies() {
  # An optional dependency, such as the Spring part, does not come with the library: a project that needs it has its own version
  jq --from-file "$root/security/required.jq" "$1" > "$work/library.cdx.json"
  echo "Left out, because only an optional dependency brings them:" >&2
  jq --raw-output --slurpfile kept "$work/library.cdx.json" '[.components[].name] - [$kept[0].components[].name] | join(", ")' "$1" >&2
  scan source --lockfile "$work/library.cdx.json"
  say "## Dependencies of the library" ""
  if [ "$(jq '[.results[]?.packages[]?.groups[]?] | length' "$result")" = 0 ]; then say "Nothing known."; return; fi
  say "| Package | Version | Vulnerability | Severity | Fixed in |" "|---|---|---|---|---|"
  say "$(jq --raw-output '
    .results[].packages[] | .package as $package | (.vulnerabilities // []) as $all | .groups[]? | .ids as $ids |
    ([$all[] | select(.id | IN($ids[])) | .affected[]? | select(.package.name == $package.name) | .ranges[]?.events[]?.fixed // empty]
      | unique | join(", ")) as $fixed |
    "| \($package.name) | \($package.version) | \($ids + (.aliases // []) | unique | join(", ")) | \(.max_severity // "") | \($fixed) |"' "$result")"
  say "" "Update the package. If the library cannot be affected, add the vulnerability to \`security/osv-scanner.toml\` with the reason and a date."
  exit 1
}

images() {
  local enum="$root/test-support-lib-containers/src/main/java/io/github/mibrahimiti/containers/internal/common/ContainerImage.java" image list
  list=$(sed -n 's/^ *[A-Z_]*("\([^"]*\)", "\([^"]*\)").*/\1:\2/p' "$enum")
  if [ -z "$list" ]; then echo "No images found in $enum" >&2; exit 1; fi
  say "## Images of the containers" "" "| Image | Vulnerabilities | Severity 9 and more | Severity 7 to 8.9 |" "|---|---|---|---|"
  for image in $list; do
    scan image "$image"
    say "$(jq --raw-output --arg image "$image" '
      [.results[]?.packages[]?.groups[]? | .max_severity // "" | tonumber? // 0] |
      "| \($image) | \(length) | \(map(select(. >= 9)) | length) | \(map(select(. >= 7 and . < 9)) | length) |"' "$result")"
  done
  say "" "Not every one can be reached in a test. A newer version of the image usually has fewer."
}

case "${1:-}" in
  dependencies) dependencies "$2" ;;
  images) images ;;
  *) echo "Use dependencies or images" >&2; exit 2 ;;
esac
