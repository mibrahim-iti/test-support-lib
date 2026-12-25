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
# Only the optional spring-context brings spring-beans. It also needs both, which comes with the library through client
cat > "$list" << 'END'
{"metadata": {"component": {"bom-ref": "library"}},
 "components": [{"name": "client", "bom-ref": "client", "scope": "required"}, {"name": "both", "bom-ref": "both"},
                {"name": "spring-context", "bom-ref": "context", "scope": "optional"}, {"name": "spring-beans", "bom-ref": "beans", "scope": "required"}],
 "dependencies": [{"ref": "library", "dependsOn": ["client", "context"]}, {"ref": "client", "dependsOn": ["both"]}, {"ref": "both", "dependsOn": ["client"]},
                  {"ref": "context", "dependsOn": ["beans", "both"]}, {"ref": "beans"}]}
END
echo '{"metadata": {"component": {"bom-ref": "library"}}, "components": [], "dependencies": []}' > "$work/empty.cdx.json"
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
[ "$(jq --raw-output '[.components[].name] | join(" ")' "$work/asked")" = "client both" ] || fail "an optional dependency is left out with what only it brings"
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
echo "All rules hold"
