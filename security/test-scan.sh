#!/usr/bin/env bash
# Tests scan.sh with a stand-in for the scanner, so nothing is downloaded or asked. From the root of the repository:
#   security/test-scan.sh
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
export WORK="$work" OSV_SCANNER="$work/scanner" GITHUB_STEP_SUMMARY="$work/summary"

# Answers with the file $WORK/answer and ends with the number in $WORK/status
cat > "$work/scanner" << 'END'
#!/usr/bin/env bash
echo "$*" >> "$WORK/calls"
while [ $# -gt 0 ]; do
  if [ "$1" = --output-file ]; then cp "$WORK/answer" "$2"; fi
  if [ "$1" = --lockfile ]; then cp "$2" "$WORK/asked"; fi
  shift
done
exit "$(cat "$WORK/status")"
END
chmod +x "$work/scanner"
list="$work/library.cdx.json"
cat > "$list" << 'END'
{"components": [{"group": "org.example", "name": "client", "version": "1.0.0"}, {"group": "org.example", "name": "a", "version": "1"},
                {"group": "org.example", "name": "b", "version": "1"}, {"group": "org.example", "name": "c", "version": "1"},
                {"group": "org.example", "name": "d", "version": "1"}]}
END
echo '{"components": []}' > "$work/empty.cdx.json"
cat > "$work/found" << 'END'
{"results": [{"source": {"path": "library.cdx.json", "type": "sbom"}, "packages": [
  {"package": {"name": "org.example:client", "version": "1.0.0", "ecosystem": "Maven"},
   "vulnerabilities": [
     {"id": "GHSA-aaaa", "affected": [{"package": {"name": "org.example:client"}, "ranges": [{"events": [{"introduced": "0"}, {"fixed": "1.0.1"}]}]}]},
     {"id": "GHSA-bbbb", "affected": [{"package": {"name": "org.example:other"}, "ranges": [{"events": [{"fixed": "9.9.9"}]}]}]}],
   "groups": [{"ids": ["GHSA-aaaa"], "aliases": ["CVE-2026-1", "GHSA-aaaa"], "max_severity": "9.8"},
              {"ids": ["GHSA-bbbb"], "max_severity": "7.5"}, {"ids": ["ALPINE-1"], "max_severity": ""}]}]}]}
END

run() {
  rm -f "$work/calls" "$work/summary"
  echo "$1" > "$work/status"
  shift
  security/scan.sh "$@" > "$work/log" 2>&1
}
fail() { echo "FAILED: $1"; cat "$work/log"; exit 1; }

echo '{"results": []}' > "$work/answer"
run 0 dependencies "$list" || fail "nothing found is a success"
grep -q "Nothing known" "$work/summary" || fail "the summary says that nothing is known"
cmp --silent "$list" "$work/asked" || fail "the scanner gets the list"
if run 0 dependencies "$work/empty.cdx.json"; then fail "an empty list is an error"; fi
if run 0 dependencies "$work/missing.cdx.json"; then fail "a missing list is an error"; fi
run 0 images || fail "images without vulnerabilities are a success"
[ "$(wc -l < "$work/calls")" -ge 8 ] || fail "every image of the library is scanned"
grep -q "| postgres:.* | 0 | 0 | 0 |" "$work/summary" || fail "an image without vulnerabilities has zeros"

cp "$work/found" "$work/answer"
if run 1 dependencies "$list"; then fail "a vulnerable dependency is an error"; fi
grep -qF "| org.example:client | 1.0.0 | CVE-2026-1, GHSA-aaaa | 9.8 | 1.0.1 |" "$work/summary" || fail "the table names the version with the fix"
grep -qF "| org.example:client | 1.0.0 | GHSA-bbbb | 7.5 |  |" "$work/summary" || fail "the fix of another package is not named"
run 1 images || fail "a vulnerable image is reported and is no error"
grep -q "| postgres:.* | 3 | 1 | 1 |" "$work/summary" || fail "the vulnerabilities of an image are counted by severity"

for status in 127 128; do
  if run "$status" dependencies "$list"; then fail "a scanner that ends with $status is an error"; fi
  if run "$status" images; then fail "a scanner that ends with $status is an error for images"; fi
done
if run 0; then fail "a call without an argument is an error"; fi

# One entry of the CVE list, for the package and the versions given
export CVE_LIST="$work/cve-list" CVE_LIST_MINIMUM=1
entry() {
  rm -rf "$CVE_LIST"
  mkdir -p "$CVE_LIST/cves/2026/1xxx"
  jq --null-input --argjson affected "$1" --arg state "${2:-PUBLISHED}" '{cveMetadata: {cveId: "CVE-2026-1000", state: $state},
    containers: {cna: {affected: [$affected]}, adp: [{metrics: [{cvssV3_1: {baseScore: 9.1}}]}]}}' > "$CVE_LIST/cves/2026/1xxx/CVE-2026-1000.json"
}
expect_found() { if run 0 cve-list "$list"; then fail "$1"; fi; grep -qF "| org.example:client | 1.0.0 | CVE-2026-1000 | 9.1 |" "$work/summary" || fail "$1"; }
expect_nothing() { run 0 cve-list "$list" || fail "$1"; grep -q "Nothing known" "$work/summary" || fail "$1"; }

entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "0", "lessThan": "1.0.1"}]}'
expect_found "a version below the fixed one is affected"
grep -qF "| 9.1 | 1.0.1 |" "$work/summary" || fail "the table of the CVE list names the version with the fix"
entry '{"packageURL": "pkg:maven/org.example/client?type=jar", "versions": [{"status": "affected", "version": "0.9", "lessThanOrEqual": "1.0"}]}'
expect_found "1.0 is the same version as 1.0.0, and the address of a package counts as its name"
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "1.0.0"}]}'
expect_found "a single version is affected"
entry '{"packageName": "org.example:client", "defaultStatus": "affected", "versions": [{"status": "unaffected", "version": "1.0.1", "lessThan": "*"}]}'
expect_found "every version is affected that is not named as unaffected"
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "0", "lessThan": "1.0.0"}]}'
expect_nothing "the fixed version is not affected"
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "1.0.1", "lessThan": "1.10.0"}]}'
expect_nothing "a version before the first affected one is not affected"
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "0", "lessThan": "1.0.0-rc2"}]}'
expect_nothing "a release is newer than its candidates"
entry '{"packageName": "org.example:client-extra", "versions": [{"status": "affected", "version": "0", "lessThan": "9"}]}'
expect_nothing "another package with a longer name does not count"
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "0", "lessThan": "9"}]}' REJECTED
expect_nothing "a rejected entry does not count"
rm "$CVE_LIST/cves/2026/1xxx/CVE-2026-1000.json"
if run 0 cve-list "$list"; then fail "an empty CVE list is an error"; fi
if run 0 cve-list "$work/empty.cdx.json"; then fail "a list without components is an error for the CVE list"; fi

# The exceptions, in a copy of the scripts
mkdir "$work/copy"
cp -R security "$work/copy"
exception() { printf '[[IgnoredVulns]]\nid = "CVE-2026-1000"\nignoreUntil = %s\nreason = "test"\n' "$1" > "$work/copy/security/osv-scanner.toml"; }
entry '{"packageName": "org.example:client", "versions": [{"status": "affected", "version": "0", "lessThan": "9"}]}'
exception 9999-12-31
"$work/copy/security/scan.sh" cve-list "$list" > "$work/log" 2>&1 || fail "an exception counts until its date"
exception 2026-01-01
if "$work/copy/security/scan.sh" cve-list "$list" > "$work/log" 2>&1; then fail "an exception ends with its date"; fi
echo "All rules hold"
