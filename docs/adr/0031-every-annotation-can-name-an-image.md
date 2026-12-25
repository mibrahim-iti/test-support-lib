# 31. Every shortcut annotation can name an image

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

[Record 22](0022-a-project-chooses-its-images.md) lets a project choose the image of every container, for the whole project or for one run. For a single test
only `@EnablePostgres` could name one, and `@EnableMySql` after it. The other containers have versions that differ between projects as well: Redis 7 and 8, or a
Kafka that is a year behind.

## Decision

- Every shortcut annotation has the element `image`, as in `@EnableRedis(image = "redis:7.4.1")`. It wins over every setting, the way record 22 says.
- One emulator serves all AWS services. The image of one AWS annotation counts for the others of the same test, and two different ones fail the test. A
  `@Nested` class cannot name another one than the emulator that runs.
- One rule reads the image of whichever shortcut annotation there is. A new container type needs no change there.
- The image comes from a shortcut annotation of the library. An annotation of a project can carry `@EnableRedis(image = "...")`, or hand an element of its own
  on to it with `@AliasFor` of Spring. What an annotation around `@EnableTestContainers` calls `image` can be something else and does not count.

## Options considered

- An `image` on `@EnableTestContainers`: still no, because it lists several types. A shortcut next to it can name the image of one.
- One annotation for all, such as `@ContainerImage(type = REDIS, image = "...")`: a second annotation that has to match the first one.
- No `image` on the AWS annotations: a test of a newer emulator would need a setting for the whole project.

## Consequences

- A new shortcut annotation needs the element; `ShortcutAnnotationsTest` fails without it.
- The build runs older versions of PostgreSQL, MySQL, Redis, Kafka, WireMock, Artemis and the emulator. It does not run every version somebody can choose.
