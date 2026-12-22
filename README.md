# Test Support Library

A lightweight library that provides a modular testing infrastructure framework that unifies Testcontainers, WireMock, JMS test utilities, and other test-time
integrations under a single, extensible annotation model. The library automatically enables seamless initialization, startup, and cleanup of test resources.

## Features

- **Unified Annotation Model**: Single `@EnableTestContainers` annotation to manage multiple container types
- **Automatic Lifecycle Management**: Containers are automatically started before tests and cleaned up after
- **Parallel Start**: The containers of a test start side by side on virtual threads, so the wait is as long as the slowest start
- **Selective Container Activation**: Enable only the containers you need, for a test class or for a single test method
- **Spring Boot Integration**: Seamless integration with Spring Boot test framework
- **Works Without Spring**: The same annotations work on plain JUnit test classes
- **Shortcut Annotations**: One annotation per container type, such as `@EnablePostgresOnlyTest`
- **WireMock Stubs**: Declare stubbed paths with `@WireMockConfig`, or use the WireMock client directly
- **Container Registry**: Centralized access to running containers through `ContainerRegistry`
- **Pinned Images**: Every container image has a fixed version, kept up to date by Renovate
- **Exception Safety**: Proper error handling for disabled containers

## Documentation

The [documentation](docs/README.md) has a guide for [using the library](docs/usage.md), the [flows](docs/flows.md) as diagrams, the
[decision records](docs/adr/README.md), a guide for [contributing](docs/contributing.md) and the [open items](docs/open-items.md).

## Supported Container Types

The library currently supports the following container types:

- **PostgreSQL** - Relational database testing
- **Redis** - In-memory data structure store
- **Valkey** - In-memory data structure store, the open-source fork of Redis
- **Artemis** - JMS message broker
- **DynamoDB** - NoSQL database (via the Floci AWS emulator)
- **SQS** - Message queuing service (via the Floci AWS emulator)
- **S3** - Object storage (via the Floci AWS emulator)
- **SNS** - Publish and subscribe messaging (via the Floci AWS emulator)
- **Secrets Manager** - Secrets (via the Floci AWS emulator)
- **Parameter Store** - Configuration parameters (via the Floci AWS emulator)
- **STS** - Security token service (via the Floci AWS emulator)
- **SES** - Email (via the Floci AWS emulator)
- **Cognito** - User pools (via the Floci AWS emulator)
- **Lambda** - Function management; running a function is not tested (via the Floci AWS emulator)
- **WireMock** - HTTP service mocking

## Installation

Add the following dependency to your `pom.xml`:

```xml

<dependency>
  <groupId>com.test.support.lib</groupId>
  <artifactId>test-support-lib-containers</artifactId>
  <version>${test-support-lib-containers.version}</version>
  <scope>test</scope>
</dependency>
```

## Usage

### Basic Usage

Use the `@EnableTestContainers` annotation on top of your `@SpringBootTest` class:

```java

@SpringBootTest
@EnableTestContainers({ContainerType.ARTEMIS, ContainerType.DYNAMODB})
class DemoApplicationTests {

  @Test
  void testContainersTest() {
    // Access running containers through ContainerRegistry
    Assertions.assertNotNull(ContainerRegistry.getArtemis());
    Assertions.assertNotNull(ContainerRegistry.getDynamoDb());

    // Attempting to access disabled containers throws exception
    Assertions.assertThrows(ContainerNotEnabledException.class,
        ContainerRegistry::getSqs);
  }
}
```

### Without Spring

The same annotation works on a plain JUnit test class. The containers start before the first test and stop after the last one:

```java

@EnableTestContainers({ContainerType.POSTGRES, ContainerType.WIREMOCK})
class PlainJUnitTest {

  @Test
  void containersAreRunning() {
    Assertions.assertTrue(ContainerRegistry.getPostgres().isRunning());
  }
}
```

On a plain JUnit class the annotation can also go on single test methods. The containers then live only for that method:

```java
class MethodLevelTest {

  @Test
  @EnableTestContainers(ContainerType.SQS)
  void needsSqs() {
    Assertions.assertNotNull(ContainerRegistry.getSqs());
  }

  @Test
  void needsNoContainer() {
  }
}
```

