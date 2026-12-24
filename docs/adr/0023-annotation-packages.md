# 23. The shortcut annotations are grouped by kind

- **Status:** Accepted
- **Date:** 2026-12-24

Changes the public names of [record 21](0021-public-names-before-the-first-release.md) again, and with it the version of the next release.

## Context

All annotations are in one package. With nineteen container types it holds twenty-three annotations, fourteen of them for AWS, and Kafka, MySQL and others
are planned. Somebody who looks for a database has to read the whole list.

## Decision

| Package below `annotations` | Annotations                                                          |
|-----------------------------|----------------------------------------------------------------------|
| The package itself          | `@EnableTestContainers` and `@FreshContainers`, which fit every kind |
| `aws`                       | The shortcuts of the AWS services                                    |
| `cache`                     | `@EnableRedis`, `@EnableValkey`                                      |
| `database`                  | `@EnablePostgres`                                                    |
| `http`                      | `@EnableWireMock`, `@WireMockStub`                                   |
| `messaging`                 | `@EnableArtemis`                                                     |

An AWS service is always in `aws`, also DynamoDB and SQS: all of them run in one emulator and need the client of AWS.

The move breaks the imports of version 1.0.0, so the next release is 2.0.0. It happens now because 1.0.0 is one day old and hardly anybody uses it yet.

## Options considered

- Leaving everything in one package: no new major version, and a list that grows with every container.
- Keeping the old annotations as deprecated copies: no import breaks, but every annotation exists twice and an IDE offers both.
- Moving them later: every user who starts with the old package makes it more expensive.
- Grouping `ContainerType` as well: it is one enum, and `@EnableTestContainers` takes any mix of its values.

## Consequences

- A user of 1.0.0 changes imports once. The [guide](../usage.md#upgrading-from-100) has the table and a command for it.
- A new container brings the question which kind it is. A new package needs a reason as good as these.
