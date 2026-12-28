#!/usr/bin/env bash
# Looks for known vulnerabilities, see decision 30. The tables also go into the summary of a workflow.
#   security/scan.sh dependencies <list of components>   what a user of the library gets, with OSV-Scanner. Fails when something is found
#   security/scan.sh cve-list <list of components>       the same in the official CVE list, which has new entries weeks earlier. CVE_LIST names a copy of it
#   security/scan.sh images                              the images that the library starts. Only reports, because Renovate proposes newer ones
set -euo pipefail

scanner="${OSV_SCANNER:-osv-scanner}"
root="$(cd "$(dirname "$0")/.." && pwd)"
work=$(mktemp -d)
result="$work/result.json"
table="| Package | Version | Vulnerability | Severity | Fixed in |"
trap 'rm -rf "$work"' EXIT

say() { printf '%s\n' "$@" | tee -a "${GITHUB_STEP_SUMMARY:-/dev/null}"; }

# 0 without and 1 with vulnerabilities. Everything else means that nothing was looked at, which must not pass for a good result
scan() {
  local status=0
  "$scanner" scan "$@" --config "$root/security/osv-scanner.toml" --format json --output-file "$result" >&2 || status=$?
  if [ "$status" -gt 1 ]; then echo "The scanner ended with $status for: $*" >&2; exit "$status"; fi
}

# A list without components would pass for a good result
require_components() {
  local components
  components=$(jq '[.components[]?] | length' "$1")
  if [ "$components" -lt 5 ]; then echo "$1 does not have the components that come with the library" >&2; exit 1; fi
}

dependencies() {
  require_components "$1"
  scan source --lockfile "$1"
  say "## Dependencies of the library: OSV" ""
  if [ "$(jq '[.results[]?.packages[]?.groups[]?] | length' "$result")" = 0 ]; then say "Nothing known."; return; fi
  say "$table" "|---|---|---|---|---|"
  say "$(jq --raw-output '
    .results[].packages[] | .package as $package | (.vulnerabilities // []) as $all | .groups[]? | .ids as $ids |
    ([$all[] | select(.id | IN($ids[])) | .affected[]? | select(.package.name == $package.name) | .ranges[]?.events[]?.fixed // empty]
      | unique | join(", ")) as $fixed |
    "| \($package.name) | \($package.version) | \($ids + (.aliases // []) | unique | join(", ")) | \(.max_severity // "") | \($fixed) |"' "$result")"
  found
}

# The entries of this year and the last one. What is older has had the time to arrive in the database of OSV-Scanner
download_cve_list() {
  local year
  year=$(date +%Y)
  git clone --quiet --depth 1 --filter=blob:none --no-checkout https://github.com/CVEProject/cvelistV5.git "$1"
  git -C "$1" sparse-checkout set --no-cone "/cves/$year/" "/cves/$((year - 1))/"
  git -C "$1" checkout --quiet
}

# The identifiers in osv-scanner.toml whose date has not passed
exceptions() {
  awk -F '[ "=]+' -v today="$(date +%Y-%m-%d)" '/^id/ { id = $2 } /^ignoreUntil/ { if ($2 > today) print id }' "$root/security/osv-scanner.toml"
}

cve_list() {
  local list="${CVE_LIST:-$work/cve-list}" entries
  require_components "$1"
  if [ -z "${CVE_LIST:-}" ]; then download_cve_list "$list"; fi
  entries=$(find "$list/cves" -name 'CVE-*.json' | wc -l)
  if [ "$entries" -lt "${CVE_LIST_MINIMUM:-1000}" ]; then echo "The CVE list is not complete" >&2; exit 1; fi

  jq --raw-output '.components[] | "\"\(.group):\(.name)\"", "pkg:maven/\(.group)/\(.name)"' "$1" > "$work/names"
  # Only the entries that contain a name are read. grep ends with 1 when there is none
  grep --recursive --files-with-matches --fixed-strings --file "$work/names" "$list/cves" > "$work/entries" || [ $? = 1 ]
  exceptions > "$work/exceptions"
  xargs --no-run-if-empty --arg-file "$work/entries" jq --raw-output --slurpfile list "$1" --from-file "$root/security/cve-list.jq" \
    | sort | { grep --invert-match --word-regexp --fixed-strings --file "$work/exceptions" || [ $? = 1 ]; } > "$work/rows"

  say "## Dependencies of the library: the CVE list" ""
  if [ ! -s "$work/rows" ]; then say "Nothing known."; return; fi
  say "$table" "|---|---|---|---|---|" "$(awk -F '\t' '{ printf "| %s | %s | %s | %s | %s |\n", $2, $3, $1, $4, $5 }' "$work/rows")"
  found
}

found() {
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
  cve-list) cve_list "$2" ;;
  images) images ;;
  *) echo "Use dependencies, cve-list or images" >&2; exit 2 ;;
esac
