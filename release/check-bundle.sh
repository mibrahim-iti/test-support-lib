#!/usr/bin/env bash
# Checks the bundle before it goes to Maven Central: every file that Central asks for is there, every signature is good and nothing says SNAPSHOT.
# MAVEN_GPG_KEY and MAVEN_GPG_PASSPHRASE hold the key the bundle was signed with.
#   release/check-bundle.sh <version> <bundle>
set -euo pipefail

version="$1"
"$(dirname "$0")/require-version.sh" "$version"
files=$(mktemp -d)
unzip -q "$2" -d "$files"
GNUPGHOME=$(mktemp -d)
export GNUPGHOME
gpg --batch --quiet --pinentry-mode loopback --passphrase "${MAVEN_GPG_PASSPHRASE:-}" --import <<< "$MAVEN_GPG_KEY"

cd "$files/io/github/mibrahim-iti"
library="test-support-lib-containers/$version/test-support-lib-containers-$version"
expected="test-support-lib-parent/$version/test-support-lib-parent-$version.pom $library.pom $library.jar $library-sources.jar $library-javadoc.jar"
for file in $expected; do
  for part in "$file" "$file.asc" "$file.md5" "$file.sha1"; do
    if [ ! -s "$part" ]; then echo "Missing in the bundle: $part" >&2; exit 1; fi
  done
  gpg --batch --quiet --verify "$file.asc" "$file" 2>> "$GNUPGHOME/log" || { cat "$GNUPGHOME/log" >&2; echo "Bad signature: $file" >&2; exit 1; }
  echo "$(cut -d ' ' -f 1 "$file.sha1")  $file" | sha1sum --check --quiet
done
if grep -r --include='*.pom' SNAPSHOT .; then echo "A pom still says SNAPSHOT" >&2; exit 1; fi
sources=$(unzip -l "$library-sources.jar")
javadoc=$(unzip -l "$library-javadoc.jar")
if ! grep -q 'registry/ContainerRegistry.java' <<< "$sources"; then echo "The jar with the sources has no sources" >&2; exit 1; fi
if ! grep -q 'registry/ContainerRegistry.html' <<< "$javadoc"; then echo "The jar with the Javadoc has no Javadoc" >&2; exit 1; fi
if grep -q 'containers/internal/' <<< "$javadoc"; then echo "The Javadoc shows the internal package" >&2; exit 1; fi
others=$(find . -type f ! -name '*.asc' ! -name '*.md5' ! -name '*.sha*' -printf '%P\n' | grep -vxF -f <(tr ' ' '\n' <<< "$expected") || true)
if [ -n "$others" ]; then echo "Not expected in the bundle: $others" >&2; exit 1; fi
echo "The bundle is complete and its signatures are good:"
tr ' ' '\n' <<< "$expected"
