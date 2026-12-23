# Consumer tests

Three small projects that use the library the way a service does: as a dependency from the local Maven repository, with dependency management of their own.
They are not modules of the library build, so they see the library exactly as another repository would.

| Project           | What it is                                                                                                |
|-------------------|-----------------------------------------------------------------------------------------------------------|
| `spring-boot-app` | A Spring Boot service with a data source, Redis, JMS and Spring Cloud AWS. Its tests use the real clients |
| `plain-junit`     | A repository without Spring Boot. Plain JUnit tests reach the containers with plain clients               |

A third project, `spring-boot-parent-app`, builds the sources and tests of `spring-boot-app` with `spring-boot-starter-parent` 3.5 as its parent.

## Running them

Install the library first, then run the consumer projects. They need Docker, like the library's own tests.

```bash
mvn install -DskipTests
mvn --file consumer-tests/pom.xml verify                              # Spring Boot 3.5
mvn --file consumer-tests/pom.xml verify --activate-profiles boot-4.2 # Spring Boot 4.2
```

## Spring Boot versions

`spring-boot-app` has one Maven profile per Spring Boot version. The `boot-3.5` profile shows what a service on Spring Boot 3.5 has to add: Spring Boot 3.5
manages JUnit 5 and Testcontainers 1, the library needs JUnit 6 and Testcontainers 2, so the two BOMs are imported before Spring Boot's.
