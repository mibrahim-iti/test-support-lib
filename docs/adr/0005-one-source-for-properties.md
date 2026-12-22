# 5. One source for all properties, and system properties are put back

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

A started container was announced twice, by two classes that did not agree: one set system properties, the other built the properties of the Spring
context. `spring.cloud.aws.*` existed only as system properties. The AWS secret was set as `aws.secretKey`, which version 2 of the AWS SDK does not read.
The system properties stayed after the containers stopped, so a later test class saw the address of a container that no longer ran.

## Decision

- `ContainerProperties` is the only place that knows the property names. The system properties and the Spring context both take them from there.
- AWS credentials are set under every name a client reads: `spring.cloud.aws.credentials.*` and `spring.cloud.aws.region.static` for Spring Cloud AWS,
  `aws.accessKeyId`, `aws.secretAccessKey` and `aws.region` for version 2 of the AWS SDK, `aws.secretKey` for version 1.
- `SystemPropertyRegistry` remembers the value a system property had before it was set, and puts it back when the containers stop.

## Options considered

- Keep two classes and align them by hand: they had already drifted apart once.
- Set properties only in the Spring context: plain JUnit tests and AWS clients built by hand need system properties.

## Consequences

- Every property is set in both places with the same value.
- A test class that relied on a leftover system property of an earlier class no longer finds it.
- `spring.redis.*`, `spring.artemis.host` and `spring.artemis.port` are still set, although Spring Boot 3 does not read them, because a service may read
  them in its own configuration.
- The tests call SQS and S3 with clients that take credentials and region from these properties, so a wrong name is found by the build.
