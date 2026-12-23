# 7. The build runs on amd64 and on arm64

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

CI ran on amd64 only. Developers work on Apple Silicon. A container image that exists for amd64 only passed CI and failed on a developer machine with
"no matching manifest for linux/arm64/v8". The image was `wiremock/wiremock:3.13.2-alpine`.

## Decision

The build job runs on `ubuntu-latest` and on `ubuntu-24.04-arm`. The WireMock image is `wiremock/wiremock:3.13.2`, which exists for both.

## Options considered

- Check the manifest of every image in a script: cheaper, but it only proves that an image exists for arm64, not that it starts.
- Run the whole build on arm64: proves that every container starts and that every test passes there.

## Consequences

- An image without an arm64 build fails the pull request that introduces it, including a pull request from Renovate.
- The amd64 job keeps the name `verify`, which the rule that protects `main` asks for. `verify-arm64` was made a
  required check later.
- The build takes two runners instead of one.
