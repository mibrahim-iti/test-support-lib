# Examples

One example per situation, each a test class you can copy. The [guide](usage.md) explains the rules behind them; this page only shows how it looks.

Every example says where the build runs it. An example that the build does not run says so.

The types of the library come from three packages:

```java
import com.testing.containers.annotations.*;          // @EnableTestContainers, the shortcuts, @WireMockConfig, @FreshContainers
import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
```

| I want to                                              | Example                                                              |
|--------------------------------------------------------|----------------------------------------------------------------------|
| Test a Spring Boot service against a real database     | [A database](#a-database)                                            |
| Use a slice test such as `@DataJpaTest`                | [A slice test](#a-slice-test)                                        |
| Start more than one container                          | [Several containers](#several-containers)                            |
| Use Redis, Valkey or JMS                               | [A cache](#a-cache), [A message broker](#a-message-broker)           |
| Call AWS services                                      | [AWS services](#aws-services)                                        |
| Stand in for a remote HTTP service                     | [A remote HTTP service](#a-remote-http-service)                      |
| Test without Spring                                    | [Without Spring](#without-spring)                                    |
| Group tests in nested classes                          | [Nested classes](#nested-classes)                                    |
| Make a long test run faster                            | [Keeping containers](#keeping-containers)                            |
| Start one class from empty containers                  | [Fresh containers](#fresh-containers)                                |
| Understand an error of the library                     | [Messages you may see](#messages-you-may-see)                        |

## A database

The service needs no test configuration: the library sets `spring.datasource.url`, the user and the password.

```java
@SpringBootTest
@EnablePostgresOnlyTest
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

In the build: [`PostgresIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/PostgresIntegrationTest.java).

## A slice test

A slice test is a Spring test class like one with `@SpringBootTest`: the annotations go on the class, and the application context knows the containers.

```java
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@EnablePostgresOnlyTest
class OrderRepositoryTest {
  @Autowired
  private OrderRepository orders;

  @Test
  void shouldSaveAnOrder() {
    Order saved = orders.save(new Order("order 1"));

    assertTrue(orders.findById(saved.getId()).isPresent());
  }
}
```

- `@DataJpaTest` replaces the data source of the application with an embedded database unless it is told not to. Without the second line the Postgres
  container starts and is not used, or the test fails because no embedded database is on the classpath. `@JdbcTest` and `@DataJdbcTest` do the same.
- Spring Boot 4 moved the slice annotations to other packages; the annotations of the library stay as they are.
- The same holds for `@WebMvcTest`, `@JsonTest`, `@SpringJUnitConfig` and for an annotation of your own that carries one of them.

In the build: the library's own
[`SliceTestIntegrationTest`](../test-support-lib-containers/src/test/java/com/testing/containers/SliceTestIntegrationTest.java) runs `@JsonTest` with a
WireMock container, and
[`SpringWithoutBootIntegrationTest`](../test-support-lib-containers/src/test/java/com/testing/containers/SpringWithoutBootIntegrationTest.java) runs
`@SpringJUnitConfig`. The `@DataJpaTest` class above is not run by the build.

## Several containers

List the types in one annotation, or put shortcuts next to each other. Both start the same containers.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS, ContainerType.WIREMOCK})
class OrderServiceTest {
}

@SpringBootTest
@EnablePostgresOnlyTest
@EnableSqsOnlyTest
@EnableWireMockOnlyTest
class OrderServiceTest {
}
```

The containers start in parallel. The AWS services share one emulator container, so a second AWS service starts no second container.

In the build:
[`AllContainersIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/AllContainersIntegrationTest.java) and
[`NestedClassesIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/NestedClassesIntegrationTest.java).

## A cache

```java
@SpringBootTest
@EnableRedisOnlyTest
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

`@EnableValkeyOnlyTest` gives a Valkey container under the same properties, so the test does not change. A class can use one of the two, not both.

In the build: [`RedisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/RedisIntegrationTest.java) and
[`ValkeyIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/ValkeyIntegrationTest.java).

## A message broker

```java
@SpringBootTest
@EnableArtemisOnlyTest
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

In the build: [`ArtemisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/ArtemisIntegrationTest.java).

## AWS services

With Spring Cloud AWS the clients and templates of the application reach the emulator without any configuration: the endpoint, the region and the
credentials come from the library.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.S3, ContainerType.SQS})
class AwsIntegrationTest {
  @Autowired
  private S3Template s3Template;
  @Autowired
  private SqsTemplate sqsTemplate;

  @Test
  void s3ShouldStoreAndReadAnObject() throws IOException {
    s3Template.createBucket("documents");

    s3Template.upload("documents", "greeting.txt", new ByteArrayInputStream("hello".getBytes(StandardCharsets.UTF_8)));

    assertEquals("hello", s3Template.download("documents", "greeting.txt").getContentAsString(StandardCharsets.UTF_8));
  }
}
```

Spring Cloud AWS has no endpoint property for STS, SES, Cognito and Lambda. The application builds such a client itself and takes the endpoint from
the property `<name>.endpoint`; the client reads the credentials and the region from the system properties that the library sets.

```java
@SpringBootTest
@EnableStsOnlyTest
class StsIntegrationTest {
  @Value("${sts.endpoint}")
  private URI stsEndpoint;

  @Test
  void shouldKnowTheCaller() {
    try (StsClient sts = StsClient.builder().endpointOverride(stsEndpoint).build()) {
      assertTrue(sts.getCallerIdentity().account().matches("\\d{12}"));
    }
  }
}
```

In the build: [`AwsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/AwsIntegrationTest.java), with all ten
services.

## A remote HTTP service

`@WireMockConfig` stubs a path with a status. On the class it holds for every test; on a method it holds for that test and wins over the class.

```java
@SpringBootTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
@WireMockConfig(path = "/api/missing", status = 404)
class WireMockIntegrationTest {
  @Value("${wiremock.server.base-url}")
  private String baseUrl;

  @Test
  @WireMockConfig(path = "/api/greeting", status = 500)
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

For an answer with a body or headers, use the client of WireMock in the test. It points at the container already:

```java
@Test
void shouldReadTheBody() {
  WireMock.stubFor(WireMock.get("/api/orders/1").willReturn(WireMock.okJson("{\"id\": 1, \"state\": \"new\"}")));

  // call the application
}
```

In the build: [`WireMockIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/WireMockIntegrationTest.java).
The property of the application and the stub with a body are not run by the build.

## Without Spring

A plain JUnit test takes the address of a container from `ContainerRegistry`.

```java
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.SQS, ContainerType.WIREMOCK})
@WireMockConfig(path = "/api/greeting")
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

Without Spring the annotations can also stand on single test methods. The containers then live for that method only, and a method without an
annotation gets none.

```java
class MethodLevelContainersTest {
  @Test
  @EnableRedisOnlyTest
  void redisShouldRun() {
    assertTrue(ContainerRegistry.get(ContainerType.REDIS).isRunning());
  }

  @Test
  void shouldStartNothingForAMethodWithoutAnAnnotation() {
    assertFalse(ContainerRegistry.isEnabled(ContainerType.REDIS));
  }
}
```

In the build:
[`ClassLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/testing/consumer/plain/ClassLevelContainersTest.java) and
[`MethodLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/testing/consumer/plain/MethodLevelContainersTest.java).

## Nested classes

A `@Nested` class uses the containers, and on a Spring test class the application context, of the class around it.

```java
@SpringBootTest
@EnablePostgresOnlyTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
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
    @WireMockConfig(path = "/api/greeting", status = 500)
    void shouldHandleAServerError() {
      // /api/greeting answers 500, in this test only
    }
  }
}
```

A nested class can add a container with an annotation of its own. All containers stop when the outer class ends.

In the build:
[`NestedClassesIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/NestedClassesIntegrationTest.java) and, without
Spring, [`NestedClassesTest`](../consumer-tests/plain-junit/src/test/java/com/testing/consumer/plain/NestedClassesTest.java).