### Container Registry

Access running containers through the `ContainerRegistry` class:

```java
// Get specific container types
ArtemisContainer artemis = ContainerRegistry.getArtemis();
AwsEmulatorContainer dynamodb = ContainerRegistry.getDynamoDb();
AwsEmulatorContainer parameterStore = ContainerRegistry.getParameterStore();
PostgreSQLContainer postgres = ContainerRegistry.getPostgres();
AwsEmulatorContainer s3 = ContainerRegistry.getS3();
AwsEmulatorContainer secretsManager = ContainerRegistry.getSecretsManager();
AwsEmulatorContainer sns = ContainerRegistry.getSns();
AwsEmulatorContainer sqs = ContainerRegistry.getSqs();
WireMockContainer wiremock = ContainerRegistry.getWireMock();

// Redis and Valkey have no method of their own
GenericContainer<?> redis = ContainerRegistry.get(ContainerType.REDIS);
GenericContainer<?> valkey = ContainerRegistry.get(ContainerType.VALKEY);

// Generic container access
GenericContainer<?> container = ContainerRegistry.get(ContainerType.POSTGRES);

// Check if container is enabled
boolean isEnabled = ContainerRegistry.isEnabled(ContainerType.REDIS);
```

`WireMockContainer` is the library's own class, `com.testing.containers.common.WireMockContainer`. It offers `getBaseUrl()` and `getPort()`.

### Available Container Types

```java
public enum ContainerType {
  POSTGRES,        // PostgreSQL database
  REDIS,           // Redis cache
  VALKEY,          // Valkey cache
  ARTEMIS,         // ActiveMQ Artemis JMS broker
  DYNAMODB,        // DynamoDB via the AWS emulator
  SQS,             // SQS via the AWS emulator
  WIREMOCK,        // WireMock HTTP service mock
  PARAMETER_STORE, // Parameter Store via the AWS emulator
  S3,              // S3 via the AWS emulator
  SECRETS_MANAGER, // Secrets Manager via the AWS emulator
  SNS,             // SNS via the AWS emulator
  COGNITO,         // Cognito via the AWS emulator
  LAMBDA,          // Lambda via the AWS emulator
  SES,             // SES via the AWS emulator
  STS              // STS via the AWS emulator
}
```

### Specialized Annotations

For convenience, the library also provides one annotation per container type. Like `@EnableTestContainers`, they work on a class and on a method:

| Annotation                      | Starts          |
|---------------------------------|-----------------|
| `@EnableArtemisOnlyTest`        | Artemis         |
| `@EnableCognitoOnlyTest`        | Cognito         |
| `@EnableDynamodbOnlyTest`       | DynamoDB        |
| `@EnableLambdaOnlyTest`         | Lambda          |
| `@EnableParameterStoreOnlyTest` | Parameter Store |
| `@EnablePostgresOnlyTest`       | PostgreSQL      |
| `@EnableRedisOnlyTest`          | Redis           |
| `@EnableS3OnlyTest`             | S3              |
| `@EnableSecretsManagerOnlyTest` | Secrets Manager |
| `@EnableSesOnlyTest`            | SES             |
| `@EnableSnsOnlyTest`            | SNS             |
| `@EnableSqsOnlyTest`            | SQS             |
| `@EnableStsOnlyTest`            | STS             |
| `@EnableValkeyOnlyTest`         | Valkey          |
| `@EnableWireMockOnlyTest`       | WireMock        |

```java

@EnablePostgresOnlyTest
class PostgresOnlyTest {
  // Only PostgreSQL container will be started
}

@EnableDynamodbOnlyTest
class DynamoDbOnlyTest {
  // Only DynamoDB container will be started
}
```

### WireMock Stubs

`@WireMockConfig` stubs one path on the WireMock container. Place it, as often as needed, next to any annotation that enables WireMock, on a class or on a
method:

```java

@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/found")
@WireMockConfig(path = "/api/missing", status = 404)
class WireMockTest {

  @Test
  void callsTheStub() {
    String url = ContainerRegistry.getWireMock().getBaseUrl() + "/api/found";
    // call the url with your HTTP client
  }
}
```

