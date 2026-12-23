# 4. Containers start side by side on virtual threads

- **Status:** Accepted, but no longer on virtual threads: see [record 18](0018-java-17-and-junit-5.md)
- **Date:** 2026-12-22

## Context

A test that needs several containers waited for the sum of their start times, because the containers started one after another.

## Decision

`DockerContainersManager.init` collects the starts and hands them to `ParallelRunner`, which runs each on a virtual thread of its own and returns when all
have ended. A failed start is reported as an `IllegalStateException` with the failure as its cause.

## Options considered

- Sequential start: simplest, slowest.
- Platform threads: the same gain for the few containers a test starts, but a pool to size and to shut down.
- Virtual threads: the standard tool on Java 25 for waiting on several slow things.
- `Startables.deepStart` of Testcontainers: starts containers in parallel, but registering a container and setting its properties would stay separate.

## Consequences

- A start that fails no longer stops the starts after it. The others finish, then the failure is reported; cleanup stops them as before.
- The gain comes from starting in parallel. That the threads are virtual adds nothing measurable, because the Docker client makes native calls.
- Shared state that the starts touch must stay safe for concurrent use: the registry and the system properties are.

## Evidence

Measured in CI on 22 December 2026, test classes that start several containers:

| Test class                                 | Before | After, first run | After, second run |
|--------------------------------------------|--------|------------------|-------------------|
| `ContainersIntegrationJunitClassLevelTest` | 6.5 s  | 5.1 s            | 4.3 s             |
| `ContainersIntegrationTest`                | 7.6 s  | 6.4 s            | 5.2 s             |

Classes with a single container did not change beyond noise. The runs were on different machines, so the figures are rough.