## Keeping containers

By default every test class gets new containers. One setting keeps them for the whole test run, so the next class that asks for the same container
type gets the one that runs already, and Spring test classes with the same configuration share one application context.

For one run:

```bash
mvn verify -Dtest-support-lib.keep-containers=true
```

For every run, in `src/test/resources/application.yml` or in a file `test-support-lib.yml` next to it:

```yaml
test-support-lib:
  keep-containers: true
```

The test classes do not change. What changes is that data stays: a row, a queue message or a cache key of one class is there for the next one. So
tests clean up after themselves, use names of their own, or ask for fresh containers. The WireMock container is the exception: the library empties
it when a class ends.

In the build: every consumer project runs a second time with the setting, and the load test runs 120 generated classes with and without it.

## Fresh containers

A class that must start from empty containers says so. It matters only together with kept containers.

```java
@SpringBootTest
@EnableRedisOnlyTest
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

In the build: [`FreshContainersCheck`](../consumer-tests/spring-boot-app/src/test/java/com/testing/consumer/spring/FreshContainersCheck.java), which two
test classes extend.

## Messages you may see

| What happened                                                     | What the library does                              | What to do                         |
|-------------------------------------------------------------------|----------------------------------------------------|------------------------------------|
| Enabling annotations on a class and on one of its methods         | Fails the class with an `IllegalStateException`    | Keep them on one of the two        |
| Enabling annotation on a method of a Spring test class            | Fails the test with a message that names the class | Move it to the class               |
| `@WireMockConfig` without a WireMock container                    | Fails the test with an `IllegalStateException`     | Enable WireMock for that test      |
| `ContainerRegistry.getPostgres()` in a test without Postgres      | Throws `ContainerNotEnabledException`              | Enable the container for that test |
| `test-support-lib.keep-containers` is neither `true` nor `false`  | Fails the class and names the setting              | Correct the value                  |
| The setting is `false` after an earlier class kept its containers | Fails the class with an `IllegalStateException`    | Put it where every class sees it   |
