#!/usr/bin/env bash
# Looks at the last days of the Maven Central token and of the signing key, which are the variables CENTRAL_TOKEN_EXPIRES and GPG_KEY_EXPIRES (2027-12-31).
#   release/expiry.sh remind   opens an issue for each that ends within two weeks, unless one is open already
#   release/expiry.sh release  warns about the same, and stops when one has ended
# TODAY replaces the date of today in a test.
set -euo pipefail

mode="$1"
notice=14
today=$(date --utc --date "${TODAY:-today}" +%s)
guide="https://github.com/${GITHUB_REPOSITORY:-}/blob/main/docs/releasing.md#renewing-the-token-and-the-key"
stop=0

remind() {
  open=$(gh issue list --repo "$GITHUB_REPOSITORY" --state open --limit 200 --json title --jq '.[].title')
  if grep -qxF "$1" <<< "$open"; then echo "The issue is already open: $1"; return; fi
  gh issue create --repo "$GITHUB_REPOSITORY" --assignee "$GITHUB_REPOSITORY_OWNER" --title "$1" --body "$2"
}

check() {
  local what="$1" variable="$2" end="$3" days
  if ! [[ "$end" =~ ^[0-9]{4}-[0-9]{2}-[0-9]{2}$ ]] || ! date --utc --date "$end" > /dev/null 2>&1; then
    echo "The variable $variable has to be a date such as 2027-12-31, it is: ${end:-empty}" >&2
    stop=1
    return
  fi
  days=$((($(date --utc --date "$end" +%s) - today) / 86400))
  echo "$what: last day $end, $days days left"
  if [ "$days" -gt "$notice" ]; then return; fi
  case "$mode" in
    remind) remind "Renew the $what" "Its last day is $end. Without a new one the next release fails. [How to renew it]($guide), and close this issue afterwards." ;;
    release)
      echo "::warning::The last day of the $what is $end. How to renew it: $guide"
      if [ "$days" -lt 0 ]; then stop=1; fi
      ;;
    *) echo "Unknown mode $mode, known are remind and release" >&2; exit 1 ;;
  esac
}

check "Maven Central token" CENTRAL_TOKEN_EXPIRES "${CENTRAL_TOKEN_EXPIRES:-}"
check "signing key" GPG_KEY_EXPIRES "${GPG_KEY_EXPIRES:-}"
exit "$stop"
