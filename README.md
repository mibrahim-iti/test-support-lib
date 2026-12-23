# Test Support Library

A library that starts the containers an integration test needs, announces them to the application and cleans up afterwards. One annotation covers
PostgreSQL, Redis, Valkey, Artemis, WireMock and ten AWS services, on Spring Boot test classes and on plain JUnit classes.

## Features

- **One annotation**: `@EnableTestContainers` lists the containers of a test class, or of a single test method on a plain JUnit class
- **Shortcut annotations**: one per container type, such as `@EnablePostgresOnlyTest`; several next to each other add up
- **No test configuration**: the library sets the properties that Spring Boot and Spring Cloud AWS read, and puts them back when the containers stop
- **Works without Spring**: the same annotations on plain JUnit classes, with `ContainerRegistry` for the addresses
- **WireMock stubs**: `@WireMockConfig` on a class or on a method
- **Fast start**: the containers of a test start side by side
- **Optional sharing**: with one setting, containers and Spring contexts are kept between test classes; `@FreshContainers` gets a class new ones
- **Pinned images**: every image has a fixed version, kept up to date by Renovate

## Quick start

The library is not published to a public repository yet. Build it into the local Maven repository with `mvn install -DskipTests`, then add:

```xml
<dependency>
  <groupId>io.github.mibrahim-iti</groupId>
  <artifactId>test-support-lib-containers</artifactId>
  <version>1.0.0-SNAPSHOT</version>
  <scope>test</scope>
</dependency>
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
@EnablePostgresOnlyTest
class PlainJUnitTest {
  @Test
  void shouldReachTheDatabase() {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();
    // connect with postgres.getJdbcUrl(), postgres.getUsername() and postgres.getPassword()
  }
}
```

## Containers

| Container type    | Shortcut annotation             | Image                            |
|-------------------|---------------------------------|----------------------------------|
| `POSTGRES`        | `@EnablePostgresOnlyTest`       | `postgres:18.3-alpine`           |
| `REDIS`           | `@EnableRedisOnlyTest`          | `redis:8.12.0`                   |
| `VALKEY`          | `@EnableValkeyOnlyTest`         | `valkey/valkey:9.1.2`            |
| `ARTEMIS`         | `@EnableArtemisOnlyTest`        | `apache/activemq-artemis:2.44.0` |
| `WIREMOCK`        | `@EnableWireMockOnlyTest`       | `wiremock/wiremock:3.13.2`       |
| `DYNAMODB`        | `@EnableDynamodbOnlyTest`       | `floci/floci:2.4.0`              |
| `SQS`             | `@EnableSqsOnlyTest`            | `floci/floci:2.4.0`              |
| `S3`              | `@EnableS3OnlyTest`             | `floci/floci:2.4.0`              |
| `SNS`             | `@EnableSnsOnlyTest`            | `floci/floci:2.4.0`              |
| `SECRETS_MANAGER` | `@EnableSecretsManagerOnlyTest` | `floci/floci:2.4.0`              |
| `PARAMETER_STORE` | `@EnableParameterStoreOnlyTest` | `floci/floci:2.4.0`              |
| `STS`             | `@EnableStsOnlyTest`            | `floci/floci:2.4.0`              |
| `SES`             | `@EnableSesOnlyTest`            | `floci/floci:2.4.0`              |
| `COGNITO`         | `@EnableCognitoOnlyTest`        | `floci/floci:2.4.0`              |
| `LAMBDA`          | `@EnableLambdaOnlyTest`         | `floci/floci:2.4.0`              |

The AWS services are served by one [Floci](https://github.com/floci-io/floci) container, a free AWS emulator under the MIT licence. It accepts requests
that AWS would reject for missing permissions. The versions are pinned in the `ContainerImage` enum; Renovate proposes newer ones as pull requests, so
this table can be behind the enum.

## Documentation

| Document                               | What it holds                                                                                   |
|----------------------------------------|-------------------------------------------------------------------------------------------------|
| [Using the library](docs/usage.md)     | Setup per Spring Boot version, the registry, WireMock, the properties, the rules, kept containers |
| [Examples](docs/examples.md)           | One test class to copy per situation, and the messages you may see                              |
| [Flows](docs/flows.md)                 | The life of a test class, properties, WireMock stubs and the build, as diagrams                 |
| [Decision records](docs/adr/README.md) | Why the library is built the way it is                                                          |
| [Contributing](docs/contributing.md)   | Build, gates, code style, how to add a container or a service                                   |
| [Releasing](docs/releasing.md)         | How a version gets to Maven Central, for the maintainer                                         |
| [Open items](docs/open-items.md)       | Known gaps and what is planned                                                                  |

The projects in [`consumer-tests`](consumer-tests) use the library the way a service does and are the examples that the build runs.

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
