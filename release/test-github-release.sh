#!/usr/bin/env bash
# Tests github-release.sh with stand-ins for curl and gh, so nothing is asked or made. From the root of the repository:
#   release/test-github-release.sh
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"
export WORK="$work" PATH="$work/bin:$PATH" GITHUB_REPOSITORY=owner/repo GITHUB_SHA=abc PAUSE=0 ATTEMPTS=3

# Central has the version from the call number in $work/there-at on
cat > "$work/bin/curl" << 'END'
#!/usr/bin/env bash
echo call >> "$WORK/calls"
if [ "$(wc -l < "$WORK/calls")" -ge "$(cat "$WORK/there-at")" ]; then printf 200; else printf 404; fi
END
cat > "$work/bin/gh" << 'END'
#!/usr/bin/env bash
case "$1 $2" in
  "release view") [ -e "$WORK/exists" ] ;;
  "release create") printf '%s\n' "$@" > "$WORK/created" ;;
  api*) printf '%s\n' "## What's Changed" "* Add @EnableKms and \`@EnableSqs\` by @someone in https://example.com/1" "* Fix me@example.com by @other in https://example.com/2" ;;
esac
END
chmod +x "$work"/bin/*

run() {
  rm -f "$work/calls" "$work/created"
  echo "$1" > "$work/there-at"
  release/github-release.sh 1.1.0 > "$work/log" 2>&1
}
fail() { echo "FAILED: $1"; cat "$work/log"; exit 1; }

run 2 || fail "a version that gets to Central gets a release"
grep -qx v1.1.0 "$work/created" || fail "the tag has the version"
grep -qx abc "$work/created" || fail "the tag is on the commit that was released"
# shellcheck disable=SC2016
grep -qxF '* Add `@EnableKms` and `@EnableSqs` by @someone in https://example.com/1' "$work/created" || fail "an annotation in a title is code"
grep -qxF '* Fix me@example.com by @other in https://example.com/2' "$work/created" || fail "other titles stay as they are"

if run 9; then fail "a version that never gets to Central is an error"; fi
[ ! -e "$work/created" ] || fail "a version that never gets to Central gets no release"

touch "$work/exists"
run 1 || fail "a second run is no error"
[ ! -e "$work/created" ] || fail "a second run makes no second release"
echo "All rules hold"
