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

## Options considered

- No pinning: no work, and no protection.
- Pinning without automation: safe, but the versions go stale.
- Dependabot: cannot read versions out of a Java enum; Renovate can, with a regular expression.

## Consequences

- An update is a pull request that the whole build checks: both architectures and both consumer projects.
- The image table in the README is written by hand and can be behind the enum.
- Automatic merging is only as safe as the tests: for PostgreSQL, Redis and Valkey they prove that the container starts and answers a simple request.
