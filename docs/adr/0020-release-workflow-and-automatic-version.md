# 20. A release is started by hand and finds its own version

- **Status:** Accepted
- **Date:** 2026-12-23

## Context

The library goes to Maven Central, where a published version can never be changed or removed. A user relies on the version number: a new major version says that
something may break. A number chosen by hand is easily wrong, because nobody reads the whole difference between two releases.

## Decision

- The workflow "Release" is started by hand. It compares the public API of [record 16](0016-public-api-and-internal-classes.md) with the last release and
  raises the version accordingly. A person can ask for a higher step, not for a lower one.
- A trial makes the same bundle with a throwaway key and stops before the upload. It also runs on pull requests that change the release.
- The bundle is checked before it is sent. Central then checks it as well and holds it; a person publishes it there.
- The version is not committed. The poms on `main` keep `-SNAPSHOT`, and the workflow writes the version into its own copy.
- The release on GitHub is a draft. Publishing the draft makes the tag, so a version that is dropped on Central leaves no tag.
- The secrets are in the environment `maven-central`, which only the job that signs and sends can use, and only in the mode `release`.

[Releasing](../releasing.md) has the steps.

## Options considered

- A release for every merge: Renovate merges updates by itself, and each would become a version that can never be removed.
- `semver-check` for the comparison: chosen. An added method is a minor version, a removed one a major version, and so is a newer Java.
- `japicmp`: better known and with a finer comparison, but it counts a new method in a class as a patch.
- The version from commit messages, as with Conventional Commits: it relies on everybody labelling every change correctly.
- The upload by the Maven plugin of Central: it would send the bundle before it could be checked.

## Consequences

- The comparison sees the API and not the behaviour. [Releasing](../releasing.md#how-the-version-is-found) lists what a person has to look for.
- The sources at the tag still say `-SNAPSHOT`; the poms on Central have the version.
- The upload itself is the one step that a trial cannot prove.
- Two clicks after the workflow, on Central and on GitHub, are left to a person on purpose.
