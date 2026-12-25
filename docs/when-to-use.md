# When to use this library, and when not

Spring Boot, Spring Cloud AWS and Floci can start containers for tests as well. This page says what each of them does better, so you can choose. It was checked
against Spring Boot 4.2, Spring Cloud AWS 4.1 and `testcontainers-floci` 2 on 25 December 2026.

## In short

| Your project                                                                                | What fits                                                                   |
|---------------------------------------------------------------------------------------------|-----------------------------------------------------------------------------|
| One Spring Boot application with one or two containers                                      | `@ServiceConnection` of Spring Boot. It is enough, and it is part of Spring |
| Needs MongoDB, RabbitMQ, Elasticsearch or another container that this library does not have | `@ServiceConnection`, or Testcontainers directly                            |
| Should also start its containers when a developer runs the application                      | Spring Boot with Testcontainers. This library is for tests only             |
| Needs Azure or Google Cloud                                                                 | The modules of `testcontainers-floci`                                       |
| Several services or teams that should all test in the same way                              | **This library**                                                            |
| Tests with and without Spring, or a project without Spring                                  | **This library**                                                            |
| Several AWS services, databases, a broker and HTTP stubs in the same tests                  | **This library**                                                            |
| Runs its test classes in parallel in one JVM                                                | Not this library: it does not support that                                  |

The [table in the README](../README.md#containers) lists the containers of this library.

## The same test, twice

An application with PostgreSQL and SQS. With Spring Boot and Spring Cloud AWS:

```java
@SpringBootTest
@Testcontainers
class OrderServiceTest {
  @Container
  @ServiceConnection
  static PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:18.7-alpine");

  @Container
  @ServiceConnection
  static FlociContainer aws = new FlociContainer("floci/floci:2.7.0");
}
```

With this library:

```java
@SpringBootTest
@EnablePostgres
@EnableSqs
class OrderServiceTest {
}
```

The first one is not much longer, and you can see and change each container. A project can also write its containers once, as beans in a test configuration, and
import them. So for one application the difference is small. It grows with the number of projects: each of them needs these lines, the dependencies behind
them, and somebody who keeps the versions up to date.

The build does not run the first example. It follows the documentation of
[Spring Boot](https://docs.spring.io/spring-boot/reference/testing/testcontainers.html) and
[Spring Cloud AWS](https://github.com/awspring/spring-cloud-aws).

## What this library adds

- **The same annotations without Spring.** `@ServiceConnection` needs an application context. Testcontainers alone works in a plain JUnit test as well, but then
  the two kinds of tests start their containers in different ways. Here only the way to the address differs: a plain test asks `ContainerRegistry`.
- **Properties, and not only connections.** `@ServiceConnection` configures the clients that Spring builds. This library sets the properties, so a client that
  the application builds itself can read them too, for example with `@Value("${sts.endpoint}")`.
- **WireMock with stubs as annotations**, for the HTTP services around the application. Spring Boot has no service connection for it.
- **One tested set of versions.** The images and Testcontainers are tested together and updated with the library. A project can
  [choose its own images](usage.md#other-image-versions).
- **Containers for the whole test run with one setting**, and new ones for a class with `@FreshContainers`.

## What you give up

- **Speed without that setting.** By default every test class gets new containers and a new application context. Containers that are beans live as long as the
  context, and Spring keeps that for the next class with the same configuration. A project with many Spring test classes should therefore use
  [`keep-containers`](usage.md#keeping-containers-for-the-whole-test-run), and has to live with data that stays between classes.
- **Control.** You choose the image, not the other settings of a container, such as its environment variables or an init script.
- **Choice.** You get the containers of the list, and a new one needs a change of the library.
- **A small dependency tree.** The library brings WireMock and the database modules of Testcontainers, also when a project does not use them.
- **A big community.** Many people use and maintain Spring Boot and Testcontainers. This library is new, and one person maintains it.

The [open items](open-items.md) list what is known to be missing.

## Both in one project

Nothing forces a project to choose once and for all: a test class with these annotations can stand next to one with `@ServiceConnection`. Do not start the same
service in both ways for one test class: a service connection wins over the properties for the clients that Spring builds, and any other client would still talk
to the container of this library.

Is something here wrong or out of date? [Open an issue](https://github.com/mibrahim-iti/test-support-lib/issues). A fair comparison is worth more than a
flattering one.
