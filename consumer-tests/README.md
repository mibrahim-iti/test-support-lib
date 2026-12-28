# Consumer tests

Four small projects that use the library the way a service does: as a dependency from the local Maven repository, with dependency management of their own.
They are not modules of the library build, so they see the library exactly as another repository would.

| Project           | What it is                                                                                                       |
|-------------------|------------------------------------------------------------------------------------------------------------------|
| `spring-boot-app` | A Spring Boot service with a data source, Redis, JMS, Kafka and Spring Cloud AWS. Its tests use the real clients |
| `plain-junit`     | A repository without Spring Boot. Plain JUnit tests reach the containers with plain clients                      |

Three more projects:

- `spring-boot-parent-app` builds the sources and tests of `spring-boot-app` with `spring-boot-starter-parent` 3.5 as its parent.
- `spring-boot-jpa-app` is a service with Spring Data JPA. Its tests use the slice `@DataJpaTest` against a PostgreSQL container, in the version that
  its `application.yaml` sets; one test names another version and one takes it from a profile. Spring Boot 4 moved the slice annotations to other
  packages, so the test classes exist once per Spring Boot version, in `src/test/java-boot-3.5` and `src/test/java-boot-4.2`.
- `plain-junit-spring-core` has `spring-core` as a dependency of its own and nothing else of Spring. Its test uses an annotation of a team with `@AliasFor`.

The folder `gradle` has projects that Gradle builds, with a few small tests. They prove the [instructions for Gradle](../docs/usage.md#gradle):

| Project                    | What it shows                                                                            |
|----------------------------|------------------------------------------------------------------------------------------|
| `spring-boot-3.5`          | The plugin `io.spring.dependency-management`: one property selects Testcontainers 2      |
| `spring-boot-3.5-platform` | The platforms of Gradle: Testcontainers 2 and JUnit 6 win by themselves                  |
| `spring-boot-4.2`          | Nothing to select                                                                        |
| `plain-junit`              | Without Spring, on the JUnit 6 of the library                                            |
| `plain-junit-5`            | Without Spring, on JUnit 5. Its build file is in Groovy, the others are in Kotlin        |

The Spring projects share the sources in `spring`, the others those in `plain`.

## Running them

Install the library first, then run the consumer projects. They need Docker, like the library's own tests.

```bash
mvn install -DskipTests
mvn --file consumer-tests/pom.xml verify                              # Spring Boot 3.5
mvn --file consumer-tests/pom.xml verify --activate-profiles boot-4.2 # Spring Boot 4.2
(cd consumer-tests/gradle && ./gradlew test)                          # the projects of Gradle, which it downloads itself
```

## Spring Boot versions

`spring-boot-app` has one Maven profile per Spring Boot version. The `boot-3.5` profile shows what a service on Spring Boot 3.5 has to add: Spring Boot 3.5
manages Testcontainers 1, the library needs Testcontainers 2, so its BOM is imported before Spring Boot's.

The profile also decides the JUnit version. On `boot-3.5` every project runs on JUnit 5.12, on `boot-4.2` on JUnit 6. That holds for `plain-junit` too,
which has no Spring Boot. In CI the first runs on Java 17 and the second on Java 25. `plain-junit` has one more profile, `junit-5-latest`, for
the latest JUnit 5:

```bash
mvn --file consumer-tests/pom.xml verify --projects plain-junit --activate-profiles junit-5-latest
```
