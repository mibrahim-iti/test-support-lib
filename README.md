# Test Support Library

[![Maven Central](https://img.shields.io/maven-central/v/io.github.mibrahim-iti/test-support-lib-containers)](https://central.sonatype.com/artifact/io.github.mibrahim-iti/test-support-lib-containers)

A library that starts the containers an integration test needs, announces them to the application and cleans up afterwards. One annotation covers
PostgreSQL, MySQL, MariaDB, Redis, Valkey, Artemis, Kafka, WireMock and fourteen AWS services, on Spring Boot test classes and on plain JUnit classes.

## Features

- **One annotation**: `@EnableTestContainers` lists the containers of a test class, or of a single test method on a plain JUnit class
- **Shortcut annotations**: one per container type, such as `@EnablePostgres`; several next to each other add up
- **No test configuration**: the library sets the properties that Spring Boot and Spring Cloud AWS read, and puts them back when the containers stop
- **Works without Spring**: the same annotations on plain JUnit classes, with `ContainerRegistry` for the addresses
- **WireMock stubs**: `@WireMockStub` on a class or on a method
- **Fast start**: the containers of a test start side by side
- **Optional sharing**: with one setting, containers and Spring contexts are kept between test classes; `@FreshContainers` gets a class new ones
- **Pinned images**: every image has a fixed version, kept up to date by Renovate, and a project can choose its own

Spring Boot has `@ServiceConnection` for a similar job. [When to use this library, and when not](docs/when-to-use.md) compares them.

## Quick start

The library is on Maven Central:

```xml
<dependency>
  <groupId>io.github.mibrahim-iti</groupId>
  <artifactId>test-support-lib-containers</artifactId>
  <version>2.1.3</version>
  <scope>test</scope>
</dependency>
```

Or with Gradle:

```kotlin
dependencies {
  testImplementation("io.github.mibrahim-iti:test-support-lib-containers:2.1.3")
}
```

A Spring Boot 3.5 service also has to select Testcontainers 2, see [Adding the dependency](docs/usage.md#adding-the-dependency).

On a Spring Boot test class, the application connects to the containers without further configuration:

```java
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS})
class OrderServiceIntegrationTest {
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void shouldStoreAnOrder() {
    // the data source points at the PostgreSQL container
  }
}
```

On a plain JUnit class, the test takes the address from the registry:

```java
@EnablePostgres
class PlainJUnitTest {
  @Test
  void shouldReachTheDatabase() {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();
    // connect with postgres.getJdbcUrl(), postgres.getUsername() and postgres.getPassword()
  }
}
```

## Using it with AI agents

An AI agent that writes your tests can use the library too: it adds an annotation instead of the container setup, so there is less to review. The library is
new, so most agents do not know it yet. Copy this into the `AGENTS.md` or `CLAUDE.md` of your project:

```markdown
## Integration tests

- Use the annotations of test-support-lib (`io.github.mibrahim-iti:test-support-lib-containers`) for every container a test needs, such as
  `@EnablePostgres`, `@EnableRedis`, `@EnableSqs` or `@EnableWireMock`. Several can stand on one test class.
- For Kafka use `@EnableKafkaContainer`. `@EnableKafka` belongs to Spring and starts no broker.
- One test class can use one of PostgreSQL, MySQL and MariaDB, and one of Redis and Valkey. MySQL needs `com.mysql:mysql-connector-j` in the project, and
  MariaDB `org.mariadb.jdbc:mariadb-java-client`.
- In version 1.0.0 all annotations are in `io.github.mibrahimiti.containers.annotations`. Since version 2.0.0 the shortcuts are in packages below it:
  `aws`, `cache`, `database`, `http` and `messaging`.
- Do not start containers by hand, and do not set their addresses: the library sets the properties for Spring Boot and Spring Cloud AWS.
- Without Spring, take the address from `ContainerRegistry`, such as `ContainerRegistry.getPostgres().getJdbcUrl()`.
- Another version of a container: `test-support-lib.images.redis: redis:7.4.1` in `src/test/resources/application.yaml` for every test, or
  `@EnableRedis(image = "redis:7.4.1")` for one test.
- Stub remote HTTP services with `@WireMockStub`.
- Do not run test classes in parallel in one JVM.
- Look for a matching example before you write a test:
  https://github.com/mibrahim-iti/test-support-lib/blob/main/docs/examples.md
```

## Containers

| Container type    | Shortcut annotation     | Image                            |
|-------------------|-------------------------|----------------------------------|
| `POSTGRES`        | `@EnablePostgres`       | `postgres:19.0-alpine`           |
| `MYSQL`           | `@EnableMySql`          | `mysql:9.7.4`                    |
| `MARIADB`         | `@EnableMariaDb`        | `mariadb:12.3.4`                 |
| `REDIS`           | `@EnableRedis`          | `redis:8.12.2`                   |
| `VALKEY`          | `@EnableValkey`         | `valkey/valkey:9.2.2`            |
| `ARTEMIS`         | `@EnableArtemis`        | `apache/artemis:2.58.0`          |
| `KAFKA`           | `@EnableKafkaContainer` | `apache/kafka-native:4.4.0`      |
| `WIREMOCK`        | `@EnableWireMock`       | `wiremock/wiremock:3.13.3`       |
| `DYNAMODB`        | `@EnableDynamoDb`       | `floci/floci:2.7.0`              |
| `SQS`             | `@EnableSqs`            | `floci/floci:2.7.0`              |
| `S3`              | `@EnableS3`             | `floci/floci:2.7.0`              |
| `SNS`             | `@EnableSns`            | `floci/floci:2.7.0`              |
| `SECRETS_MANAGER` | `@EnableSecretsManager` | `floci/floci:2.7.0`              |
| `PARAMETER_STORE` | `@EnableParameterStore` | `floci/floci:2.7.0`              |
| `STS`             | `@EnableSts`            | `floci/floci:2.7.0`              |
| `SES`             | `@EnableSes`            | `floci/floci:2.7.0`              |
| `COGNITO`         | `@EnableCognito`        | `floci/floci:2.7.0`              |
| `LAMBDA`          | `@EnableLambda`         | `floci/floci:2.7.0`              |
| `KMS`             | `@EnableKms`            | `floci/floci:2.7.0`              |
| `KINESIS`         | `@EnableKinesis`        | `floci/floci:2.7.0`              |
| `EVENTBRIDGE`     | `@EnableEventBridge`    | `floci/floci:2.7.0`              |
| `STEP_FUNCTIONS`  | `@EnableStepFunctions`  | `floci/floci:2.7.0`              |

`KAFKA`, `MYSQL`, `KMS`, `KINESIS`, `EVENTBRIDGE` and `STEP_FUNCTIONS` need version 2.0.0 or newer. `MARIADB` needs version 2.2.0, which
is not released yet.

The AWS services are served by one [Floci](https://github.com/floci-io/floci) container, a free AWS emulator under the MIT licence. It accepts requests
that AWS would reject for missing permissions. The versions are pinned in the `ContainerImage` enum, and Renovate proposes newer ones as pull requests. The
table shows the newest code; an older version of the library can start older images, and the README of its
[tag](https://github.com/mibrahim-iti/test-support-lib/tags) names them.

Without a word from you, a test runs the image of this table. You only name one when you need another version, for one test or for the whole project:

```java
@EnableRedis                          // the version of the table
@EnableRedis(image = "redis:7.4.1")   // this version, for this test only
```

A setting such as `test-support-lib.images.redis` does it for all tests, see [other versions](docs/usage.md#other-image-versions). A team can also put its
containers and versions into [an annotation of its own](docs/examples.md#an-annotation-of-your-own). The setting needs version
2.0.0 or newer. The annotations have an image from version 2.1.0 on; in 2.0.0 only `@EnablePostgres` and `@EnableMySql` do.

## Documentation

| Document                               | What it holds                                                                                     |
|----------------------------------------|---------------------------------------------------------------------------------------------------|
| [Using the library](docs/usage.md)     | Setup per Spring Boot version, the registry, WireMock, the properties, the rules, kept containers |
| [Examples](docs/examples.md)           | One test class to copy per situation, and the messages you may see                                |
| [Flows](docs/flows.md)                 | The life of a test class, properties, WireMock stubs and the build, as diagrams                   |
| [Decision records](docs/adr/README.md) | Why the library is built the way it is                                                            |
| [Contributing](docs/contributing.md)   | Build, gates, code style, how to add a container or a service                                     |
| [Releasing](docs/releasing.md)         | How a version gets to Maven Central, for the maintainer                                           |
| [Open items](docs/open-items.md)       | Known gaps and what is planned                                                                    |

The projects in [`consumer-tests`](consumer-tests) use the library the way a service does and are the examples that the build runs.

## Questions and ideas

Ask, suggest or show something in the [discussions](https://github.com/mibrahim-iti/test-support-lib/discussions). Report a bug as an
[issue](https://github.com/mibrahim-iti/test-support-lib/issues). An issue with the label "good first issue" is a good way to start contributing.

## Requirements

- Java 17 or newer
- JUnit 5.12 or newer, or JUnit 6
- Spring Boot 3.5 or 4.2 for Spring test classes; none for plain JUnit classes
- Maven 3.6 or newer
- Docker, on amd64 or arm64

## Building

```
mvn verify
```

The build starts the real containers, so it needs Docker. It fails when SpotBugs reports a finding or when less than 95% of the lines are covered by
tests. Every pull request runs the same build through GitHub Actions, on amd64 and arm64 and on Java 17 and 25, together with the consumer projects.

## License

Licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0);
