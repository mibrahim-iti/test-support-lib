# Examples

One example per way to use the library, each a test class you can copy. The [guide](usage.md) explains the rules behind them; this page only shows how
it looks.

Every example says where the build runs it. An example that the build does not run says so.

The types of the library come from three packages:

```java
import io.github.mibrahimiti.containers.annotations.*;          // @EnableTestContainers, the shortcuts, @WireMockConfig, @FreshContainers
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;
```

| I want to                                                      | Example                                                                                    |
|----------------------------------------------------------------|--------------------------------------------------------------------------------------------|
| Test a Spring Boot service against a real database             | [A database](#a-database)                                                                  |
| Start more than one container                                  | [Several containers](#several-containers)                                                  |
| Start only what one test needs in a service with many backends | [Only some of the backends](#only-some-of-the-backends)                                    |
| Use a slice test such as `@DataJpaTest`                        | [A slice test](#a-slice-test)                                                              |
| Put the annotations into one annotation of my team             | [An annotation of your own](#an-annotation-of-your-own)                                    |
| Share the annotations through a base class                     | [A base class](#a-base-class)                                                              |
| Group tests in nested classes                                  | [Nested classes](#nested-classes)                                                          |
| Use Redis, Valkey or JMS                                       | [A cache](#a-cache), [A message broker](#a-message-broker)                                 |
| Call AWS services through Spring Cloud AWS                     | [AWS services](#aws-services)                                                              |
| Call STS, SES, Cognito or Lambda                               | [AWS services without Spring Cloud AWS](#aws-services-without-spring-cloud-aws)            |
| Stand in for a remote HTTP service                             | [A remote HTTP service](#a-remote-http-service), [Richer stubs](#richer-stubs)             |
| Check that the application called the remote service           | [Verifying the calls](#verifying-the-calls)                                                |
| Test without Spring                                            | [Without Spring](#without-spring), [Containers for one method](#containers-for-one-method) |
| Ask the library what runs                                      | [The registry](#the-registry)                                                              |
| Make a long test run faster                                    | [Keeping containers](#keeping-containers)                                                  |
| Start one class or one method from empty containers            | [Fresh containers](#fresh-containers)                                                      |
| Understand an error of the library                             | [Messages you may see](#messages-you-may-see)                                              |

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

In the build: [`PostgresIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/PostgresIntegrationTest.java).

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
@EnableRedisOnlyTest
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
@EnablePostgresOnlyTest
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

In the build: `GreetingRepositoryIntegrationTest` of the consumer project
[`spring-boot-jpa-app`](../consumer-tests/spring-boot-jpa-app), once for
[Spring Boot 3.5](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-3.5/com/example/consumer/jpa/GreetingRepositoryIntegrationTest.java) and once
for [Spring Boot 4.2](../consumer-tests/spring-boot-jpa-app/src/test/java-boot-4.2/com/example/consumer/jpa/GreetingRepositoryIntegrationTest.java). The
library's own [`SliceTestIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/SliceTestIntegrationTest.java) runs
`@JsonTest` with a WireMock container, and
[`SpringWithoutBootIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/SpringWithoutBootIntegrationTest.java) runs
`@SpringJUnitConfig`. `@WebMvcTest` is not run by the build.

## An annotation of your own

A team that writes the same annotations on every test class can put them into one.

```java
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@SpringBootTest
@EnablePostgresOnlyTest
@EnableWireMockOnlyTest
public @interface IntegrationTest {
}

@IntegrationTest
class OrderServiceTest {
}
```

In the build:
[`TeamAnnotationIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/TeamAnnotationIntegrationTest.java), with a
WireMock container.

## A base class

A subclass inherits the enabling annotations of its superclass. A subclass with an enabling annotation of its own replaces them all.

```java
@SpringBootTest
@EnablePostgresOnlyTest
@EnableWireMockOnlyTest
abstract class IntegrationTestBase {
}

class OrderServiceTest extends IntegrationTestBase {
  // PostgreSQL and WireMock
}

@EnableRedisOnlyTest
class CacheTest extends IntegrationTestBase {
  // Redis only: the annotation of the subclass replaces the ones of the base class
}
```

In the build: [`EnabledContainersTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/EnabledContainersTest.java) checks which
containers such classes ask for;
[`SharedContainersCheck`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/SharedContainersCheck.java) is a base class that
two test classes extend.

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

A nested class can also add a container of its own. It runs next to the ones of the outer class, and all of them stop when the outer class ends.

```java
@EnablePostgresOnlyTest
class NestedClassesTest {
  @Nested
  @EnableValkeyOnlyTest
  class WithACacheOfItsOwn {
    @Test
    void shouldRunItsContainerNextToTheOnesOfTheOuterClass() {
      assertTrue(ContainerRegistry.get(ContainerType.VALKEY).isRunning());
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

In the build: [`RedisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/RedisIntegrationTest.java) and
[`ValkeyIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/ValkeyIntegrationTest.java).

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

In the build: [`ArtemisIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/ArtemisIntegrationTest.java).

## AWS services

With Spring Cloud AWS the clients and templates of the application reach the emulator without any configuration: the endpoint, the region and the
credentials come from the library. One emulator container serves every service, so enable the ones the test uses.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.DYNAMODB, ContainerType.PARAMETER_STORE, ContainerType.S3, ContainerType.SECRETS_MANAGER, ContainerType.SNS,
    ContainerType.SQS})
class AwsIntegrationTest {
  @Autowired
  private DynamoDbClient dynamoDb;
  @Autowired
  private S3Template s3Template;
  @Autowired
  private SecretsManagerClient secretsManager;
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

Each service also has a shortcut: `@EnableDynamodbOnlyTest`, `@EnableParameterStoreOnlyTest`, `@EnableS3OnlyTest`, `@EnableSecretsManagerOnlyTest`,
`@EnableSnsOnlyTest` and `@EnableSqsOnlyTest`.

In the build: [`AwsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AwsIntegrationTest.java).

## AWS services without Spring Cloud AWS

Spring Cloud AWS has no endpoint property for STS, SES, Cognito and Lambda. The application builds such a client itself and takes the endpoint from
the property `<name>.endpoint`. The client reads the credentials and the region from the system properties that the library sets.

```java
@SpringBootTest
@EnableTestContainers({ContainerType.COGNITO, ContainerType.LAMBDA, ContainerType.SES, ContainerType.STS})
class AwsIntegrationTest {
  @Value("${cognito.endpoint}")
  private URI cognitoEndpoint;
  @Value("${lambda.endpoint}")
  private URI lambdaEndpoint;
  @Value("${ses.endpoint}")
  private URI sesEndpoint;
  @Value("${sts.endpoint}")
  private URI stsEndpoint;

  @Test
  void cognitoShouldCreateAUserPool() {
    try (CognitoIdentityProviderClient cognito = CognitoIdentityProviderClient.builder().endpointOverride(cognitoEndpoint).build()) {
      assertNotNull(cognito.createUserPool(request -> request.poolName("customers")).userPool().id());
    }
  }

  @Test
  void lambdaShouldListItsFunctions() {
    try (LambdaClient lambda = LambdaClient.builder().endpointOverride(lambdaEndpoint).build()) {
      assertNotNull(lambda.listFunctions().functions());
    }
  }

  @Test
  void sesShouldSendAnEmail() {
    try (SesV2Client ses = SesV2Client.builder().endpointOverride(sesEndpoint).build()) {
      ses.createEmailIdentity(request -> request.emailIdentity("sender@example.com"));

      assertNotNull(ses.sendEmail(request -> request
          .fromEmailAddress("sender@example.com")
          .destination(destination -> destination.toAddresses("receiver@example.com"))
          .content(content -> content.simple(message -> message
              .subject(subject -> subject.data("Greeting"))
              .body(body -> body.text(text -> text.data("hello"))))))
          .messageId());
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

The shortcuts are `@EnableCognitoOnlyTest`, `@EnableLambdaOnlyTest`, `@EnableSesOnlyTest` and `@EnableStsOnlyTest`. Creating and reading a Lambda
function works; running one is not tested. Without Spring the endpoint comes from the registry, see [Without Spring](#without-spring).

In the build: [`AwsIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/AwsIntegrationTest.java) and, without
Spring, [`StsShortcutTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/StsShortcutTest.java).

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

The stubs can also be listed in the enabling annotation. It does the same:

```java
@SpringBootTest
@EnableTestContainers(value = {ContainerType.WIREMOCK},
    wireMockConfig = {
        @WireMockConfig(path = "/api/greeting"),
        @WireMockConfig(path = "/api/missing", status = 404)
    }
)
class WireMockContainersIntegrationTest {
}
```

In the build: [`WireMockIntegrationTest`](../consumer-tests/spring-boot-app/src/test/java/com/example/consumer/spring/WireMockIntegrationTest.java) and
[`WireMockContainersIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockContainersIntegrationTest.java). The
property of the application is not run by the build.

## Richer stubs

`@WireMockConfig` answers a path with a status. For a body, headers or a match on the request, use the client of WireMock in the test. It points at the
container already.

```java
@SpringBootTest
@EnableWireMockOnlyTest
class OrderClientTest {
  @Test
  void shouldReadTheBody() {
    WireMock.stubFor(WireMock.get("/api/orders/1").willReturn(WireMock.okJson("{\"id\": 1, \"state\": \"new\"}")));

    // call the application
  }
}
```

Such a stub stays until the class ends, unless the test removes it.

Not run by the build.

## Verifying the calls

`AnnotationConfigRegistry.verifyRequests()` fails when a path that is declared with `@WireMockConfig` was not requested.

```java
@SpringBootTest
@EnableWireMockOnlyTest
@WireMockConfig(path = "/api/greeting")
class GreetingClientTest {
  @Test
  void shouldCallTheGreetingService() {
    // call the application

    AnnotationConfigRegistry.verifyRequests();
  }
}
```

It is in `io.github.mibrahimiti.containers.registry`. For a check on the body or the number of calls, use `WireMock.verify(...)`.

In the build:
[`WireMockContainersIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockContainersIntegrationTest.java) and
[`WireMockConfigSpringIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockConfigSpringIntegrationTest.java).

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

In the build: [`ClassLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/ClassLevelContainersTest.java).

## Containers for one method

Without Spring the annotations can also stand on single test methods. The containers then live for that method only, and a method without an
annotation gets none. A stub can stand on the same method.

```java
class MethodLevelContainersTest {
  @Test
  @EnableRedisOnlyTest
  void redisShouldRun() {
    assertTrue(ContainerRegistry.get(ContainerType.REDIS).isRunning());
  }

  @Test
  @EnableWireMockOnlyTest
  @WireMockConfig(path = "/api/greeting")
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
[`WireMockConfigMethodLevelIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/WireMockConfigMethodLevelIntegrationTest.java).

## The registry

`ContainerRegistry` answers for the containers of the current test, with and without Spring.

```java
@EnableTestContainers({ContainerType.POSTGRES, ContainerType.REDIS, ContainerType.S3, ContainerType.WIREMOCK})
class RegistryTest {
  @Test
  void shouldKnowTheContainersOfThisTest() {
    PostgreSQLContainer postgres = ContainerRegistry.getPostgres();            // getJdbcUrl(), getUsername(), getPassword()
    GenericContainer<?> redis = ContainerRegistry.get(ContainerType.REDIS);     // getHost(), getMappedPort(6379)
    AwsEmulatorContainer aws = ContainerRegistry.getS3();                       // getEndpoint(), getRegion(), getAccessKey(), getSecretKey()
    WireMockContainer wireMock = ContainerRegistry.getWireMock();               // getBaseUrl(), getPort()

    assertTrue(ContainerRegistry.isEnabled(ContainerType.POSTGRES));
    assertFalse(ContainerRegistry.isEnabled(ContainerType.ARTEMIS));
    assertThrowsExactly(ContainerNotEnabledException.class, ContainerRegistry::getArtemis);
  }
}
```

- There is one method per AWS service, such as `getSqs()` and `getSts()`. They all return the same emulator container.
- Redis and Valkey have no method of their own: `ContainerRegistry.get(ContainerType.VALKEY)`.
- `AwsEmulatorContainer` and `WireMockContainer` are in `io.github.mibrahimiti.containers.common`.

In the build: [`ClassLevelContainersTest`](../consumer-tests/plain-junit/src/test/java/com/example/consumer/plain/ClassLevelContainersTest.java) and
[`AwsServicesIntegrationTest`](../test-support-lib-containers/src/test/java/io/github/mibrahimiti/containers/AwsServicesIntegrationTest.java) use these methods.
The class above is not a test of the build.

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

Without Spring it also works on a test method that enables its own containers:

```java
class ImportTest {
  @Test
  @EnableRedisOnlyTest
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

| What happened                                                     | What the library does                              | What to do                         |
|-------------------------------------------------------------------|----------------------------------------------------|------------------------------------|
| Enabling annotations on a class and on one of its methods         | Fails the class with an `IllegalStateException`    | Keep them on one of the two        |
| Enabling annotation on a method of a Spring test class            | Fails the test with a message that names the class | Move it to the class               |
| `@TestExecutionListeners` of its own on a Spring test class       | Fails the class with an `IllegalStateException`    | Merge them with the defaults       |
| `@WireMockConfig` without a WireMock container                    | Fails the test with an `IllegalStateException`     | Enable WireMock for that test      |
| `ContainerRegistry.getPostgres()` in a test without Postgres      | Throws `ContainerNotEnabledException`              | Enable the container for that test |
| `test-support-lib.keep-containers` is neither `true` nor `false`  | Fails the class and names the setting              | Correct the value                  |
| The setting is `false` after an earlier class kept its containers | Fails the class with an `IllegalStateException`    | Put it where every class sees it   |