The same stubs can be listed inside `@EnableTestContainers`:

```java
@EnableTestContainers(value = ContainerType.WIREMOCK, wireMockConfig = {@WireMockConfig(path = "/api/found")})
```

When WireMock is enabled on the class, a test method can declare stubs of its own. They last for that method only, and for a path that the class also
declares, the method wins. That gives a single test a different answer, for example an error:

```java
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/orders")
class OrderClientTest {
  @Test
  void readsOrders() {
    // /api/orders answers 200
  }

  @Test
  @WireMockConfig(path = "/api/orders", status = 500)
  void handlesAServerError() {
    // /api/orders answers 500, in this test only
  }
}
```

Whenever the WireMock container runs, the static WireMock client points at it, so a test can add richer stubs itself:

```java
WireMock.stubFor(WireMock.get("/api/orders/1").willReturn(WireMock.okJson("{\"id\": 1}")));
```

`AnnotationConfigRegistry.verifyRequests()` checks that every path declared with `@WireMockConfig` was requested. A `@WireMockConfig` without the WireMock
container enabled fails the test with an `IllegalStateException`.

### Properties

A started container is announced to the application through properties, so a Spring Boot application connects to it without further configuration:

- **PostgreSQL**: `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`
- **Redis and Valkey**: `spring.data.redis.host`, `spring.data.redis.port`, `spring.redis.host`, `spring.redis.port`
- **Artemis**: `spring.artemis.mode`, `spring.artemis.broker-url`, `spring.artemis.user`, `spring.artemis.password`, `spring.artemis.host`,
  `spring.artemis.port`
- **DynamoDB**: `spring.cloud.aws.dynamodb.endpoint`, `dynamodb.endpoint`, `dynamodb.region`
- **SQS**: `spring.cloud.aws.sqs.endpoint`, `sqs.endpoint`, `sqs.region`
- **S3**: `spring.cloud.aws.s3.endpoint`, `spring.cloud.aws.s3.path-style-access-enabled`, `s3.endpoint`, `s3.region`
- **SNS**: `spring.cloud.aws.sns.endpoint`, `sns.endpoint`, `sns.region`
- **Secrets Manager**: `spring.cloud.aws.secretsmanager.endpoint`, `secretsmanager.endpoint`, `secretsmanager.region`
- **Parameter Store**: `spring.cloud.aws.parameterstore.endpoint`, `parameterstore.endpoint`, `parameterstore.region`
- **STS, SES, Cognito, Lambda**: `sts.endpoint` and `sts.region`, and the same with `ses`, `cognito` and `lambda`. The matching
  `spring.cloud.aws.<name>.endpoint` is set as well; Spring Cloud AWS reads it where it configures the service
- **Every AWS service**: `spring.cloud.aws.credentials.access-key`, `spring.cloud.aws.credentials.secret-key`, `spring.cloud.aws.region.static`,
  `aws.accessKeyId`, `aws.secretAccessKey`, `aws.secretKey`, `aws.region`
- **WireMock**: `wiremock.server.port`, `wiremock.server.base-url`

Each property is set twice with the same value: as a system property, and in the Spring context of a `@SpringBootTest` class. When the containers stop,
the system properties go back to what they were before, so a later test class does not see the address of a container that no longer runs.

### Rules

