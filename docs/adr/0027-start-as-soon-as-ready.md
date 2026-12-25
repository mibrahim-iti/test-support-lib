# 27. A container counts as started as soon as it is ready

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

In the load test each start and stop of a container took about one and a half seconds. Part of that was waiting for nothing. Testcontainers asks an HTTP
address once per second, and all containers of a JVM share that limit. It checks a port by running a shell inside the container. For Artemis it waits for
the web console, which starts after the broker. And the library stopped its containers one after the other.

## Decision

- WireMock and the AWS emulator are asked twenty times per second, each with a limit of its own.
- Redis and Valkey are ready when their log says "Ready to accept connections".
- Artemis is ready when its log says that the server is active, code `AMQ221007`.
- Containers stop side by side, as they start.
- The JVM of WireMock uses only the quick compiler and the simplest garbage collector.
- The workflow "Start times" compares every change of the library with `main`.

## Options considered

- PostgreSQL and MySQL without waiting for the disk, or with their data in memory: 2 to 8 percent faster, see below. Not worth settings that differ from
  the image, and data in memory can run out of it.
- MySQL without its binary log: the fastest variant, but an application can read that log.
- A quick JVM for Artemis: it does not start with these options, because the image brings a garbage collector of its own.
- An image with a database that is set up already: it would save most of the start of MySQL, and needs an image per version that somebody builds and keeps.
- Stopping in the background while the next test class starts: a container could then be left when the JVM ends.

## Consequences

- A test that uses the web console of Artemis right after the start has to wait for it itself.
- An image of a project has to write the same line to its log. Redis, Valkey and Artemis have done so for many versions.
- Keeping the containers still saves much more than any of this, see [record 13](0013-kept-containers.md).

## Evidence

Measured in CI on 25 December 2026 on one machine, the middle of seven rounds, in milliseconds. The last two decisions, on Artemis and on the JVM of
WireMock, came after this table.

| Containers                       | Start before | Start after | Stop before | Stop after |
|----------------------------------|--------------|-------------|-------------|------------|
| AWS emulator                     | 885          | 273         | 119         | 121        |
| WireMock                         | 1884         | 1183        | 124         | 133        |
| Redis                            | 263          | 247         | 108         | 111        |
| Valkey                           | 232          | 207         | 111         | 114        |
| PostgreSQL                       | 1513         | 1510        | 226         | 230        |
| Kafka                            | 571          | 572         | 135         | 137        |
| Artemis                          | 3954         | 3944        | 282         | 283        |
| MySQL                            | 7318         | 7430        | 185         | 187        |
| PostgreSQL, Redis, SQS, WireMock | 2446         | 2254        | 569         | 384        |

Settings that were tried, the middle of five rounds:

| Setting                                        | Start |
|------------------------------------------------|-------|
| PostgreSQL as it is                            | 1503  |
| PostgreSQL, set up without waiting for disk    | 1470  |
| PostgreSQL, data in memory                     | 1421  |
| MySQL as it is                                 | 7395  |
| MySQL, without waiting for disk                | 6980  |
| MySQL, without waiting for disk, in memory     | 6885  |
| MySQL, without waiting for disk and binary log | 6761  |
| WireMock as it is                              | 1165  |
| WireMock with a quick JVM                      | 1048  |

The load test with 120 classes went from 341 to 256 seconds on amd64 and from 285 to 159 on arm64. These runs were on different machines, so the figures
are rough.
