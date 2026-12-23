# 21. The public names before the first release

- **Status:** Accepted
- **Date:** 2026-12-23

The records before this one use the old names.

## Context

With `1.0.0` every public name becomes a promise. Several names came from the first version of the library and no longer said what they stand for.
`@EnablePostgresOnlyTest` was the clearest case: since [record 11](0011-enabling-annotations-add-up.md) it can stand next to `@EnableWireMockOnlyTest`, and
then both containers start.

## Decision

| Before                                                                | Now                                 |
|-----------------------------------------------------------------------|-------------------------------------|
| `@EnablePostgresOnlyTest`, and the same for the other types           | `@EnablePostgres`                   |
| `@EnableDynamodbOnlyTest`                                             | `@EnableDynamoDb`                   |
| `@WireMockConfig`                                                     | `@WireMockStub`                     |
| `AnnotationConfigRegistry.verifyRequests()`                           | `WireMockRequests.verify()`         |
| `SelectiveContainersListener`                                         | `ContainersTestExecutionListener`   |
| `@EnableTestContainers(wireMockConfig = ...)`                         | `@WireMockStub` next to it          |
| `ContainerType.setOf()` and `awsServices()`                           | Internal                            |
| `spring.redis.host` and `spring.redis.port`                           | Gone, they were for Spring Boot 2   |
| `ContainerRegistry.get(ContainerType.REDIS)`, and the same for Valkey | Also `getRedis()` and `getValkey()` |

The names of the properties are part of the promise as well, although no comparison of the API can see them.

## Options considered

- Keeping the old names next to the new ones as deprecated: nothing was released, so there is nobody to protect, and two names for one thing confuse.
- Another name for `@EnableTestContainers`, because it looks like `@Testcontainers` of Testcontainers: it says what it does, and its package tells them apart.
- Packages by topic in place of `enums`, `exceptions` and `common`: a matter of taste, and it changes nothing for a user who lets the IDE import.

## Consequences

- A project that uses the library already has to rename once more, together with the change of [record 19](0019-names-for-maven-central.md).
- There is one way to declare a stub.
