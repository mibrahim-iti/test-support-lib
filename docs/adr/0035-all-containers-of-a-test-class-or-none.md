# 35. A test class gets all its containers or none

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

The containers of a test class start side by side, see [decision 4](0004-parallel-container-start.md). Each one was in use as soon as it ran. When another one
did not start, for example because its image does not exist, three things went wrong:

- The message was `A task failed: ...`. It did not name the container type, and it showed only the first of several failures.
- The containers that did start stayed in use until the test class ended. JUnit does not always tell the library that: a Spring test class with one instance
  per class starts its containers while JUnit creates the instance, and when that fails, the class never ran.
- The next test class then found containers in use that it had not asked for.

## Decision

`DockerContainersManager.init` first starts what is missing, through `ContainerStarts`, and puts the containers in use only when all of them run. When one
does not start:

- The containers that this call has started stop again. The ones of a class around a `@Nested` class stay in use, and kept containers are kept.
- The failure names every container that did not start, with its types, its image and the innermost reason. The first failure is the cause, the others are
  suppressed.
- When Testcontainers found no Docker, the message says only that. Every container fails for the same reason then.

## Options considered

- Leave the cleanup to the end of the test class, as before: it depends on JUnit calling the library after a failure.
- Put each container in use at once and take that back after a failure: the system properties and the registry would need a way back that keeps what a class
  around a `@Nested` class uses.
- Ask Testcontainers whether Docker is there, with `DockerClientFactory.isDockerAvailable()`: it also says no when Docker runs and only the clean-up container
  of Testcontainers failed, so the message would be wrong. The library looks at the text of the failure instead. If Testcontainers changes that text, the
  message names each container again.

## Consequences

- A failed start costs the time to stop the other containers.
- A test class never runs with a part of its containers.
- The containers that have started are known to the library before they are in use, so they still stop when the JVM exits in between.
- A Spring test class with one instance per class whose application context does not start is another case: its containers all run. It stays an open item.

## Evidence

`ContainerDoesNotStartIntegrationTest` lets JUnit run test classes with an image that does not exist: without Spring, on a method, with Spring, and with Spring
and one instance per class. After each of them another test class runs. `ContainerStartsTest` covers the messages without Docker.
