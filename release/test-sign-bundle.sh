#!/usr/bin/env bash
# Tests sign-bundle.sh and check-bundle.sh with a small bundle and a throwaway key, and require-version.sh. From the root of the repository:
#   release/test-sign-bundle.sh
set -euo pipefail

work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
fail() { echo "FAILED: $1"; cat "$work/log"; exit 1; }

export GNUPGHOME="$work/home" MAVEN_GPG_PASSPHRASE="two words"
mkdir -m 700 "$GNUPGHOME"
gpg --batch --quiet --passphrase "$MAVEN_GPG_PASSPHRASE" --quick-generate-key "Test <test@example.com>" rsa3072 sign 1d 2> /dev/null
MAVEN_GPG_KEY=$(gpg --batch --pinentry-mode loopback --passphrase "$MAVEN_GPG_PASSPHRASE" --armor --export-secret-keys test@example.com)
export MAVEN_GPG_KEY

# The files that Maven packs, with checksums and without signatures
parent="$work/bundle/io/github/mibrahim-iti/test-support-lib-parent/1.2.3"
library="$work/bundle/io/github/mibrahim-iti/test-support-lib-containers/1.2.3"
mkdir -p "$parent" "$library" "$work/registry"
echo "<project/>" | tee "$parent/test-support-lib-parent-1.2.3.pom" > "$library/test-support-lib-containers-1.2.3.pom"
touch "$work/registry/ContainerRegistry.java" "$work/registry/ContainerRegistry.html"
(cd "$work" && zip -q "$library/test-support-lib-containers-1.2.3-sources.jar" registry/ContainerRegistry.java)
(cd "$work" && zip -q "$library/test-support-lib-containers-1.2.3-javadoc.jar" registry/ContainerRegistry.html)
cp "$library/test-support-lib-containers-1.2.3-sources.jar" "$library/test-support-lib-containers-1.2.3.jar"
pack() {
  find "$work/bundle" -type f \( -name '*.md5' -o -name '*.sha1' \) -delete
  find "$work/bundle" -type f | while read -r file; do
    md5sum "$file" | cut -d ' ' -f 1 > "$file.md5"
    sha1sum "$file" | cut -d ' ' -f 1 > "$file.sha1"
  done
  rm -f "$work/unsigned.zip"
  (cd "$work/bundle" && zip -q -r "$work/unsigned.zip" .)
}
sign_and_check() {
  release/sign-bundle.sh "$work/unsigned.zip" "$work/new/signed.zip" > "$work/log" 2>&1 &&
    release/check-bundle.sh "$1" "$work/new/signed.zip" >> "$work/log" 2>&1
}

pack
sign_and_check 1.2.3 || fail "a complete bundle is signed and passes the check"
if release/check-bundle.sh 1.2.3 "$work/unsigned.zip" > "$work/log" 2>&1; then fail "a bundle without signatures does not pass"; fi
if release/sign-bundle.sh "$work/new/signed.zip" "$work/twice.zip" > "$work/log" 2>&1; then fail "a bundle with signatures is not signed again"; fi
if MAVEN_GPG_PASSPHRASE=wrong release/sign-bundle.sh "$work/unsigned.zip" "$work/wrong.zip" > "$work/log" 2>&1; then fail "a wrong passphrase is an error"; fi
[ ! -e "$work/wrong.zip" ] || fail "a wrong passphrase leaves no bundle"

echo surprise > "$library/surprise.txt"
pack
if sign_and_check 1.2.3; then fail "a file that nobody expects does not pass, although it is signed"; fi

# shellcheck disable=SC2016
for version in '' 1.2 1.2.3.4 1.2.3-SNAPSHOT '1.2.3$(id)' '1.2.3;id' ' 1.2.3' $'1.2.3\nid' ../1.2.3; do
  if release/require-version.sh "$version" > "$work/log" 2>&1; then fail "not a version: $version"; fi
  if CENTRAL_URL=http://localhost:1 release/upload.sh "$version" "$work/unsigned.zip" > "$work/log" 2>&1; then fail "nothing is sent for: $version"; fi
  grep -q "Not a version of three numbers" "$work/log" || fail "the version is checked before anything is sent: $version"
done
release/require-version.sh 10.20.30 > "$work/log" 2>&1 || fail "10.20.30 is a version"
echo "All rules hold"
