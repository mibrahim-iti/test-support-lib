# Examples

One example per way to use the library, each a test class you can copy. The [guide](usage.md) explains the rules behind them; this page only shows how
it looks.

Every example says where the build runs it. An example that the build does not run says so.

| I want to                                                      | Example                                                                                    |
|----------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| Set the library up and see it work                             | [Before you start](#before-you-start)                                                      |
| Test a Spring Boot service against a real database             | [A database](#a-database), [MySQL](#mysql), [MariaDB](#mariadb)                            |
| Run another version of a container                             | [Your own image versions](#your-own-image-versions)                                        |
| Start more than one container                                  | [Several containers](#several-containers)                                                  |
| Start only what one test needs in a service with many backends | [Only some of the backends](#only-some-of-the-backends)                                    |
| Use a slice test such as `@DataJpaTest`                        | [A slice test](#a-slice-test)                                                              |
| Put the containers and versions of my team into one annotation | [An annotation of your own](#an-annotation-of-your-own)                                    |
| Share the annotations through a base class                     | [A base class](#a-base-class)                                                              |
| Use a `TestExecutionListener` of my own                        | [A listener of your own](#a-listener-of-your-own)                                          |
| Group tests in nested classes                                  | [Nested classes](#nested-classes)                                                          |
| Use Redis, Valkey, JMS or Kafka                                | [A cache](#a-cache), [A message broker](#a-message-broker), [Kafka](#kafka)                |
| Call AWS services through Spring Cloud AWS                     | [AWS services](#aws-services)                                                              |
| Call an AWS service that Spring Cloud AWS does not configure   | [AWS services without Spring Cloud AWS](#aws-services-without-spring-cloud-aws)            |
| Have a key, a queue or a bucket before the application starts  | [Before the application starts](#before-the-application-starts)                            |
| Stand in for a remote HTTP service                             | [A remote HTTP service](#a-remote-http-service), [Richer stubs](#richer-stubs)             |
| Check that the application called the remote service           | [Verifying the calls](#verifying-the-calls)                                                |
| Test without Spring                                            | [Without Spring](#without-spring), [Containers for one method](#containers-for-one-method) |
| Ask the library what runs                                      | [The registry](#the-registry)                                                              |
| Make a long test run faster                                    | [Keeping containers](#keeping-containers)                                                  |
| Start one class or one method from empty containers            | [Fresh containers](#fresh-containers)                                                      |
| Understand an error of the library                             | [Messages you may see](#messages-you-may-see)                                              |

## Before you start

You need Java 17 or newer and a running Docker. Then:

**1. Add the library.** It is on Maven Central:

```xml
<dependency>
  <groupId>io.github.mibrahim-iti</groupId>
  <artifactId>test-support-lib-containers</artifactId>
  <version>2.3.0</version>
  <scope>test</scope>
</dependency>
```

```kotlin
dependencies {
  testImplementation("io.github.mibrahim-iti:test-support-lib-containers:2.3.0")
}
```

**2. On Spring Boot 3.5, select Testcontainers 2.** With `spring-boot-starter-parent` one property does it; without the parent, see
[On Spring Boot 3.5](usage.md#on-spring-boot-35). Spring Boot 4 and projects without Spring Boot need nothing here.

```xml
<properties>
  <testcontainers.version>2.0.5</testcontainers.version>
</properties>
```

With Gradle and the plugin `io.spring.dependency-management`, it is one line in `build.gradle.kts`. [Gradle](usage.md#gradle) has the rest: the other ways
to manage versions, the lines that make Gradle run JUnit tests, and the same in Groovy.

```kotlin
extra["testcontainers.version"] = "2.0.5"
```

**3. Run a first test.** It works in every project, with and without Spring. The first run takes longer, because Docker downloads the image.

```java
@EnablePostgres
class FirstContainerTest {
  @Test
  void shouldStartAContainer() {
    assertTrue(ContainerRegistry.getPostgres().isRunning());
  }
}
```

In the build: [`FirstContainerTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/FirstContainerTest.java).

The library brings Testcontainers, the client of WireMock and JUnit. It does not bring what the application itself uses: a test with Spring needs
`spring-boot-starter-test`, a test with a database its driver, and a test with an AWS service the client of that service.

The types of the library come from these packages:

```java
import io.github.mibrahimiti.containers.annotations.*;            // @EnableTestContainers, @FreshContainers
import io.github.mibrahimiti.containers.annotations.aws.*;        // @EnableSqs, @EnableS3 and the other AWS services
import io.github.mibrahimiti.containers.annotations.cache.*;      // @EnableRedis, @EnableValkey
import io.github.mibrahimiti.containers.annotations.database.*;   // @EnablePostgres, @EnableMySql, @EnableMariaDb
import io.github.mibrahimiti.containers.annotations.http.*;       // @EnableWireMock, @WireMockStub
import io.github.mibrahimiti.containers.annotations.messaging.*;  // @EnableArtemis, @EnableKafkaContainer
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.*;               // ContainerRegistry, WireMockRequests
```

In version 1.0.0 all annotations are in `io.github.mibrahimiti.containers.annotations`. The packages below it came with version 2.0.0; see
[Upgrading from 1.0.0](usage.md#upgrading-from-100).

## A database

The service needs no test configuration: the library sets `spring.datasource.url`, the user and the password.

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

`@EnableTestContainers({ContainerType.POSTGRES})` does the same as the shortcut.

In the build: [`PostgresIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/PostgresIntegrationTest.java).

## MySQL

`@EnableMySql` needs version 2.0.0 or newer. The properties are the same as for PostgreSQL, so the test looks the same:

```java
@SpringBootTest
@EnableMySql
class MySqlIntegrationTest {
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

- The project needs the JDBC driver, `com.mysql:mysql-connector-j`. An application on MySQL has it already.
- One test class can use one of PostgreSQL, MySQL and MariaDB: they are announced through the same properties.
- The user `test` may work in the database `test` and nowhere else. A test that creates another database connects as `root`, whose password is also `test`.
- `@EnableMySql(image = "mysql:8.4.13")` runs another version, the way [your own image versions](#your-own-image-versions) shows for PostgreSQL. MariaDB
  does not start here; it has an annotation of its own.

In the build: [`MySqlIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/MySqlIntegrationTest.java) and, without
Spring, [`MySqlTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/MySqlTest.java).

## MariaDB

`@EnableMariaDb` needs version 2.2.0 or newer. Everything is the same as for [MySQL](#mysql), with another annotation and another driver:

```java
@SpringBootTest
@EnableMariaDb
class MariaDbIntegrationTest {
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

- The project needs the JDBC driver, `org.mariadb.jdbc:mariadb-java-client`. The address starts with `jdbc:mariadb:`, which the driver of MySQL does not accept.
- The address ends with `?sslMode=disable`. From version 4 on, the driver wants an encrypted connection by default, and an older MariaDB such as 10.11 does not
  offer one. With this option, versions 3.5 and 4 of the driver work with every MariaDB.
- The container runs the long-term version of MariaDB. `@EnableMariaDb(image = "mariadb:11.8.10")` runs another one.

In the build: [`MariaDbIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/MariaDbIntegrationTest.java) and, without
Spring, [`MariaDbTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/MariaDbTest.java).

## Your own image versions

A test that names no image runs the one of the library. To run the version that production runs, set it once for every test of the project. This needs
version 2.0.0 or newer:

```yaml
# src/test/resources/application.yaml, or test-support-lib.yml in a project without Spring
test-support-lib:
  images:
    postgres: postgres:17.5-alpine
    redis: redis:7.4.1
    kafka: apache/kafka:4.3.2
```

Only the containers in the list change. The names for all of them are in [Using the library](usage.md#profiles-and-settings).

The file of a profile can set another version for the tests that run with that profile:

```yaml
# src/test/resources/application-previous.yaml
test-support-lib:
  images:
    postgres: postgres:16.9-alpine
```

```java
@DataJpaTest
@ActiveProfiles("previous")
@EnablePostgres
class ProfilePostgresIntegrationTest {
  // Runs with PostgreSQL 16.9
}
```

A single test can name another one, for example to try an upgrade or to prove that the old version still works. The annotation wins over the files:

```java
@EnablePostgres(image = "postgres:15.10-alpine")
class OwnPostgresVersionTest {
  @Test
  void shouldRunTheVersionOfTheAnnotation() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword())) {
      assertTrue(connection.getMetaData().getDatabaseProductVersion().startsWith("15.10"));
    }
  }
}
```

It works the same with Spring. From version 2.1.0 on every shortcut annotation can do it, in 2.0.0 only the two databases:

```java
@SpringBootTest
@EnablePostgres                                      // the version of the project, or of the library
@EnableRedis(image = "redis:7.4.1")
@EnableKafkaContainer(image = "apache/kafka:4.3.2")
class OrderServiceTest {
}
```

The same version on many test classes belongs into the file above or into [an annotation of your own](#an-annotation-of-your-own).

The AWS services share one emulator, so the image of one annotation counts for all of them:

```java
@EnableS3
@EnableSqs(image = "floci/floci:2.4.0")
class OwnEmulatorVersionTest {
  // S3 and SQS both run in floci/floci:2.4.0
}
```

In the build: [`OwnPostgresVersionTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/OwnPostgresVersionTest.java) and
[`ProjectPostgresVersionTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/ProjectPostgresVersionTest.java) without
Spring. With Spring, `spring-boot-jpa-app` sets it in
[`application.yaml`](../consumer-tests/spring-boot-jpa-app/src/test/resources/application.yaml), and
[`OlderPostgresIntegrationTest`](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-4.2/com/example/consumer/jpa/OlderPostgresIntegrationTest.java)
names another version and
[`ProfilePostgresIntegrationTest`](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-4.2/com/example/consumer/jpa/ProfilePostgresIntegrationTest.java)
takes one from a profile.
[`OlderRedisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/OlderRedisIntegrationTest.java) names a Redis and
[`OwnEmulatorVersionTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/OwnEmulatorVersionTest.java) an emulator.

## Several containers

List the types in one annotation, or put shortcuts next to each other. Both start the same containers.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS, ContainerType.WIREMOCK})
class OrderServiceTest {
}

@SpringBootTest
@EnablePostgres
@EnableSqs
@EnableWireMock
class OrderServiceTest {
}
```

The containers start in parallel. The AWS services share one emulator container, so a second AWS service starts no second container.

In the build:
[`AllContainersIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AllContainersIntegrationTest.java) and
[`NestedClassesIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/NestedClassesIntegrationTest.java).

## Only some of the backends

A service with a database, a cache and a broker has beans for all three. A test that starts only the database would fail while Spring builds the beans
of the other two. Lazy initialisation in the test configuration avoids that: a bean is built when a test uses it.

```yaml
# src/test/resources/application.yaml
spring:
  main:
    lazy-initialization: true
```

```java
@SpringBootTest
@EnableRedis
class RedisIntegrationTest {
  // No database and no broker run here, and the context starts all the same
}
```

A test that wants the whole application switches it off and enables every container:

```java
@SpringBootTest(properties = "spring.main.lazy-initialization=false")
@EnableTestContainers({ContainerType.ARTEMIS, ContainerType.POSTGRES, ContainerType.REDIS, ContainerType.SQS, ContainerType.WIREMOCK})
class AllContainersIntegrationTest {
}
```

An annotation without a type starts nothing: `@EnableTestContainers` alone is allowed and has no effect.

In the build: [`application.yaml`](../consumer-tests/spring-boot-app/src/test/resources/application.yaml) of the consumer project,
[`AllContainersIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AllContainersIntegrationTest.java) and
[`EmptyEnableTestContainersTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/EmptyEnableTestContainersTest.java).

## A slice test

A slice test is a Spring test class like one with `@SpringBootTest`: the annotations go on the class, and the application context knows the containers.

```java
@DataJpaTest(properties = "spring.jpa.hibernate.ddl-auto=create-drop")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnablePostgres
class GreetingRepositoryIntegrationTest {
  @Autowired
  private GreetingRepository greetings;

  @Test
  void shouldSaveAndFindAnEntity() {
    Greeting saved = greetings.saveAndFlush(new Greeting("hello"));

    assertTrue(greetings.findByContent("hello").isPresent());
    assertEquals(saved.getId(), greetings.findByContent("hello").get().getId());
  }
}
```

- `@DataJpaTest` replaces the data source of the application with an embedded database unless it is told not to. Without the second line the Postgres
  container starts and is not used, or the test fails because no embedded database is on the classpath. `@JdbcTest` and `@DataJdbcTest` do the same.
- The container starts empty. Here Hibernate creates the tables; a service with Flyway or Liquibase lets its migrations do that.
- Spring Boot 4 moved the slice annotations: `@DataJpaTest` is in `org.springframework.boot.data.jpa.test.autoconfigure` and comes with the starter
  `spring-boot-starter-data-jpa-test`, `@AutoConfigureTestDatabase` is in `org.springframework.boot.jdbc.test.autoconfigure`. On Spring Boot 3.5 they
  are in `org.springframework.boot.test.autoconfigure.orm.jpa` and `org.springframework.boot.test.autoconfigure.jdbc` and come with
  `spring-boot-starter-test`. The annotations of the library are the same on both.
- The same holds for `@WebMvcTest`, `@JsonTest`, `@SpringJUnitConfig` and for an annotation of your own that carries one of them.

With `@WebMvcTest` a container usually stands in for the remote service that a controller calls:

```java
@WebMvcTest(GreetingController.class)
@EnableWireMock
@WireMockStub(path = "/api/greeting", status = 503)
class GreetingControllerTest {
  @Autowired
  private MockMvc mockMvc;

  @Test
  void shouldAnswerWhenTheRemoteServiceIsDown() throws Exception {
    mockMvc.perform(get("/greeting")).andExpect(status().isOk());
  }
}
```

On Spring Boot 4 it is in `org.springframework.boot.webmvc.test.autoconfigure` and comes with the starter `spring-boot-starter-webmvc-test`.

In the build: `GreetingRepositoryIntegrationTest` of the consumer project
[`spring-boot-jpa-app`](../consumer-tests/spring-boot-jpa-app), once for
[Spring Boot 3.5](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-3.5/com/example/consumer/jpa/GreetingRepositoryIntegrationTest.java) and once
for [Spring Boot 4.2](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-4.2/com/example/consumer/jpa/GreetingRepositoryIntegrationTest.java). The
library's own [`SliceTestIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/SliceTestIntegrationTest.java) runs
`@JsonTest` with a WireMock container, and
[`SpringWithoutBootIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/SpringWithoutBootIntegrationTest.java) runs
`@SpringJUnitConfig`.
[`WebMvcSliceIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WebMvcSliceIntegrationTest.java) runs
`@WebMvcTest`, on Spring Boot 3.5 only.

## An annotation of your own

A team that writes the same annotations on every test class can put them into one.

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@EnablePostgres
@EnableWireMock
public @interface IntegrationTest {
}

@IntegrationTest
class OrderServiceTest {
}
```

It can also fix the versions of the team. For the databases that works from version 2.0.0 on, for the other containers from 2.1.0:

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@EnablePostgres(image = "postgres:17.5-alpine")
@EnableRedis(image = "redis:7.4.1")
public @interface IntegrationTest {
}
```

With `@AliasFor` a single test can still choose another version than the team:

```java
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@EnableRedis
public @interface TeamRedis {
  @AliasFor(annotation = EnableRedis.class, attribute = "image")
  String version() default "redis:7.4.1";
}

@TeamRedis                             // redis:7.4.1
@TeamRedis(version = "redis:8.0.2")    // redis:8.0.2
```

`@AliasFor` is `org.springframework.core.annotation.AliasFor`. A project without Spring has to add `spring-core` for it, see
[upgrading from 2.2.0](usage.md#upgrading-from-220). It can also do without: an annotation of the library next to the one of the team wins. The element can have
any name, `version` is only an example.

In the build:
[`TeamAnnotationIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/TeamAnnotationIntegrationTest.java) with Spring
and a WireMock container, [`TeamContainersTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/TeamContainersTest.java) without Spring,
and [`TeamRedisTest`](../consumer-tests/plain-junit-spring-core/src/test/java/com/example/consumer/alias/TeamRedisTest.java) with `@AliasFor` and `spring-core`.

## A base class

A subclass inherits the enabling annotations of its superclass. A subclass with an enabling annotation of its own replaces them all.

```java
@SpringBootTest
@EnablePostgres
@EnableWireMock
abstract class IntegrationTestBase {
}

class OrderServiceTest extends IntegrationTestBase {
  // PostgreSQL and WireMock
}

@EnableRedis
class CacheTest extends IntegrationTestBase {
  // Redis only: the annotation of the subclass replaces the ones of the base class
}
```

In the build: [`EnabledContainersTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/EnabledContainersTest.java) checks which
containers such classes ask for;
[`SharedContainersCheck`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/SharedContainersCheck.java) is a base class that
two test classes extend.

## A listener of your own

`@TestExecutionListeners` replaces the listeners of Spring, and the library is one of them. Merge with the defaults, so both run:

```java
@SpringBootTest
@EnableWireMock
@TestExecutionListeners(listeners = ListenerOfTheService.class, mergeMode = TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS)
class OrderServiceTest {
}
```

Where merging is not wanted, name the listener of the library as well:
`@TestExecutionListeners({ListenerOfTheService.class, ContainersTestExecutionListener.class})`. It is in `io.github.mibrahimiti.containers.listeners`.
Without one of the two the class fails with a message that says so.

In the build: [`OwnListenerIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/OwnListenerIntegrationTest.java) and
[`ListenerRegistrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/ListenerRegistrationTest.java).

## Nested classes

A `@Nested` class uses the containers, and on a Spring test class the application context, of the class around it.

```java
@SpringBootTest
@EnablePostgres
@EnableWireMock
@WireMockStub(path = "/api/greeting")
class NestedClassesIntegrationTest {
  @Autowired
  private JdbcTemplate jdbcTemplate;

  @Nested
  class TheDatabase {
    @Test
    void shouldAnswerAQuery() {
      assertEquals(1, jdbcTemplate.queryForObject("select 1", Integer.class));
    }
  }

  @Nested
  class TheRemoteService {
    @Test
    @WireMockStub(path = "/api/greeting", status = 500)
    void shouldHandleAServerError() {
      // /api/greeting answers 500, in this test only
    }
  }
}
```

A nested class can also add a container of its own. It runs next to the ones of the outer class, and all of them stop when the outer class ends.

```java
@EnablePostgres
class NestedClassesTest {
  @Nested
  @EnableValkey
  class WithACacheOfItsOwn {
    @Test
    void shouldRunItsContainerNextToTheOnesOfTheOuterClass() {
      assertTrue(ContainerRegistry.getValkey().isRunning());
      assertTrue(ContainerRegistry.getPostgres().isRunning());
    }
  }
}
```

In the build:
[`NestedClassesIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/NestedClassesIntegrationTest.java) and, without
Spring, [`NestedClassesTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/NestedClassesTest.java).

## A cache

```java
@SpringBootTest
@EnableRedis
class RedisIntegrationTest {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldStoreAndReadAValue() {
    redisTemplate.opsForValue().set("greeting", "hello");

    assertEquals("hello", redisTemplate.opsForValue().get("greeting"));
  }
}
```

`@EnableValkey` gives a Valkey container under the same properties, so the test does not change. A class can use one of the two, not both.

In the build: [`RedisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/RedisIntegrationTest.java) and
[`ValkeyIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/ValkeyIntegrationTest.java).

## A message broker

```java
@SpringBootTest
@EnableArtemis
class ArtemisIntegrationTest {
  @Autowired
  private JmsTemplate jmsTemplate;

  @Test
  void shouldSendAndReceiveAMessage() {
    jmsTemplate.setReceiveTimeout(10_000);

    jmsTemplate.convertAndSend("orders", "order 1");

    assertEquals("order 1", jmsTemplate.receiveAndConvert("orders"));
  }
}
```

In the build: [`ArtemisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/ArtemisIntegrationTest.java).

A test with a real broker can also show what a mock cannot: which messages come back when a service dies. This one reads messages in a transacted session in a
second JVM, kills that JVM before the commit, and reads the same messages again:

```java
@Test
void shouldDeliverTheMessagesAgainWhenTheServiceDiesBeforeTheCommit() throws IOException, InterruptedException, JMSException {
  MESSAGES.forEach(message -> jmsTemplate.convertAndSend("crash", message));

  Process archiver = startArchiver("crash");
  try (BufferedReader output = archiver.inputReader()) {
    assertTrue(output.lines().anyMatch(ArchiverThatDies.BATCH_IS_READ::equals), "The archiver did not read the messages");
  } finally {
    archiver.destroyForcibly().waitFor();
  }

  assertEquals(MESSAGES, readAndCommit("crash"));
}
```

Artemis waits for a silent client before it gives the messages to another one, by default for one minute. The test sets `connectionTTL` to five seconds.

In the build:
[`MessagesSurviveACrashIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/MessagesSurviveACrashIntegrationTest.java).

## Kafka

`@EnableKafkaContainer` needs version 2.0.0 or newer. The library sets `spring.kafka.bootstrap-servers`, so the template and the listeners of the
application connect to the container:

```java
@SpringBootTest
@EnableKafkaContainer
class KafkaIntegrationTest {
  @Autowired
  private ConsumerFactory<String, String> consumerFactory;
  @Autowired
  private KafkaTemplate<String, String> kafkaTemplate;

  @Test
  void shouldSendAndReceiveAMessage() throws Exception {
    // A template that reads as well needs the consumers of the application
    kafkaTemplate.setConsumerFactory(consumerFactory);

    RecordMetadata sent = kafkaTemplate.send("orders", "order 1").get(30, TimeUnit.SECONDS).getRecordMetadata();

    ConsumerRecord<String, String> received = kafkaTemplate.receive(sent.topic(), sent.partition(), sent.offset());
    assertEquals("order 1", received.value());
  }
}
```

- **A listener that misses the first message.** A new consumer group reads only what arrives after it has joined. The library does not change that, because
  the application may rely on it. A test sets `spring.kafka.consumer.auto-offset-reset: earliest` when it sends before the listener is ready.
- **Lazy beans.** With [lazy initialisation](#only-some-of-the-backends) a listener does not start by itself. Mark its bean with `@Lazy(false)`.
- **On Spring Boot 4** the application needs `spring-boot-starter-kafka`; on Spring Boot 3.5 `spring-kafka` is enough.
- **Or `@EmbeddedKafka` of Spring?** It needs no Docker and is enough for a Spring project that only wants to see its listener at work. The container runs the
  version you choose, works without Spring and stands next to the other annotations.

Without Spring the address comes from the registry:

```java
@EnableKafkaContainer
class KafkaTest {
  @Test
  void shouldReadWhatWasSent() {
    String address = ContainerRegistry.getKafka().getBootstrapServers();
    // Give it to KafkaProducer and KafkaConsumer as bootstrap.servers
  }
}
```

In the build: [`KafkaIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/KafkaIntegrationTest.java) and, without
Spring, [`KafkaTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/KafkaTest.java).
[`KafkaListenerIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/KafkaListenerIntegrationTest.java) runs a
`@KafkaListener`.

## AWS services

With Spring Cloud AWS the clients and templates of the application reach the emulator without any configuration: the endpoint, the region and the
credentials come from the library. One emulator container serves every service, so enable the ones the test uses.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.DYNAMODB, ContainerType.PARAMETER_STORE, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SES,
    ContainerType.SNS, ContainerType.SQS})
class AwsIntegrationTest {
  @Autowired
  private DynamoDbClient dynamoDb;
  @Autowired
  private MailSender mailSender;
  @Autowired
  private S3Template s3Template;
  @Autowired
  private SecretsManagerClient secretsManager;
  @Autowired
  private SesClient ses;
  @Value("${ses.endpoint}")
  private URI sesEndpoint;
  @Autowired
  private SnsClient sns;
  @Autowired
  private SqsTemplate sqsTemplate;
  @Autowired
  private SsmClient ssm;

  @Test
  void dynamoDbShouldStoreAndReadAnItem() {
    dynamoDb.createTable(request -> request
        .tableName("orders")
        .billingMode(BillingMode.PAY_PER_REQUEST)
        .keySchema(KeySchemaElement.builder().attributeName("id").keyType(KeyType.HASH).build())
        .attributeDefinitions(AttributeDefinition.builder().attributeName("id").attributeType(ScalarAttributeType.S).build()));
    dynamoDb.waiter().waitUntilTableExists(request -> request.tableName("orders"));
    Map<String, AttributeValue> key = Map.of("id", AttributeValue.fromS("1"));

    dynamoDb.putItem(request -> request.tableName("orders").item(Map.of("id", AttributeValue.fromS("1"), "state", AttributeValue.fromS("new"))));

    assertEquals("new", dynamoDb.getItem(request -> request.tableName("orders").key(key).consistentRead(true)).item().get("state").s());
  }

  @Test
  void parameterStoreShouldStoreAndReadAParameter() {
    ssm.putParameter(request -> request.name("/consumer/feature").value("on").type(ParameterType.STRING));

    assertEquals("on", ssm.getParameter(request -> request.name("/consumer/feature")).parameter().value());
  }

  @Test
  void s3ShouldStoreAndReadAnObject() throws IOException {
    s3Template.createBucket("documents");

    s3Template.upload("documents", "greeting.txt", new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

    assertEquals("hello", s3Template.download("documents", "greeting.txt").getContentAsString(StandardCharsets.UTF_8));
  }

  @Test
  void secretsManagerShouldStoreAndReadASecret() {
    secretsManager.createSecret(request -> request.name("consumer/password").secretString("s3cret"));

    assertEquals("s3cret", secretsManager.getSecretValue(request -> request.secretId("consumer/password")).secretString());
  }

  @Test
  void sesShouldSendAnEmail() throws IOException {
    ses.verifyEmailIdentity(request -> request.emailAddress("shop@example.com"));
    SimpleMailMessage mail = new SimpleMailMessage();
    mail.setFrom("shop@example.com");
    mail.setTo("customer@example.com");
    mail.setSubject("Your order");
    mail.setText("Order 1 is on its way");

    mailSender.send(mail);

    try (InputStream sentMails = sesEndpoint.resolve("/_aws/ses?email=shop@example.com").toURL().openStream()) {
      assertTrue(new String(sentMails.readAllBytes(), StandardCharsets.UTF_8).contains("Order 1 is on its way"), "The mail did not arrive");
    }
  }

  @Test
  void snsShouldAcceptAMessage() {
    String topicArn = sns.createTopic(request -> request.name("events")).topicArn();

    assertNotNull(sns.publish(request -> request.topicArn(topicArn).message("something happened")).messageId());
  }

  @Test
  void sqsShouldDeliverAMessage() {
    sqsTemplate.send("orders", "order 1");

    Optional<Message<String>> received = sqsTemplate.receive("orders", String.class);

    assertTrue(received.isPresent(), "No message arrived");
    assertEquals("order 1", received.get().getPayload());
  }
}
```

Each service also has a shortcut: `@EnableDynamoDb`, `@EnableParameterStore`, `@EnableS3`, `@EnableSecretsManager`, `@EnableSes`, `@EnableSns` and
`@EnableSqs`.

SES sends only from a verified address, so the test verifies the sender first. The emulator delivers no mail: it keeps every mail and shows it at
`/_aws/ses`, where the test reads it. That address belongs to the emulator and does not exist on AWS.

In the build: [`AwsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AwsIntegrationTest.java).

## AWS services without Spring Cloud AWS

Spring Cloud AWS does not configure Cognito, EventBridge, Kinesis, KMS, Lambda, Step Functions and STS, and for SES it configures only the older
`SesClient`, not `SesV2Client`. The application builds such a client itself and takes the endpoint from the property `<name>.endpoint`. The client
reads the credentials and the region from the system properties that the library sets. EventBridge, Kinesis, KMS and Step Functions need version
2.0.0 or newer.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.COGNITO, ContainerType.EVENTBRIDGE, ContainerType.KINESIS, ContainerType.KMS, ContainerType.LAMBDA, ContainerType.SES,
    ContainerType.SQS, ContainerType.STEP_FUNCTIONS, ContainerType.STS})
class AwsIntegrationTest {
  private static final String GREETING_WORKFLOW = """
      {
        "StartAt": "Greet",
        "States": {
          "Greet": {"Type": "Pass", "Result": {"greeting": "hello"}, "End": true}
        }
      }
      """;

  @Value("${cognito.endpoint}")
  private URI cognitoEndpoint;
  @Value("${eventbridge.endpoint}")
  private URI eventBridgeEndpoint;
  @Value("${kinesis.endpoint}")
  private URI kinesisEndpoint;
  @Value("${kms.endpoint}")
  private URI kmsEndpoint;
  @Value("${lambda.endpoint}")
  private URI lambdaEndpoint;
  @Value("${ses.endpoint}")
  private URI sesEndpoint;
  @Autowired
  private SqsAsyncClient sqs;
  @Autowired
  private SqsTemplate sqsTemplate;
  @Value("${stepfunctions.endpoint}")
  private URI stepFunctionsEndpoint;
  @Value("${sts.endpoint}")
  private URI stsEndpoint;

  @Test
  void cognitoShouldCreateAUserPool() {
    try (CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.builder().endpointOverride(cognitoEndpoint).build()) {
      assertNotNull(cognito.createUserPool(request -> request.poolName("customers")).userPool().id());
    }
  }

  @Test
  void eventBridgeShouldDeliverAnEventToAQueue() {
    String queueUrl = sqs.createQueue(request -> request.queueName("placed-orders")).join().queueUrl();
    String queueArn = sqs.getQueueAttributes(request -> request.queueUrl(queueUrl).attributeNames(QueueAttributeName.QUEUE_ARN))
        .join()
        .attributes()
        .get(QueueAttributeName.QUEUE_ARN);
    try (EventBridgeClient eventBridge = EventBridgeClient.builder().endpointOverride(eventBridgeEndpoint).build()) {
      eventBridge.putRule(request -> request.name("placed-orders").eventPattern("{\"source\": [\"shop\"]}"));
      eventBridge.putTargets(request -> request.rule("placed-orders").targets(target -> target.id("queue").arn(queueArn)));

      eventBridge.putEvents(request -> request.entries(entry -> entry.source("shop").detailType("order placed").detail("{\"order\": \"order 1\"}")));
    }

    Optional<Message<String>> received = sqsTemplate.receive("placed-orders", String.class);
    assertTrue(received.isPresent(), "No event arrived");
    assertTrue(received.get().getPayload().contains("order 1"), "Unexpected event " + received.get().getPayload());
  }

  @Test
  void kinesisShouldReturnARecord() {
    try (KinesisClient kinesis = KinesisClient.builder().endpointOverride(kinesisEndpoint).build()) {
      kinesis.createStream(request -> request.streamName("orders").shardCount(1));
      kinesis.waiter().waitUntilStreamExists(request -> request.streamName("orders"));

      String shardId = kinesis.putRecord(request -> request.streamName("orders").partitionKey("1").data(SdkBytes.fromUtf8String("order 1"))).shardId();

      String shardIterator = kinesis.getShardIterator(request -> request
          .streamName("orders")
          .shardId(shardId)
          .shardIteratorType(ShardIteratorType.TRIM_HORIZON))
          .shardIterator();
      assertEquals("order 1", kinesis.getRecords(request -> request.shardIterator(shardIterator)).records().get(0).data().asUtf8String());
    }
  }

  @Test
  void kmsShouldDecryptWhatItEncrypted() {
    try (KmsClient kms = KmsClient.builder().endpointOverride(kmsEndpoint).build()) {
      String keyId = kms.createKey().keyMetadata().keyId();

      SdkBytes encrypted = kms.encrypt(request -> request.keyId(keyId).plaintext(SdkBytes.fromUtf8String("hello"))).ciphertextBlob();

      assertEquals("hello", kms.decrypt(request -> request.ciphertextBlob(encrypted)).plaintext().asUtf8String());
    }
  }

  @Test
  void lambdaShouldListItsFunctions() {
    try (LambdaClient lambda = LambdaClient.builder().endpointOverride(lambdaEndpoint).build()) {
      assertNotNull(lambda.listFunctions().functions());
    }
  }

  @Test
  void sesV2ShouldSendAnEmail() {
    try (SesV2Client sesV2 = SesV2Client.builder().endpointOverride(sesEndpoint).build()) {
      sesV2.createEmailIdentity(request -> request.emailIdentity("sender@example.com"));

      assertNotNull(sesV2.sendEmail(request -> request
          .fromEmailAddress("sender@example.com")
          .destination(destination -> destination.toAddresses("receiver@example.com"))
          .content(content -> content.simple(message -> message
              .subject(subject -> subject.data("Greeting"))
              .body(body -> body.text(text -> text.data("hello"))))))
          .messageId());
    }
  }

  @Test
  @Timeout(30)
  void stepFunctionsShouldRunAStateMachine() throws InterruptedException {
    try (SfnClient stepFunctions = SfnClient.builder().endpointOverride(stepFunctionsEndpoint).build()) {
      String stateMachineArn = stepFunctions.createStateMachine(request -> request
          .name("greeting")
          .roleArn("arn:aws:iam::000000000000:role/greeting")
          .definition(GREETING_WORKFLOW))
          .stateMachineArn();

      String executionArn = stepFunctions.startExecution(request -> request.stateMachineArn(stateMachineArn)).executionArn();

      // The state machine runs in the background
      DescribeExecutionResponse execution = stepFunctions.describeExecution(request -> request.executionArn(executionArn));
      while (execution.status() == ExecutionStatus.RUNNING) {
        Thread.sleep(100);
        execution = stepFunctions.describeExecution(request -> request.executionArn(executionArn));
      }
      assertEquals(ExecutionStatus.SUCCEEDED, execution.status());
      assertTrue(execution.output().contains("hello"), "Unexpected output " + execution.output());
    }
  }

  @Test
  void stsShouldKnowTheCaller() {
    try (StsClient sts = StsClient.builder().endpointOverride(stsEndpoint).build()) {
      assertTrue(sts.getCallerIdentity().account().matches("\\d{12}"));
    }
  }
}
```

The shortcuts are `@EnableCognito`, `@EnableEventBridge`, `@EnableKinesis`, `@EnableKms`, `@EnableLambda`, `@EnableSes`, `@EnableStepFunctions` and
`@EnableSts`. Creating and reading a Lambda function works; running one is not tested. Without Spring the endpoint comes from the registry, see
[Without Spring](#without-spring).

On AWS a queue takes events only when its policy allows EventBridge to send them. The emulator does not check that, so the EventBridge test passes
without the policy.

In the build: [`AwsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AwsIntegrationTest.java) and, without
Spring, [`StsShortcutTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/StsShortcutTest.java).

## Before the application starts

The library connects the application to the emulator, and the emulator starts empty. An application that expects a key, a queue, a bucket or a secret at
its start gets it from a `@DynamicPropertySource` method: the containers run by then, and Spring builds the application after it. The method can also give
the application a value that is only known then, such as the id of the key.

```java
@SpringBootTest
@EnableKms
class KeyBeforeStartIntegrationTest {
  @Value("${orders.key-id}")
  private String keyId;
  @Value("${kms.endpoint}")
  private URI kmsEndpoint;

  @DynamicPropertySource
  static void createKey(DynamicPropertyRegistry registry) {
    try (KmsClient kms = KmsClient.builder().endpointOverride(ContainerRegistry.getKms().getEndpoint()).build()) {
      String keyId = kms.createKey().keyMetadata().keyId();
      kms.createAlias(request -> request.aliasName("alias/orders").targetKeyId(keyId));
      registry.add("orders.key-id", () -> keyId);
    }
  }

  @Test
  void applicationShouldFindItsKey() {
    try (KmsClient kms = KmsClient.builder().endpointOverride(kmsEndpoint).build()) {
      assertEquals(keyId, kms.describeKey(request -> request.keyId("alias/orders")).keyMetadata().keyId());
    }
  }
}
```

An application that finds the key by its alias needs no property. The same works for the other AWS services, with their own client.

A plain JUnit test has no application that starts, so it creates what it needs in `@BeforeAll` or in the test itself.

In the build: [`KeyBeforeStartIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/KeyBeforeStartIntegrationTest.java),
with a KMS key. `@EnableKms` needs version 2.0.0 or newer.

## A remote HTTP service

`@WireMockStub` stubs a path with a status. On the class it holds for every test; on a method it holds for that test and wins over the class.

```java
@SpringBootTest
@EnableWireMock
@WireMockStub(path = "/api/greeting")
@WireMockStub(path = "/api/missing", status = 404)
class WireMockIntegrationTest {
  @Value("${wiremock.server.base-url}")
  private String baseUrl;

  @Test
  @WireMockStub(path = "/api/greeting", status = 500)
  void shouldHandleAServerError() {
    // /api/greeting answers 500, in this test only
  }

  @Test
  void shouldReadTheGreeting() {
    // /api/greeting answers 200, /api/missing answers 404
  }
}
```

Point the client of the application at the container with a property of its own, for example `greeting-service.url=${wiremock.server.base-url}` in
the test configuration.

`@WireMockStub` goes with every annotation that enables WireMock, also with `@EnableTestContainers({ContainerType.WIREMOCK})`.

In the build: [`WireMockIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/WireMockIntegrationTest.java) and
[`WireMockContainersIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockContainersIntegrationTest.java). The
property of the application is not run by the build.

## Richer stubs

`@WireMockStub` answers a path with a status. For a body, headers or a match on the request, use the client of WireMock in the test. It points at the
container already.

```java
@SpringBootTest
@EnableWireMock
class OrderClientTest {
  @Test
  void shouldReadTheBody() {
    WireMock.stubFor(WireMock.get("/api/orders/1").willReturn(WireMock.okJson("{\"id\": 1, \"state\": \"new\"}")));

    // call the application
  }
}
```

Such a stub stays until the class ends, unless the test removes it. `WireMock.verify(...)` checks how often a request was made.

In the build:
[`RicherStubsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/RicherStubsIntegrationTest.java).

## Verifying the calls

`WireMockRequests.verify()` fails when a path that is declared with `@WireMockStub` was not requested.

```java
@SpringBootTest
@EnableWireMock
@WireMockStub(path = "/api/greeting")
class GreetingClientTest {
  @Test
  void shouldCallTheGreetingService() {
    // call the application

    WireMockRequests.verify();
  }
}
```

It is in `io.github.mibrahimiti.containers.registry`. For a check on the body or the number of calls, use `WireMock.verify(...)`.

In the build:
[`WireMockContainersIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockContainersIntegrationTest.java) and
[`WireMockStubSpringIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockStubSpringIntegrationTest.java).

## Without Spring

A plain JUnit test takes the address of a container from `ContainerRegistry`.

```java
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS, ContainerType.WIREMOCK})
@WireMockStub(path = "/api/greeting")
class ClassLevelContainersTest {
  @Test
  void postgresShouldAnswerAQuery() throws SQLException {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();

    try (Connection connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        Statement statement = connection.createStatement();
        ResultSet result = statement.executeQuery("select 1")) {
      assertTrue(result.next());
    }
  }

  @Test
  void sqsShouldDeliverAMessage() {
    // The client takes the credentials and the region from the system properties that the library sets
    try (SqsClient sqs = SqsClient.builder().endpointOverride(ContainerRegistry.getSqs().getEndpoint()).build()) {
      String queueUrl = sqs.createQueue(request -> request.queueName("orders")).queueUrl();
      sqs.sendMessage(request -> request.queueUrl(queueUrl).messageBody("order 1"));

      assertEquals(1, sqs.receiveMessage(request -> request.queueUrl(queueUrl).waitTimeSeconds(5)).messages().size());
    }
  }
}
```

In the build: [`ClassLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/ClassLevelContainersTest.java).

## Containers for one method

Without Spring the annotations can also stand on single test methods. The containers then live for that method only, and a method without an
annotation gets none. A stub can stand on the same method.

```java
class MethodLevelContainersTest {
  @Test
  @EnableRedis
  void redisShouldRun() {
    assertTrue(ContainerRegistry.getRedis().isRunning());
  }

  @Test
  @EnableWireMock
  @WireMockStub(path = "/api/greeting")
  void shouldReadTheGreeting() {
    // /api/greeting answers 200
  }

  @Test
  void shouldStartNothingForAMethodWithoutAnAnnotation() {
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
  }
}
```

A class has its annotations on the class or on its methods, not on both. A Spring test class has them on the class.

In the build: [`MethodLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/MethodLevelContainersTest.java) and
[`WireMockStubMethodLevelIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockStubMethodLevelIntegrationTest.java).

## The registry

`ContainerRegistry` answers for the containers of the current test, with and without Spring.

```java
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.REDIS, ContainerType.S3, ContainerType.WIREMOCK})
class RegistryTest {
  @Test
  void shouldKnowTheContainersOfThisTest() {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres(); // getJdbcUrl(), getUsername(), getPassword()
    GenericContainer<?> redis = ContainerRegistry.getRedis();       // getHost(), getMappedPort(6379)
    AwsEmulatorContainer aws = ContainerRegistry.getS3();           // getEndpoint(), getRegion(), getAccessKey(), getSecretKey()
    WireMockContainer wireMock = ContainerRegistry.getWireMock();   // getBaseUrl(), getPort()

    assertTrue(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.ARTEMIS));
    assertThrowsExactly(ContainerNotEnabledException.class, ContainerRegistry::getArtemis);
  }
}
```

- There is one method per AWS service, such as `getSqs()` and `getSts()`. They all return the same emulator container.
- `getRedis()` and `getValkey()` return the `GenericContainer` of Testcontainers. `get(ContainerType)` returns the container of any type.
- `AwsEmulatorContainer` and `WireMockContainer` are in `io.github.mibrahimiti.containers.common`.
- `ContainerNotEnabledException` is in `io.github.mibrahimiti.containers.exceptions`.

In the build: [`RegistryTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/RegistryTest.java) and, for every AWS service,
[`AwsServicesIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/AwsServicesIntegrationTest.java).

## Keeping containers

By default every test class gets new containers. One setting keeps them for the whole test run, so the next class that asks for the same container
type gets the one that runs already, and Spring test classes with the same configuration share one application context. The test classes do not
change.

For one run, as a system property:

```bash
mvn verify -Dtest-support-lib.keep-containers=true
```

For every run of a Spring Boot service, in the test configuration:

```yaml
# src/test/resources/application.yaml
test-support-lib:
  keep-containers: true
```

Only when a profile is active, for example on the build server:

```yaml
# src/test/resources/application-kept.yaml
test-support-lib:
  keep-containers: true
```

```bash
mvn verify -Dspring.profiles.active=kept
```

For a project without Spring, or for test classes with and without Spring together, in a file of the library:

```yaml
# src/test/resources/test-support-lib.yml
test-support-lib:
  keep-containers: true
```

```properties
# or src/test/resources/test-support-lib.properties
test-support-lib.keep-containers=true
```

Many test classes with different containers each get an application context with a connection pool of its own on the same kept database. A small
pool for tests avoids running out of connections:

```yaml
spring:
  datasource:
    hikari:
      maximum-pool-size: 2
```

Another library can also [close the contexts early](usage.md#fewer-application-contexts-at-the-same-time).

What changes for the tests is that data stays: a row, a queue message or a cache key of one class is there for the next one. So tests clean up after
themselves, use names of their own, or ask for fresh containers. The WireMock container is the exception: the library empties it when a class ends.

In the build: every consumer project runs a second time with the system property, and `spring-boot-app` a third time with the profile `kept` from
[`application-kept.yaml`](../consumer-tests/spring-boot-app/src/test/resources/application-kept.yaml). The library's own tests read
[`test-support-lib.yml`](../test-support-lib-containers/src/test/resources/test-support-lib.yml). The load test runs 120 generated classes with and
without the setting, with the small pool. The environment variable `TEST_SUPPORT_LIB_KEEP_CONTAINERS`, which Spring reads as well, is not run by the
build.

## Fresh containers

A class that must start from empty containers says so. It matters only together with kept containers.

```java
@SpringBootTest
@EnableRedis
@FreshContainers
class ImportJobIntegrationTest {
  @Autowired
  private StringRedisTemplate redisTemplate;

  @Test
  void shouldFindAnEmptyRedis() {
    assertNull(redisTemplate.opsForValue().get("left-behind"));
  }
}
```

It costs what the setting saves, a container start and a context start, so use it for the few classes that need it.

Without Spring it also works on a test method that enables its own containers:

```java
class ImportTest {
  @Test
  @EnableRedis
  @FreshContainers
  void shouldStartFromAnEmptyRedis() {
  }
}
```

In the build: [`FreshContainersCheck`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/FreshContainersCheck.java) with
Spring, extended by four test classes, two of them with `@TestInstance(PER_CLASS)`, and
[`FreshContainerCheck`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/FreshContainerCheck.java) without, extended by two. The
load test runs it on test methods.

## Messages you may see

| What happened                                                            | What the library does                              | What to do                         |
|--------------------------------------------------------------------------|----------------------------------------------------|------------------------------------|
| Enabling annotations on a class and on one of its methods                | Fails the class with an `IllegalStateException`    | Keep them on one of the two        |
| Enabling annotation on a method of a Spring test class                   | Fails the test with a message that names the class | Move it to the class               |
| `@TestExecutionListeners` of its own on a Spring test class              | Fails the class with an `IllegalStateException`    | Merge them with the defaults       |
| `@WireMockStub` without a WireMock container                             | Fails the test with an `IllegalStateException`     | Enable WireMock for that test      |
| `@WireMockStub` with a path without a slash or a status that is none     | Fails the test and names the value                 | Correct the value                  |
| `ContainerRegistry.getPostgres()` in a test without Postgres             | Throws `ContainerNotEnabledException`              | Enable the container for that test |
| Two of PostgreSQL, MySQL and MariaDB, or Redis next to Valkey            | Fails the class with an `IllegalStateException`    | Enable one of them                 |
| `@EnableMySql` or `@EnableMariaDb` without its JDBC driver               | Fails the class and names the driver               | Add the driver to the project      |
| `test-support-lib.keep-containers` is neither `true` nor `false`         | Fails the class and names the setting              | Correct the value                  |
| The setting is `false` after an earlier class kept its containers        | Fails the class with an `IllegalStateException`    | Put it where every class sees it   |
| An image in `test-support-lib.images` or on an annotation has no version | Fails the test and names the setting               | Add the version                    |
| Spring finds another image than the container runs                       | Fails the test and names both images               | Move it to `application.yaml`      |
| The application would use another server than the container              | Fails the test and names the property              | Let it lead to the container       |
| A `@Nested` class names another image than the class around it           | Fails the class with an `IllegalStateException`    | Name it on the outermost class     |
| Another program has the port of a container, three times in a row        | Fails the class and names the addresses            | See the note below                 |

Docker Desktop can give a container a port on which an IDE listens. The library notices that from version 2.1.2 on and starts the container again, so you see
this message only when it happens three times. The usage guide says [how to find the program](usage.md#another-program-has-the-port-of-a-container).
