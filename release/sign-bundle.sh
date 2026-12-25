#!/usr/bin/env bash
# Signs the files of a bundle and packs them again. It runs in a job of its own, where nothing but this repository and gpg can see the key.
# MAVEN_GPG_KEY and MAVEN_GPG_PASSPHRASE hold the key.
#   release/sign-bundle.sh <bundle without signatures> <signed bundle>
set -euo pipefail

signed="$(realpath --canonicalize-missing "$2")"
files=$(mktemp -d)
GNUPGHOME=$(mktemp -d)
export GNUPGHOME
trap 'rm -rf "$files" "$GNUPGHOME"' EXIT

unzip -q "$1" -d "$files"
gpg --batch --quiet --pinentry-mode loopback --passphrase-file <(printf '%s' "${MAVEN_GPG_PASSPHRASE:-}") --import <<< "$MAVEN_GPG_KEY"
cd "$files"
if [ -n "$(find . -name '*.asc' -print -quit)" ]; then echo "The bundle has signatures already" >&2; exit 1; fi
while IFS= read -r -d '' file; do
  # The passphrase goes in through a file descriptor, because the arguments of a program can be seen by others on the machine
  gpg --batch --quiet --pinentry-mode loopback --passphrase-file <(printf '%s' "${MAVEN_GPG_PASSPHRASE:-}") --armor --detach-sign "$file"
done < <(find . -type f ! -name '*.md5' ! -name '*.sha*' -print0)

mkdir -p "$(dirname "$signed")"
rm -f "$signed"
zip -q -r "$signed" .
