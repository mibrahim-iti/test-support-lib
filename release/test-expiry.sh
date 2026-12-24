#!/usr/bin/env bash
# Tests expiry.sh with a stand-in for gh, so no issue is opened. From the root of the repository:
#   release/test-expiry.sh
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
mkdir "$work/bin"
export WORK="$work" PATH="$work/bin:$PATH" GITHUB_REPOSITORY=owner/repo GITHUB_REPOSITORY_OWNER=owner
export CENTRAL_TOKEN_EXPIRES=2027-12-31 GPG_KEY_EXPIRES=2028-12-22

cat > "$work/bin/gh" << 'END'
#!/usr/bin/env bash
case "$1 $2" in
  "issue list") cat "$WORK/open" ;;
  "issue create") printf '%s\n' "$@" >> "$WORK/created" ;;
esac
END
chmod +x "$work/bin/gh"

run() {
  : > "$work/created"
  TODAY="$1" release/expiry.sh "$2" > "$work/log" 2>&1
}
fail() { echo "FAILED: $1"; cat "$work/log" "$work/created"; exit 1; }
opened() { grep -cx 'create' "$work/created" || true; }

: > "$work/open"
run 2027-12-16 remind || fail "15 days before is no error"
[ "$(opened)" = 0 ] || fail "15 days before opens no issue"
run 2027-12-17 remind || fail "14 days before is no error"
[ "$(opened)" = 1 ] || fail "14 days before opens one issue"
grep -qx "Renew the Maven Central token" "$work/created" || fail "the issue names what ends"
run 2028-12-20 remind || fail "both close to their end is no error"
[ "$(opened)" = 2 ] || fail "the token and the key get an issue each"

echo "Renew the Maven Central token" > "$work/open"
run 2027-12-20 remind || fail "an open issue is no error"
[ "$(opened)" = 0 ] || fail "an open issue is not opened again"

run 2027-12-31 release || fail "a release on the last day goes on"
grep -q '::warning::.*Maven Central token' "$work/log" || fail "a release close to the end warns"
run 2027-06-01 release || fail "a release long before the end goes on"
if grep -q '::warning::' "$work/log"; then fail "a release long before the end does not warn"; fi
if run 2028-01-01 release; then fail "a release after the last day stops"; fi

if CENTRAL_TOKEN_EXPIRES='' run 2027-06-01 remind; then fail "a missing date is an error"; fi
if CENTRAL_TOKEN_EXPIRES=2027-13-31 run 2027-06-01 remind; then fail "a date that does not exist is an error"; fi
echo "All rules hold"
