# 28. A test does not reach another server unnoticed

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

The library announces a container under the general properties of Spring Boot, such as `spring.data.redis.host` and `spring.kafka.bootstrap-servers`. An
application can have more specific ones, and Spring Boot prefers them: `spring.data.redis.url`, or bootstrap servers for the consumer only. The container
then started and stood idle, and the test read and wrote on the server in the configuration of the application. Nothing said so. A security review found
it on 25 December 2026.

## Decision

- An application that has `spring.data.redis.url` gets one that leads to the container. The number of its database stays.
- For the other properties a test fails when they name another server than the container of an enabled type: a data source of Hikari, Flyway, Liquibase or
  R2DBC, the consumer, producer or streams of Kafka, and the nodes of a Redis cluster, sentinel or replica.
- The message names the property and not its value, because a URL can contain a password.
- The check runs when the application context is complete and before it creates a bean. By then `@DynamicPropertySource` and placeholders have their values.
- `test-support-lib.check-addresses=false` turns the check off, for a test that needs a second server.

## Options considered

- Always set `spring.data.redis.url`: since version 3.5 Spring Boot does not look at `spring.data.redis.database` next to a URL, so an application with a
  database of its own would silently use another one.
- Replace all these properties: the user, the password or the schema that belongs to them stays the one of the application, and a second server that a test
  wants on purpose would be gone.
- Only describe it in the documents: nobody looks there for a test that is green.

## Consequences

- A test that used another server fails after the upgrade. That is the purpose, and the message says what to change.
- `spring.data.redis.url` is set in the application context only, unlike the other properties, see [record 5](0005-one-source-for-properties.md).
- A property that a `DynamicPropertyRegistrar` bean sets comes too late for the check. Such a test uses `@DynamicPropertySource` or turns the check off.
- Clients that the application configures under names of its own are not checked.
