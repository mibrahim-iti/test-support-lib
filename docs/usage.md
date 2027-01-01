# Using the library

For a service that wants its tests to run against real containers. The examples are taken from the projects in
[`consumer-tests`](../consumer-tests), which the build runs on every pull request. [Examples](examples.md) has a whole test class per situation.

## Requirements

- Java 17 or newer
- Docker, on amd64 or arm64, or [a runtime that speaks its API](#another-runtime-than-docker)
- JUnit 5.12 or newer, or JUnit 6
- Testcontainers 2
- Spring is optional. A Spring project needs `spring-boot-starter-test`, or `spring-test` without Spring Boot, as a dependency of its own: the library
  does not bring it.

### Another runtime than Docker

The library asks Testcontainers for its containers, and Testcontainers needs the API of Docker, not Docker itself. The variable `DOCKER_HOST` says where that
API is. With [Kiri](https://github.com/libracoder/kiri) on a Mac:

```bash
DOCKER_HOST="unix://$HOME/.kiri/run/docker.sock" mvn verify
```

- The consumer projects of version 2.1.1 passed that way on 25 December 2026, on a Mac with Docker Desktop next to it. The build of the library runs on Docker
  only, so nothing checks another runtime with every change.
- When Testcontainers cannot reach that address, it goes on to look for another Docker and uses what it finds. To be sure, look for
  `Resolved dockerHost=` in the log of the tests. A project without a logger does not print it; `docker --context kiri images` shows which images Kiri has.
- In an IDE, set the variable in the run configuration of the tests.

Kiri was faster there and needed less memory. The consumer projects `plain-junit` and `spring-boot-app` ran in turns on both, with all images downloaded and no
other container running:

|                                        | Docker Desktop  | Kiri            |
|----------------------------------------|-----------------|-----------------|
| Both projects, the middle of the runs  | 58.0 s          | 47.2 s          |
| Both projects, fastest and slowest run | 56.2 to 59.4 s  | 46.7 to 47.4 s  |
| An empty container, the middle of ten  | 209 ms          | 84 ms           |
| Memory before the tests                | 543 MB          | 83 MB           |
| Highest memory while the tests ran     | 4629 to 4638 MB | 3468 to 3611 MB |
| Memory six minutes after the tests     | 566 to 583 MB   | 83 to 84 MB     |

Measured on 26 December 2026 on one MacBook Pro with Apple silicon. Docker Desktop (engine 29.9.3) reported 14 processors and Kiri (engine 28.0.0) 2, both with
about 8 GB of memory. The time comes from five runs on Kiri and four on Docker Desktop, where a fifth failed because
[another program had the port of a container](#another-program-has-the-port-of-a-container). The memory while and after the tests comes from three runs on each.
Another computer can give another result. To measure it on yours, or to compare two other runtimes, see
[Comparing container runtimes](../compare-runtimes/README.md).

### A container does not start

The test class fails, and the message names every container that did not start, with its image and the reason:

```text
1 of 2 containers did not start:
- POSTGRES with postgres:99: Status 404: {"message":"manifest for postgres:99 not found"}. Check the name and the version of the image, and whether this
  computer can reach its registry
```

The other new containers of that class stop again, and the next test class runs as usual. When Docker is not running, the message says so once, and not for
every container.

### Another program has the port of a container

An IDE listens on many ports of `127.0.0.1`, and on a Mac Docker Desktop can give a container one of the same numbers. The tests would then talk to the IDE.
From version 2.1.2 on, the library notices that when the container starts, and starts it again on another port. When that does not help, it fails and names the
addresses. This shows which program listens there:

```bash
lsof -nP -iTCP:63139 -sTCP:LISTEN
```

[Does your test talk to your IDE?](port-test.md) shows step by step how to see it on your own computer, also without this library.

Version 2.1.2 covers Artemis, Kafka, PostgreSQL, Redis and Valkey. From version 2.1.3 on, MySQL, WireMock and the AWS emulator are covered too; the log then
shows an error of Testcontainers for their first start, also when the next one works. See
[decision 33](adr/0033-a-container-answers-at-its-own-address.md) and [decision 34](adr/0034-mysql-and-the-http-containers-notice-another-program.md).

## Adding the dependency

The library is on Maven Central, so nothing has to be set up for the download. This section is about Maven; [Gradle](#gradle) has its own below.

```xml
<dependency>
  <groupId>io.github.mibrahim-iti</groupId>
  <artifactId>test-support-lib-containers</artifactId>
  <version>2.2.0</version>
  <scope>test</scope>
</dependency>
```

### On Spring Boot 4

Nothing else is needed. Spring Boot 4 manages Testcontainers 2 itself.

### On Spring Boot 3.5

Spring Boot 3.5 manages Testcontainers 1, and the library needs Testcontainers 2. JUnit can stay the version 5 that Spring Boot manages. How to change
the version of Testcontainers depends on how the service gets Spring Boot.

With `spring-boot-starter-parent` as the Maven parent, set the version property of Spring Boot. Importing the BOM does not work here: Maven lets the
versions that a parent manages win over an imported BOM.

```xml
<properties>
  <testcontainers.version>2.0.5</testcontainers.version>
</properties>
```

Without the parent, when the service imports `spring-boot-dependencies` itself, import the BOM of Testcontainers before it, because the first import of a
version wins:

```xml
<dependencyManagement>
  <dependencies>
    <dependency>
      <groupId>org.testcontainers</groupId>
      <artifactId>testcontainers-bom</artifactId>
      <version>2.0.5</version>
      <type>pom</type>
      <scope>import</scope>
    </dependency>
  </dependencies>
</dependencyManagement>
```

The build tests both: [`spring-boot-parent-app/pom.xml`](../consumer-tests/spring-boot-parent-app/pom.xml) has the parent,
[`spring-boot-app/pom.xml`](../consumer-tests/spring-boot-app/pom.xml) imports the BOM. Both run the same tests.

### Without Spring Boot

Nothing else is needed. The library brings JUnit 6 when the project has no JUnit version of its own. A project on JUnit 5 imports the `junit-bom` of its
version, and that version is used.

## Gradle

The examples are for `build.gradle.kts`. The same for `build.gradle` is [at the end](#the-same-in-groovy).

```kotlin
repositories { mavenCentral() }

dependencies {
  testImplementation("io.github.mibrahim-iti:test-support-lib-containers:2.2.0")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.test {
  useJUnitPlatform()
}
```

The launcher and `useJUnitPlatform()` are what Gradle needs to run JUnit tests. Without the launcher line, Gradle 8 and older run the tests with a
launcher of their own, which is too old for JUnit 6. Gradle 9 needs the line in any case.

The lowest version is Gradle 7.6.4, on Java 17. Spring Boot 4 needs Gradle 8.14, and running Gradle on Java 25 needs 9.1.

### Gradle with Spring Boot 4

Nothing else is needed.

### Gradle with Spring Boot 3.5

With the plugin `io.spring.dependency-management`, which start.spring.io adds, select Testcontainers 2 through the property of Spring Boot. JUnit stays the
version 5 that Spring Boot manages.

```kotlin
extra["testcontainers.version"] = "2.0.5"
```

With `platform(SpringBootPlugin.BOM_COORDINATES)` instead of that plugin, nothing is needed for Testcontainers: Gradle takes the highest version that any
dependency asks for. For the same reason the tests run on JUnit 6, which the library brings, and a library that Spring Boot manages can get newer in the
tests when this library asks for a newer one. With the plugin that does not happen.

### Gradle without Spring Boot

The library brings JUnit 6. A project that stays on JUnit 5 has to enforce its version, because a normal `platform` loses against the higher one:

```kotlin
testImplementation(enforcedPlatform("org.junit:junit-bom:5.12.2"))
```

This holds as well for an older project that names a version for each part of JUnit, such as `junit-jupiter-engine:5.6.2`: Gradle raises them to JUnit 6.
A `sourceCompatibility` below 17 has to go up to 17, or Gradle refuses the library's dependencies.

### Settings on the command line

Gradle does not hand a `-D` of the command line to the tests. To use `./gradlew test -Dtest-support-lib.keep-containers=true`, or to choose an image that
way, add this:

```kotlin
tasks.test {
  systemProperties(providers.systemPropertiesPrefixedBy("test-support-lib.").get())
}
```

Settings in `application.yaml` or in `test-support-lib.yml` need nothing.

Gradle also skips tests whose files did not change. `./gradlew test --rerun` runs them again.

### The same in Groovy

```groovy
ext['testcontainers.version'] = '2.0.5' // only for Spring Boot 3.5 with io.spring.dependency-management

dependencies {
  testImplementation 'io.github.mibrahim-iti:test-support-lib-containers:2.2.0'
  testRuntimeOnly 'org.junit.platform:junit-platform-launcher'
}

tasks.named('test') {
  useJUnitPlatform()
  systemProperties(providers.systemPropertiesPrefixedBy('test-support-lib.').get())
}
```

The build tests all of these: [`consumer-tests/gradle`](../consumer-tests/gradle) has one project for each.

## Enabling containers

```java
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS})
class OrderServiceTest {
}
```

| Container type    | Shortcut annotation     | Served by        |
|-------------------|-------------------------|------------------|
| `POSTGRES`        | `@EnablePostgres`       | PostgreSQL       |
| `MYSQL`           | `@EnableMySql`          | MySQL            |
| `MARIADB`         | `@EnableMariaDb`        | MariaDB          |
| `REDIS`           | `@EnableRedis`          | Redis            |
| `VALKEY`          | `@EnableValkey`         | Valkey           |
| `ARTEMIS`         | `@EnableArtemis`        | Apache Artemis   |
| `KAFKA`           | `@EnableKafkaContainer` | Apache Kafka     |
| `WIREMOCK`        | `@EnableWireMock`       | WireMock         |
| `DYNAMODB`        | `@EnableDynamoDb`       | The AWS emulator |
| `SQS`             | `@EnableSqs`            | The AWS emulator |
| `S3`              | `@EnableS3`             | The AWS emulator |
| `SNS`             | `@EnableSns`            | The AWS emulator |
| `SECRETS_MANAGER` | `@EnableSecretsManager` | The AWS emulator |
| `PARAMETER_STORE` | `@EnableParameterStore` | The AWS emulator |
| `STS`             | `@EnableSts`            | The AWS emulator |
| `SES`             | `@EnableSes`            | The AWS emulator |
| `COGNITO`         | `@EnableCognito`        | The AWS emulator |
| `LAMBDA`          | `@EnableLambda`         | The AWS emulator |
| `KMS`             | `@EnableKms`            | The AWS emulator |
| `KINESIS`         | `@EnableKinesis`        | The AWS emulator |
| `EVENTBRIDGE`     | `@EnableEventBridge`    | The AWS emulator |
| `STEP_FUNCTIONS`  | `@EnableStepFunctions`  | The AWS emulator |

`KAFKA`, `MYSQL`, `KMS`, `KINESIS`, `EVENTBRIDGE` and `STEP_FUNCTIONS` need version 2.0.0 or newer. `MARIADB` needs version 2.2.0 or newer.

The annotation for Kafka is not called `@EnableKafka`, because Spring for Apache Kafka has one with that name. Spring's annotation switches on
`@KafkaListener` and starts no broker.

Rules:

- Put the annotations on the class or on its methods, not on both.
- On a Spring test class they belong on the class. That is every class that runs with Spring: `@SpringBootTest`, a slice such as `@DataJpaTest` or
  `@WebMvcTest`, `@SpringJUnitConfig`, and an annotation of your own that carries one of them.
- A Spring test class with `@TestExecutionListeners` of its own has to merge them with the defaults of Spring
  (`mergeMode = MergeMode.MERGE_WITH_DEFAULTS`) or to name `ContainersTestExecutionListener.class` as well. Otherwise the class fails with a message that
  says so.
- Several enabling annotations next to each other add up: `@EnablePostgres` with `@EnableWireMock` starts both containers, the same as
  listing both types in `@EnableTestContainers`.
- A subclass that carries an enabling annotation replaces the containers of its superclass; without one it inherits them.
- A `@Nested` class uses the containers of the class around it. It can add containers and stubs of its own with an annotation on the nested class. All of
  them stop when the outermost class with an enabling annotation ends, not when the nested class ends.
- On a Spring test class, a `@Nested` class that adds no containers shares the application context of the class around it.
- `REDIS` and `VALKEY` use the same properties, so only one of them can run at a time. The same holds for `POSTGRES`, `MYSQL` and
  `MARIADB`.
- `MYSQL` and `MARIADB` need their JDBC driver in the project, `com.mysql:mysql-connector-j` or `org.mariadb.jdbc:mariadb-java-client`: Testcontainers waits
  for the database with it. The library does not bring the drivers, and says so when one is missing.

## In a Spring Boot service

The service needs no test configuration. The library sets the properties that the auto-configuration of Spring Boot and of Spring Cloud AWS reads.

```java
@SpringBootTest
@EnablePostgres
class PostgresIntegrationTest {
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Test
  void shouldStoreAndReadARow() {
    jdbcTemplate.execute("create table greeting (id int primary key, content varchar(50))");
    jdbcTemplate.update("insert into greeting (id, content) values (?, ?)", 1, "hello");

    assertEquals("hello", jdbcTemplate.queryForObject("select content from greeting where id = ?", String.class, 1));
  }
}
```

The same works for `StringRedisTemplate`, `JmsTemplate`, and for `SqsTemplate`, `S3Template`, the `MailSender` for SES and the SNS, DynamoDB, Secrets
Manager and Parameter Store clients of Spring Cloud AWS. See the tests in
[`spring-boot-app`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring).

Does the context fail with "Sqs integration requires a Jackson 2 or Jackson 3 library on the classpath"? Spring Cloud AWS 4.2 needs Jackson for SQS and does
not bring it along. Add `spring-boot-starter-jackson` to the application.

Spring Cloud AWS does not configure Cognito, EventBridge, Kinesis, KMS, Lambda, Step Functions and STS, and for SES only the older `SesClient`. For
these the library sets `sts.endpoint` and `sts.region`, and the same for the others, such as `kms` and `lambda`. An application that builds these
clients itself reads the endpoint from a property, for example `@Value("${sts.endpoint}")`, and needs nothing else: the AWS SDK takes the credentials
and the region from the system properties the library sets. Creating and reading a Lambda function works; running one is not tested.

A service usually has more auto-configured clients than one test needs. A test that starts only PostgreSQL still builds a context that knows Redis and
JMS. Two ways to deal with that:

- Enable every container the service uses. The context then starts completely, as in production.
- Set `spring.main.lazy-initialization=true` for tests. A bean is then built only when a test injects it. The consumer project does this.

## Without Spring

The library recognises by itself that a project has no Spring, and from version 2.3.0 on, which is not released yet, it brings nothing of Spring. An
[annotation of your own](examples.md#an-annotation-of-your-own) works as well. Only `@AliasFor` in it needs `spring-core`, which the project then adds itself.

Take the address of a container from `ContainerRegistry`:

```java
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS})
class ClassLevelContainersTest {
  @Test
  void postgresShouldAnswerAQuery() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
      // use the connection
    }
  }

  @Test
  void sqsShouldDeliverAMessage() {
    // The client takes the credentials and the region from the system properties that the library sets
    try (SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
      // use the client
    }
  }
}
```

On a plain JUnit class the annotations can also stand on single methods. The containers then live for that method only.

### The registry

`ContainerRegistry` has one method per container type that has a class of its own: `getPostgres()`, `getMySql()`, `getMariaDb()`, `getArtemis()`,
`getKafka()`, `getWireMock()`, and for the AWS services `getDynamoDb()`, `getSqs()`, `getS3()`, `getSns()`, `getSecretsManager()`, `getParameterStore()`,
`getSts()`, `getSes()`, `getCognito()`, `getEventBridge()`, `getKinesis()`, `getKms()`, `getLambda()` and `getStepFunctions()`. The AWS methods all
return the same `AwsEmulatorContainer`, which gives the endpoint, the region and the credentials.

- `getRedis()` and `getValkey()` return the `GenericContainer` of Testcontainers.
- `ContainerRegistry.isEnabled(type)` says whether the current test asked for a container.
- Asking for a container that the test did not enable throws `ContainerNotEnabledException`.
- `WireMockContainer` is the library's own class, `io.github.mibrahimiti.containers.common.WireMockContainer`, with `getBaseUrl()` and `getPort()`.

## WireMock

```java
@EnableWireMock
@WireMockStub(path = "/api/orders")
class OrderClientTest {
  @Test
  void readsOrders() {
    // /api/orders answers 200
  }

  @Test
  @WireMockStub(path = "/api/orders", status = 500)
  void handlesAServerError() {
    // /api/orders answers 500, in this test only
  }
}
```

- The address is in the property `wiremock.server.base-url` and in `ContainerRegistry.getWireMock().getBaseUrl()`.
- The static WireMock client points at the container, so a test can add richer stubs with `WireMock.stubFor(...)`.
- `WireMockRequests.verify()` checks that every path declared with `@WireMockStub` was requested.

A `@WireMockStub` needs a WireMock container: next to no enabling annotation, or next to one that does not enable WireMock, it fails the test with
an `IllegalStateException`, with and without Spring.

## Keeping containers for the whole test run

By default containers stop when the test class or test method that started them ends, and a Spring test class gets an application context of its own.
A service with many integration test classes pays for that with a container start and a context start per class.

One setting changes it: `test-support-lib.keep-containers=true`. The library looks for it in this order, and the first place that has it decides:

1. A system property, for a single run: `mvn verify -Dtest-support-lib.keep-containers=true`.
2. For a Spring test class, the configuration of the application as Spring resolves it: `application.yml`, the file of an active profile such as
   `application-test.yml`, `@TestPropertySource`, or the environment variable `TEST_SUPPORT_LIB_KEEP_CONTAINERS`.
3. A file `test-support-lib.yml`, `test-support-lib.yaml` or `test-support-lib.properties` in `src/test/resources`.

```yaml
test-support-lib:
  keep-containers: true
```

The value is `true` or `false`. Anything else, such as `yes` or an empty value, fails the test class with a message that names the setting.

The setting has to be the same for the whole test run, because a kept container must not be stopped by a later class. Two rules follow:

- A test class that has no setting goes with the run: it keeps its containers once an earlier class has kept them. So a class without Spring works
  next to Spring test classes that take the setting from `application.yml`. Such a class that runs before any class with the setting stops its
  containers as usual, without a message. This is what happens when only some classes activate the profile that has the setting, so put it where
  every class sees it.
- A test class whose setting is `false` after an earlier class kept its containers fails with an `IllegalStateException`. Its containers are kept all
  the same, so the classes after it are not affected.

With the setting:

- A container keeps running when its test class ends. The next class that asks for the same container type gets that container, at the same address.
  Containers stop when the JVM exits.
- Spring test classes with the same containers and the same configuration share one application context, the way Spring test classes without
  containers do.
- A class still sees only what it asked for: `ContainerRegistry` and the properties cover the containers of the current class, not everything that runs.
- The AWS credentials and the region of the tests stay as system properties until the JVM exits, also for later classes without an AWS service. An application
  that still runs needs them, because an AWS client looks for its credentials with every request. In version 2.1.0 and older they went when a class ended, so
  such a client failed with "Unable to load credentials".
- The WireMock container is emptied when a class ends: its stubs and its recorded requests.

What the tests of the service have to take care of:

- Data stays. Rows, queue messages, topics with their consumer groups, buckets and cache keys of one class are there for the next one, so tests clean up
  after themselves, use names of their own, or ask for fresh containers.
- A shared application context keeps working between classes: a message listener of the application still consumes from its queue while another class
  runs.
- `REDIS` and `VALKEY` can both stay alive, and so can `POSTGRES`, `MYSQL` and `MARIADB`; a single class can still use only one of them.
- Spring keeps up to 32 application contexts, and each has a connection pool of its own on the same kept database. A service whose test classes ask
  for many different sets of containers can run out of database connections; a small pool for tests, such as
  `spring.datasource.hikari.maximum-pool-size: 2`, avoids that, or [fewer contexts at the same time](#fewer-application-contexts-at-the-same-time).

### Fewer application contexts at the same time

With kept containers Spring keeps the application contexts as well, up to 32 of them.
[spring-test-smart-context](https://github.com/seregamorph/spring-test-smart-context) by Sergey Chernov closes them early: it runs the classes with the same
configuration one after another and closes their context after the last one. The containers of this library keep running. Add version 1.5 or newer next to this
library, there is nothing to configure:

```xml
<dependency>
  <groupId>com.github.seregamorph</groupId>
  <artifactId>spring-test-smart-context</artifactId>
  <version>1.6</version>
  <scope>test</scope>
</dependency>
```

In the 44 tests of our consumer project `spring-boot-app`, up to 12 contexts were open at once with kept containers, and with that library never more than one.
The build checks this on Spring Boot 3.5 and 4.2. Without kept containers the two work together as well, but there is little to gain: a class with containers
closes its context at its end anyway.

From 1.6 on, it also warns about a class whose own `@TestExecutionListeners` replaces the listeners of Spring, because such a class keeps its context open. In
this library, such a class fails when it asks for containers, see [a listener of your own](examples.md#a-listener-of-your-own).

To see how many contexts are open in your own project, and when, add [spring-test-timeline](https://github.com/seregamorph/spring-test-timeline) by the same
author to the tests for one run. It draws the contexts, containers, threads and the memory over time into `target/spring-test-timeline.html`. In our project, 75
threads were left at the end with kept containers alone, and 19 together with spring-test-smart-context.

It decides the order of the test classes, so it does not fit a project that has set an order of its own. Its
[documentation](https://github.com/seregamorph/spring-test-smart-context#readme) says more.

### Fresh containers for one class

A test class that must start from empty containers says so:

```java
@SpringBootTest
@EnablePostgres
@FreshContainers
class ImportJobIntegrationTest {
}
```

Before the class runs, the kept container of every type it asks for is stopped and a new one starts. Spring application contexts that were built with
a replaced container are discarded, so no class is handed an address that is gone; they are built again when a class needs them. The new containers
are kept after the class like any others.

- It costs what the setting saves: a container start, and a context start for this class and for the classes that shared the replaced container. Use
  it for the few classes that need it.
- The AWS emulator serves all AWS services, so fresh `S3` also means fresh `SQS`.
- On a `@Nested` class it replaces only a kept container that the nested class is the first to add. A container that already runs for the class
  around it, or that another nested class of the same outer class has added, is in use and stays.
- On a plain JUnit class it also works on a test method that enables its own containers.
- It also works with `@TestInstance(PER_CLASS)`, where Spring builds the application context earlier.
- Without `test-support-lib.keep-containers` it changes nothing: every class gets new containers anyway.

## Other image versions

This needs version 2.0.0 or newer.

You do not have to choose an image. A test that names none runs the one of the library, which is in the [table of the README](../README.md#containers) and is
the one the library is tested with. A new version of the library can bring a newer one.

A test is worth more when it runs against the version that production runs. A project can choose the image of every container, in three places:

- **For the whole project**, in `src/test/resources/application.yaml`, or in a file `test-support-lib.yml` next to it for a project without Spring:

  ```yaml
  test-support-lib:
    images:
      postgres: postgres:15.10-alpine
      redis: redis:7.4.1
      kafka: apache/kafka:4.3.2
      aws-emulator: floci/floci:2.4.0   # for every AWS service
  ```

  Every test of the project runs these versions. A container that is not in the list, such as WireMock, runs the image of the library.

- **For one test class or test method**, on the shortcut annotation: `@EnablePostgres(image = "postgres:17.5-alpine")` or `@EnableRedis(image = "redis:7.4.1")`.
  Every shortcut annotation has it from version 2.1.0 on, in 2.0.0 only the two databases. `@EnableTestContainers` lists several types and has no image, but a
  shortcut annotation can stand next to it.

- **In an annotation of your own**, which holds the containers and versions of a team, see [the example](examples.md#an-annotation-of-your-own).

For a single run, a system property does it: `mvn verify -Dtest-support-lib.images.postgres=postgres:17.5-alpine`. That way a build can run the same tests
against several versions.

### Which image a test runs

The first of these that names an image decides. Most projects need only the last one, or the fourth:

| Order | Place                                          | Counts for                             | Example                                                  |
|-------|------------------------------------------------|----------------------------------------|----------------------------------------------------------|
| 1     | The annotation                                 | One test class or test method          | `@EnableRedis(image = "redis:7.4.1")`                    |
| 2     | A system property                              | One run                                | `mvn verify -Dtest-support-lib.images.redis=redis:7.4.1` |
| 3     | The file of the active profile                 | Tests with that profile                | `application-test.yaml`                                  |
| 4     | `application.yaml`                             | The whole project                      | `test-support-lib.images.redis: redis:7.4.1`             |
| 5     | `test-support-lib.yml`                         | The whole project, also without Spring | `test-support-lib.images.redis: redis:7.4.1`             |
| 6     | Nothing of these: **the image of the library** | Every test that names no image         | `@EnableRedis`                                           |

Each container is looked up for itself. A test with `@EnablePostgres(image = "postgres:15.10-alpine")` and `@EnableRedis` runs that PostgreSQL and the Redis of
the library.

### Profiles and settings

The file of a profile works as well. `application-test.yaml` counts when a test runs with the profile `test`, wherever that comes from:

- `@ActiveProfiles("test")` on the test class, a base class, an outer class or an annotation of your own,
- `spring.profiles.active` or `spring.profiles.include`, as a system property, as an environment variable or in `application.yaml`,
- `spring.profiles.group` or `spring.profiles.default` in `application.yaml`.

Both files can also end in `.yml`, `.yaml` or `.properties`.

An IDE that knows Spring Boot completes the names of these settings in `application.yaml` and says what they do.

| Setting                                | Containers        |
|----------------------------------------|-------------------|
| `test-support-lib.images.postgres`     | `POSTGRES`        |
| `test-support-lib.images.mysql`        | `MYSQL`           |
| `test-support-lib.images.mariadb`      | `MARIADB`         |
| `test-support-lib.images.redis`        | `REDIS`           |
| `test-support-lib.images.valkey`       | `VALKEY`          |
| `test-support-lib.images.artemis`      | `ARTEMIS`         |
| `test-support-lib.images.kafka`        | `KAFKA`           |
| `test-support-lib.images.wiremock`     | `WIREMOCK`        |
| `test-support-lib.images.aws-emulator` | Every AWS service |

- **Not in `@TestPropertySource`, an imported file or an environment variable.** The containers start before Spring does, because the application needs their
  addresses, so the library reads the files itself. It also does not see a profile that code activates while the application starts. When Spring finds
  another image than the container runs, the test fails with a message. The system property and `test-support-lib.yml` work in every case.
- The value is the whole image with its version, so it can also come from the registry of a company: `registry.example.com/team/postgres:15.10`.
  An image without a version is refused, because Docker would take the newest one.
- The library is tested with the versions in the README. Another version usually works, and whether it does is up to the project that chooses it. For
  `aws-emulator` that means another version of Floci; other emulators are not supported. For `kafka` it means `apache/kafka-native` or `apache/kafka`;
  the image of Confluent starts in another way. MariaDB does not start as `mysql`, nor MySQL as `mariadb`. For `artemis`, versions up to 2.44.0 are in the image
  `apache/activemq-artemis` and newer ones in `apache/artemis`; both work.
- A `@Nested` class uses the container of the class around it, so it cannot name another image for it.
- One emulator serves every AWS service. `@EnableSqs(image = "floci/floci:2.4.0")` next to `@EnableS3` runs that version for both, and two different ones fail
  the test.
- With [kept containers](#keeping-containers-for-the-whole-test-run) one container per type is kept. A class that asks for another version replaces it,
  which costs a container start and, with Spring, a new application context. So keep the number of versions in one project small.

## Upgrading from 2.2.0

Version 2.3.0 is not released yet. A project with Spring has nothing to do.

**A project without Spring no longer gets `spring-core` from the library.** If its code uses a class of Spring, such as `@AliasFor` in an annotation of its
own, the tests do not compile any more. Add `spring-core` to the project, in the version you want:

```xml
<dependency>
  <groupId>org.springframework</groupId>
  <artifactId>spring-core</artifactId>
  <version>7.1.1</version>
  <scope>test</scope>
</dependency>
```

Commons Codec, Commons IO and Commons Lang come in versions without the vulnerabilities that were known when 2.3.0 was made. A project that raised them itself
because of version 2.2.0 can take that away.

## Upgrading from 2.1.3

No test has to be changed for version 2.2.0, but some can behave differently:

- **PostgreSQL is a new major version.** A test that names no image now runs 19 instead of 18:

  | Container  | 2.1.3 | 2.2.0 |
  |------------|-------|-------|
  | PostgreSQL | 18.7  | 19.0  |
  | Valkey     | 9.1.5 | 9.2.2 |

  To stay on the version that production runs, [name it](#other-image-versions) for the whole project in `src/test/resources/application.yaml`:

  ```yaml
  test-support-lib:
    images:
      postgres: postgres:18.7-alpine
  ```

- **A container that does not start fails the test class with a new message.** It names every container with its image and the reason, and the other new
  containers of that class stop at once. See [a container does not start](#a-container-does-not-start).

New: [`@EnableMariaDb`](examples.md#mariadb).

## Upgrading from 2.0.0

No test has to be changed for version 2.1.0, but some can behave differently:

- **A test can fail that used another server without anyone noticing.** Before, an application with `spring.data.redis.url`, or with bootstrap servers for the
  Kafka consumer only, worked with that server while its container stood idle. Now the test uses the container, or fails and names the property. See
  [when the application names a server itself](#when-the-application-names-a-server-itself).
- **The containers run newer versions:**

  | Container        | 2.0.0  | 2.1.0  |
  |------------------|--------|--------|
  | PostgreSQL       | 18.3   | 18.7   |
  | Redis            | 8.12.0 | 8.12.2 |
  | Valkey           | 9.1.2  | 9.1.5  |
  | Artemis          | 2.44.0 | 2.58.0 |
  | WireMock         | 3.13.2 | 3.13.3 |
  | The AWS emulator | 2.4.0  | 2.7.0  |

  Artemis has a new name for its image, `apache/artemis`. A project that needs one of the old versions can [name it](#other-image-versions).
- **WireMock is stricter with files.** It no longer reads the body of a response from outside its folder for files. Only stubs that a test registers itself
  can do that, not `@WireMockStub`.
- **Testcontainers is 2.0.5 and JUnit 6.1.3**, unless the project has versions of its own.

New: every shortcut annotation can [name an image](#other-image-versions), as in `@EnableRedis(image = "redis:7.4.1")`. In 2.0.0 only the two databases could.

## Upgrading from 1.0.0

Version 2.0.0 moves the shortcut annotations into packages by kind. For most tests only the imports change.

| Package below `io.github.mibrahimiti.containers.annotations` | Annotations                                  |
|--------------------------------------------------------------|----------------------------------------------|
| The package itself                                           | `@EnableTestContainers`, `@FreshContainers`  |
| `aws`                                                        | The shortcuts of all AWS services            |
| `cache`                                                      | `@EnableRedis`, `@EnableValkey`              |
| `database`                                                   | `@EnablePostgres`, `@EnableMySql`            |
| `http`                                                       | `@EnableWireMock`, `@WireMockStub`           |
| `messaging`                                                  | `@EnableArtemis`, `@EnableKafkaContainer`    |

An IDE finds the new imports by itself. On the command line, this changes them in every Java file below `src`. It leaves an import of the whole package,
`annotations.*`, as it is:

```bash
find src -name '*.java' -exec perl -pi -e '
  s/(containers\.annotations\.)(Enable(?:Redis|Valkey);)/$1cache.$2/;
  s/(containers\.annotations\.)(EnablePostgres;)/$1database.$2/;
  s/(containers\.annotations\.)((?:EnableWireMock|WireMockStubs?);)/$1http.$2/;
  s/(containers\.annotations\.)(EnableArtemis;)/$1messaging.$2/;
  s/(containers\.annotations\.)(Enable(?!TestContainers;)\w+;)/$1aws.$2/;
' {} +
```

Two more things can matter to a test:

- A stub whose path has no slash at the start, or whose status does not exist, now fails the test. Such a path never matched a request.
- Artemis counts as started when the broker accepts connections, and no longer when its web console runs as well. Only a test that opens the console right
  after the start has to wait for it.

## Properties

Each property is set as a system property and in the application context of a Spring test class. When the containers stop, the system properties go
back to what they were before.

| Container         | Properties                                                                                                             |
|-------------------|------------------------------------------------------------------------------------------------------------------------|
| The databases     | `spring.datasource.url`, `spring.datasource.username`, `spring.datasource.password`                                    |
| Redis and Valkey  | `spring.data.redis.host`, `spring.data.redis.port`                                                                     |
| Artemis           | `spring.artemis.mode`, `spring.artemis.broker-url`, `spring.artemis.user`, `spring.artemis.password`, host and port    |
| Kafka             | `spring.kafka.bootstrap-servers`                                                                                       |
| WireMock          | `wiremock.server.port`, `wiremock.server.base-url`                                                                     |
| Each AWS service  | `spring.cloud.aws.<service>.endpoint`, `<service>.endpoint`, `<service>.region`                                        |
| S3 in addition    | `spring.cloud.aws.s3.path-style-access-enabled`                                                                        |
| Every AWS service | `spring.cloud.aws.credentials.access-key`, `spring.cloud.aws.credentials.secret-key`, `spring.cloud.aws.region.static` |
| Every AWS service | `aws.accessKeyId`, `aws.secretAccessKey`, `aws.secretKey`, `aws.region`                                                |

`<service>` is `dynamodb`, `sqs`, `s3`, `sns`, `secretsmanager` or `parameterstore`.

### When the application names a server itself

Spring Boot prefers some properties to the ones above. Without help, a test would use the server they name and not its container, so the library looks at
them in a Spring test class:

- `spring.data.redis.url` is replaced by a URL that leads to the container. The number of the database stays.
- These fail the test when they name another server than the container:

  | Container        | Properties                                                                                                                 |
  |------------------|----------------------------------------------------------------------------------------------------------------------------|
  | The databases    | `spring.datasource.hikari.jdbc-url`, `spring.flyway.url`, `spring.liquibase.url`, `spring.r2dbc.url`                       |
  | Kafka            | `spring.kafka.consumer.bootstrap-servers`, `spring.kafka.producer.bootstrap-servers`, `spring.kafka.streams.bootstrap-servers` |
  | Redis and Valkey | `spring.data.redis.cluster.nodes`, `spring.data.redis.masterreplica.nodes`, `spring.data.redis.sentinel.nodes`             |

Let the property lead to the container, for example in `src/test/resources/application.yaml`:

```yaml
spring:
  kafka:
    consumer:
      bootstrap-servers: ${spring.kafka.bootstrap-servers}
```

An address that is not a copy of another property comes from the container itself:

```java
@DynamicPropertySource
static void addresses(DynamicPropertyRegistry registry) {
  PostgreSQLContainer postgres = ContainerRegistry.getPostgres();
  registry.add("spring.r2dbc.url",
      () -> "r2dbc:postgresql://%s:%d/%s".formatted(postgres.getHost(), postgres.getFirstMappedPort(), postgres.getDatabaseName()));
}
```

Flyway and Liquibase are not checked when they are switched off, as with `spring.flyway.enabled=false`. If a test really needs a second server, set
`test-support-lib.check-addresses=false` for it, for example with `@TestPropertySource`. Clients that the application configures under names of its own are
not checked.

## What you can rely on

The annotations and the classes that this guide and the [examples](examples.md) name are the public API. Everything in
`io.github.mibrahimiti.containers.internal` belongs to the library itself: it can change or disappear in any version, so do not import it. If something you need
is only there, open an issue. See [decision 16](adr/0016-public-api-and-internal-classes.md).

## Security

The library is for tests, with test data. Three things to know:

- **Others on the network can reach the containers.** Docker opens their ports on all addresses of the machine unless it is set up in another way, and most
  containers have no password or a known one. On a network with strangers, use a firewall, and never put real data into a container.
- **Version 1 of the AWS SDK can use real credentials.** It looks at the environment variables `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` first and at the
  system properties of the library after that. When a build has real ones, give the client the credentials and the endpoint of
  `ContainerRegistry.getSqs()`, or whichever service it is, or take the variables away for the tests. Version 2 looks at the system properties first.
- **Use a current Java.** The library runs on the JDK of your project. Java 17, 21 and 25 had a critical vulnerability, CVE-2026-114938, that is fixed in
  17.0.21.1, 21.0.13.1 and 25.0.5.1.

## What the AWS emulator does not check

The emulator accepts requests that AWS would reject for missing permissions. A missing queue policy for an SNS subscription, or a role whose trust
policy does not name the caller, passes in these tests and fails on AWS. See [decision 1](adr/0001-floci-as-aws-emulator.md).
