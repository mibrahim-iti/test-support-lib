# 29. The build of a release has no secrets

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

One job built, tested, signed and sent a release. Maven signed, so the key and its passphrase were in the environment of the build, where every plugin, test
and test dependency can read them. The token for Maven Central came in a later step on the same machine, which an earlier step can change. Renovate merges
small updates by itself after three days. A harmful version of one plugin could have waited in the build until the next release and then sent the key and
the token away. With both, somebody else can publish a version under this name. A security review found it on 25 December 2026; nothing of the kind has
happened.

## Decision

- The job `bundle` builds, tests and packs without any secret. Maven no longer signs.
- The job `sign` takes over the bundle, signs it with `gpg`, checks it and sends it. It runs only the scripts of this repository and actions of GitHub, and
  it is the only one that uses the environment `maven-central`.
- A release does not restore the Maven cache, because the cache holds what the plugins and tests of earlier builds left behind. A trial does the same.
- The version comes from a job that runs code of others. Each script that uses it accepts only three numbers, and no workflow puts it into a command.
- Every action is pinned to a commit. Renovate proposes the next one.

## Options considered

- Signing in Maven with the plugins pinned and checked by hand: it is the whole build that would have to be checked, for each update.
- A second person who approves each release: there is one maintainer. It would also not show what a plugin does.
- An attestation of GitHub that says which run built the files: useful for whoever checks it, but it does not protect the key. It can still come.

## Consequences

- A harmful plugin can no longer take the key or the token. It could still change the library that it builds. Against that there are the three days before an
  update, the review of the versions that Renovate does not merge, and the button on Central.
- A release takes some minutes longer and asks Maven Central for more. When Central answers with 429, the job has to run again.
- `release/test-sign-bundle.sh` tests the signing with a small bundle and a throwaway key, and each trial does it with the real one.
