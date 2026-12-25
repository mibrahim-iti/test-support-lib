#!/usr/bin/env bash
# Waits until a version can be downloaded from Maven Central and then makes the release on GitHub, with its tag. A version that is dropped on Central gets
# neither. GITHUB_REPOSITORY and GITHUB_SHA say what is released, GH_TOKEN allows it.
#   release/github-release.sh <version>
set -euo pipefail

version="$1"
"$(dirname "$0")/require-version.sh" "$version"
pom="https://repo.maven.apache.org/maven2/io/github/mibrahim-iti/test-support-lib-containers/$version/test-support-lib-containers-$version.pom"

on_central() {
  [ "$(curl --silent --location --output /dev/null --write-out '%{http_code}' "$pom")" = 200 ]
}

# GitHub takes an annotation in the title of a pull request, such as @EnableSqs, for the name of a person and would name that person in the release. As code
# it is left alone. The author stands after the title and stays a name.
notes() {
  gh api "repos/$GITHUB_REPOSITORY/releases/generate-notes" --field tag_name="v$version" --field target_commitish="$GITHUB_SHA" --jq .body |
    perl -pe 'if (/^(\* )(.*)( by \@\S+ in \S+)$/) { my ($star, $title, $author) = ($1, $2, $3); $title =~ s/(?<![`\w])(\@\w+)/`$1`/g; $_ = "$star$title$author\n" }'
}

if gh release view "v$version" --repo "$GITHUB_REPOSITORY" > /dev/null 2>&1; then echo "The release v$version is already there"; exit; fi

for _ in $(seq "${ATTEMPTS:-66}"); do
  if on_central; then
    text=$(notes)
    gh release create "v$version" --repo "$GITHUB_REPOSITORY" --target "$GITHUB_SHA" --title "$version" --notes "$text" --latest
    exit
  fi
  echo "Version $version is not on Maven Central yet"
  sleep "${PAUSE:-300}"
done
echo "Version $version did not get to Maven Central in time. Once it is there, run this job again. If it was dropped, there is nothing left to do" >&2
exit 1
