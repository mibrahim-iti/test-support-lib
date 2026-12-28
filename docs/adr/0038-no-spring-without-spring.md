# 38. A project without Spring gets nothing of Spring

- **Status:** Accepted
- **Date:** 2026-12-28

Replaces one part of [record 17](0017-spring-is-optional.md): `spring-core` is now optional as well.

## Context

The library read its annotations with `spring-core`, so every project got it. A project with Spring has its own version. A project without Spring got 6.2.19,
the last free version of that line, with four known vulnerabilities and no fix to come. The library cannot bring Spring 7 instead: Gradle takes the highest
version that any dependency asks for, and a project on Spring Boot 3.5 would then run its tests with a Spring that does not fit.

## Decision

`spring-core` is an optional dependency, like `spring-test` and `spring-context`.

- `AnnotationReader` says what the library wants to know about a test class. With `spring-core` in the project, `SpringAnnotationReader` answers with the code
  that was there before. Without it, `PlainAnnotationReader` does.
- `AnnotationReadersTest` sends every case through both readers and compares them: annotations inside annotations, superclasses, interfaces, overridden methods,
  repeated annotations and circles.
- The checks of parameters, the look at the classpath and the conditions on profiles are small classes of the library. A test compares the conditions with the
  answers of Spring.

## Options considered

- One reader of our own for every project: less code, but it would have to follow `@AliasFor` too, and every Spring project would get a new way of reading for
  nothing.
- The search for annotations of JUnit: it looks at other places than Spring, and it does not say which annotation is around the one it finds. The library needs
  that for the image.
- Leaving it to the project to set a newer version: that works, but every project without Spring would have to know about it.

## Consequences

- An annotation of a project that uses `@AliasFor` does not compile any more in a project without Spring, until the project adds `spring-core` itself, in the
  version it wants. That is why this comes with a minor version. The consumer project `plain-junit-spring-core` proves it with Spring 7.
- `plain-junit` fails to build when anything of Spring arrives.
- With Gradle, the library no longer raises the `spring-core` of a project.
- A new rule about annotations has to go into both readers. The test that compares them fails otherwise, when it has the case.
