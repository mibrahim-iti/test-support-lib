#!/usr/bin/env bash
# Proves next-version.sh on the library itself: installs it as release 9.0.0 into the local Maven repository, changes one thing at a time and looks at the
# version that comes out. It works on a copy and puts the local repository back. From the root of the repository:
#   release/test-next-version.sh
set -euo pipefail

copy=$(mktemp -d)
installed="$HOME/.m2/repository/io/github/mibrahim-iti"
kept="$copy/installed-before"
# shellcheck disable=SC2329 # the trap below calls it
put_back() {
  rm -rf "$installed"
  if [ -d "$kept" ]; then mv "$kept" "$installed"; fi
  rm -rf "$copy"
}
trap put_back EXIT
if [ -d "$installed" ]; then mv "$installed" "$kept"; fi

git ls-files -z | xargs -0 cp --parents --target-directory="$copy"
cd "$copy"
git init --quiet .
git add .
git -c user.name=test -c user.email=test@example.com commit --quiet --message start

sources=test-support-lib-containers/src/main/java/io/github/mibrahimiti/containers
failed=0
expect() {
  version=$(LAST_RELEASE=9.0.0 release/next-version.sh "$2" 2> log.txt) || version="an error"
  if [ "$version" = "$1" ]; then
    echo "ok: $3 gives $version"
  else
    echo "WRONG: $3 gives $version, not $1"
    cat log.txt
    failed=1
  fi
  git checkout --quiet .
}

# Replaces one text and makes sure that it was there, so a change of the library cannot turn a case into "nothing changed"
change() {
  grep -q "$2" "$sources/$1" || { echo "The test looks for \"$2\", which is not in $1 any more"; exit 1; }
  sed -i "s/$2/$3/" "$sources/$1"
}

version=$(LAST_RELEASE="" release/next-version.sh 2> log.txt)
if [ "$version" = 1.0.0 ]; then echo "ok: the first release gives $version"; else echo "WRONG: the first release gives $version, not 1.0.0"; failed=1; fi

release/set-version.sh 9.0.0
mvn --batch-mode --no-transfer-progress install -Dmaven.test.skip=true -Dspotbugs.skip=true -Dmaven.javadoc.skip=true > log.txt || { cat log.txt; exit 1; }
git checkout --quiet .

expect 9.0.1 patch "no change"

change internal/common/ParallelRunner.java 'startThread' 'startDaemonThread'
change internal/common/ParallelRunner.java 'private ParallelRunner() {' 'public static void added() {\n  }\n\n  private ParallelRunner() {'
expect 9.0.1 patch "a change in an internal class"

change registry/ContainerRegistry.java '  public static boolean isEnabled(' \
  '  public static String added() {\n    return "";\n  }\n\n  public static boolean isEnabled('
expect 9.1.0 patch "a new public method"

change annotations/http/WireMockStub.java '  int status() default 200;' '  String added() default "";\n\n  int status() default 200;'
expect 9.1.0 patch "a new element of an annotation"

change registry/ContainerRegistry.java 'getCognito()' 'getUserPool()'
expect 10.0.0 patch "a renamed public method"

change annotations/http/WireMockStub.java 'String path() default "\/"' 'String[] path() default "\/"'
change internal/services/WireMockStubManager.java '\.path()' '.path()[0]'
change registry/WireMockRequests.java '\.path()' '.path()[0]'
expect 10.0.0 patch "another type of an annotation element"

expect 9.1.0 minor "no change, raised by hand to a minor version"

change registry/ContainerRegistry.java 'getCognito()' 'getUserPool()'
expect 10.0.0 minor "a renamed public method, although a minor version was asked for"

exit "$failed"
