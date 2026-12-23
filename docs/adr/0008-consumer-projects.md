# 8. Consumer projects test the library from the outside

- **Status:** Accepted; what a Spring Boot 3.5 service has to change is less now: see [record 18](0018-java-17-and-junit-5.md)
- **Date:** 2026-12-22

## Context

The library's own tests run inside its own build, with its own dependency management. A service has different dependency management: Spring Boot 3.5
manages JUnit 5 and Testcontainers 1, the library needs JUnit 6 and Testcontainers 2. Nothing showed whether the library works where it is meant to be
used, or on a newer Spring Boot.

## Decision

The directory `consumer-tests` holds projects that are not modules of the library build. CI installs the library into the local Maven repository and
then builds them against it.

- `spring-boot-app`: a Spring Boot service with JDBC, Redis, JMS and Spring Cloud AWS, with one Maven profile for Spring Boot 3.5 and one for 4.2.
- `plain-junit`: a project without Spring Boot.
- `spring-boot-parent-app`, added later: the sources and tests of `spring-boot-app` built with `spring-boot-starter-parent` 3.5 as the parent.
- `spring-boot-jpa-app`, added later: a service with Spring Data JPA whose test is the slice `@DataJpaTest`, for Spring Boot 3.5 and 4.2.

## Options considered

- More tests inside the library build: they cannot see a dependency conflict of a consumer.
- A separate repository: independent, but a change of the library and its consumer test could not go into one pull request.
- A directory in the same repository, built separately: one pull request, real consumer conditions.

## Consequences

- The library is known to work on Spring Boot 3.5.8 and on 4.2.1, with the auto-configured clients of the service.
- On Spring Boot 3.5 a service must import the JUnit and Testcontainers BOMs before Spring Boot's. The `boot-3.5` profile shows how. On Spring Boot 4
  nothing extra is needed.
- A new feature should get a case in the consumer projects, with and without Spring.
- The consumer jobs were made required checks later. The rule that protects `main` names them, so it changes together with the Spring Boot versions.
