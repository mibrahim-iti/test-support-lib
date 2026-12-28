# 17. Spring is optional in one artifact

- **Status:** Accepted. [Record 38](0038-no-spring-without-spring.md) makes `spring-core` optional too
- **Date:** 2026-12-23

Replaces the second step of [record 16](0016-public-api-and-internal-classes.md), which planned separate modules for the core and for Spring.

## Context

The library is meant for every Java project. One without Spring worked, but got `spring-boot-starter-test` with it: Spring Boot, the test support of
Spring, Mockito, AssertJ and more. Record 16 wanted to solve that with two modules, and noted the price: the library reads its annotations with Spring,
and that reading is where several bugs were found.

## Decision

There stays one artifact. `spring-test` and `spring-context` are optional dependencies, so Maven does not pass them on, and the Spring part of the library
is used only when the project has Spring.

- `spring-core` stays a normal dependency. It reads the annotations, and that code does not change.
- `test-support-lib.yml` is read with SnakeYAML directly.
- `SelectiveContainersListener` is a default listener in `META-INF/spring.factories`, the way Spring registers its own. Before, `@EnableTestContainers`
  carried `@TestExecutionListeners`. A trial showed that every project without Spring would then get compiler warnings about missing classes, and a build
  with `-Werror` would fail.
- What the JUnit extension needs from `spring-test` is in a class of its own, which is loaded only when Spring is there.

## Options considered

- Two modules, core and Spring: the same result for a project without Spring, with two names to choose from and more to release.
- No Spring at all in the core: the reading of merged, repeated and inherited annotations would have to be written again. This can still come later; it
  changes nothing for a user.

## Consequences

- A project without Spring gets `spring-core`, its logging bridge and SnakeYAML. The consumer project `plain-junit` fails to build when more of Spring
  arrives, or when the compiler warns.
- A Spring project has to declare `spring-boot-starter-test` or `spring-test` itself. Most do.
- Spring calls the listener for every Spring test class of a project that has the library. It returns at once when the class has no containers.
- A class with `@TestExecutionListeners` of its own keeps the listener when it merges with the defaults. It loses it when it replaces them, also when a
  superclass has the containers; the extension reports that.