- Use the annotations either on the class or on its methods, not on both. Mixing them fails with an `IllegalStateException`.
- On a `@SpringBootTest` class the annotations belong on the class. Method-level annotations are not supported there.
- Redis and Valkey are configured through the same properties, so only one of them can run at a time.
- Several shortcut annotations next to each other start all their containers.
- A `@Nested` class uses the containers of the class around it; they stop when the outer class ends.
- With `test-support-lib.keep-containers=true` containers and Spring contexts are shared between test classes, see
  [Keeping containers for the whole test run](docs/usage.md#keeping-containers-for-the-whole-test-run). A class that needs empty containers adds
  `@FreshContainers`.
- Every Spring test class that uses containers gets its own application context, because its containers stop when the class ends.

### Container Images

Every image is pinned to a fixed version in the `ContainerImage` enum, which is the only place to change for an upgrade:

| Container        | Image                             |
|------------------|-----------------------------------|
| Artemis          | `apache/activemq-artemis:2.44.0`  |
| AWS services     | `floci/floci:2.4.0`               |
| PostgreSQL       | `postgres:18.3-alpine`            |
| Redis            | `redis:8.12.0`                    |
| Valkey           | `valkey/valkey:9.1.2`             |
| WireMock         | `wiremock/wiremock:3.13.2`        |

Renovate proposes newer versions as pull requests, so the table can be behind the enum.

The AWS services are served by one [Floci](https://github.com/floci-io/floci) container, a free AWS emulator under the MIT licence. `getDynamoDb()`, `getSqs()`,
`getS3()` and the other AWS methods return the same `AwsEmulatorContainer`, which gives the endpoint, the region and the credentials for any AWS client. Floci
accepts requests that AWS would reject for missing permissions, so a missing queue policy or a wrong role is not found by these tests.

## Architecture

The library is built around several key components:

- **Annotations**: `@EnableTestContainers`, the specialized single-container annotations and `@WireMockConfig`
- **Container Registry**: Centralized container management and access
- **Container Images**: The `ContainerImage` enum with the pinned version of every image
- **Context Initializer and Context Customizer**: Put the container properties into the Spring context
- **Test Execution Listener**: Manages container lifecycle during test execution of Spring test classes
- **JUnit Extension**: Manages container lifecycle for plain JUnit test classes and method-level annotations
- **Container Manager**: Handles Docker container operations
- **Property Configuration**: Manages container configuration properties

### Test Execution Lifecycle

For a Spring test class:

```mermaid
flowchart TD
  A["Test class discovered"] --> B["SelectiveContainersListener.beforeTestClass()<br/>start containers, register WireMock stubs"]
  B --> C["JUnit @BeforeAll"]
  C --> D["TestContainersContextInitializer.initialize()<br/>add container properties"]
  D --> E["@DynamicPropertySource methods"]
  E --> F["Spring context refresh"]
  F --> G["JUnit @BeforeEach"]
  G --> H["Run test method"]
  H --> I["JUnit @AfterEach"]
  I -->|next test method| G
  I --> J["SelectiveContainersListener.afterTestClass()<br/>discard the Spring context, stop containers"]
```

On a plain JUnit class, `JupiterContainersExtension` starts and stops the containers instead: before and after the class, or before and after each
annotated method.

<details>
<summary>Click to view PlantUML source code</summary>

[View PlantUML lifecycle](test-support-lib-containers/src/main/resources/lifecycle.puml)

</details>

## Error Handling

The library provides proper error handling through:

- `ContainerNotEnabledException`: Thrown when attempting to access a container that wasn't enabled
- `IllegalStateException`: Thrown for a combination that cannot work, see [Rules](#rules)
- Automatic cleanup of containers on test completion, and again when the JVM exits
- Safe container state management

## Future Enhancements

The following features are planned for future releases:

### Short Term

- **More Container Types**: Additional container support as needed
- **Custom Configuration**: Support for custom container configuration files
- **JMS Integration**: Support for JMS

### Medium Term

- **Test Suite Caching**: Container reuse across multiple test classes for improved performance
- **JUnit Extension Auto-registration**: Automatic registration of JUnit extensions
- **Maven Plugin**: Automatic dependency addition based on annotation detection

### Long Term

- **Enhanced JMS Testing Utilities**: Comprehensive JMS testing support
- **Performance Optimizations**: Advanced caching and container sharing strategies

## Requirements

- Java 25+
- Spring Boot 3.x (built and tested with 3.5)
- Maven 3.6+
- Docker (for running containers)

## Building

```
mvn verify
```

The build starts the real containers, so it needs Docker. It fails when SpotBugs reports a finding or when less than 95% of the lines are covered by tests.
Every pull request runs the same build through GitHub Actions.

## Contributing

For contributions and issues, please feel free to suggest new features or make a pull request.

## License

Licensed under the Apache License, Version 2.0 (http://www.apache.org/licenses/LICENSE-2.0);
