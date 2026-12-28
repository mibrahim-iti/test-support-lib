# 6. Images are pinned, Renovate proposes updates

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

Container images were referenced without a version, or with `latest`. A new release of an image could break the tests of every service that uses the
library, on a day nobody changed anything.

## Decision

- Every image has a fixed version in the `ContainerImage` enum, the only place to change for an upgrade.
- Renovate proposes updates of images, dependencies and GitHub Actions as pull requests, once a week, three days after a release at the earliest.
- Minor and patch updates merge by themselves once the build is green. Major updates, `0.x` versions and the AWS emulator wait for a person.

- Renovate looks up Maven versions in Google's mirror of Maven Central. Maven Central refuses many requests of the servers that all users of the hosted
  Renovate share, and until this change Renovate had not opened a single pull request here. Mend plans a proxy of its own for early 2027; the rule can go
  then.

## Options considered

- No pinning: no work, and no protection.
- Pinning without automation: safe, but the versions go stale.
- Dependabot: cannot read versions out of a Java enum; Renovate can, with a regular expression.

## Consequences

- An update is a pull request that the whole build checks: both architectures and the consumer projects.
- The image table in the README repeats the versions of the enum. It was kept by hand until Valkey 9.2.2, and that update left it behind. Now Renovate changes
  both, and a test compares them.
- Automatic merging is only as safe as the tests: for PostgreSQL, Redis and Valkey they prove that the container starts and answers a simple request.
