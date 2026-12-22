# 9. A test method can declare WireMock stubs under a class-level container

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

`@WireMockConfig` on a method was only read when the method enabled WireMock itself. With WireMock enabled on the class, the annotation on a method was
ignored without a message. Tests need a different answer for a single case, for example an error.

## Decision

When WireMock runs for the class, the stubs a method declares are added before the method and removed after it. For a path that the class also declares,
the method wins for that method. A `@WireMockConfig` without a WireMock container fails with an `IllegalStateException`, on a class and on a method.

## Options considered

- Restart the container per method: slow, and it changes the port.
- Reset all stubs after each method and apply the class stubs again: removes stubs a test added through the WireMock client in a `@BeforeAll`.
- Remove exactly the stubs the method added: nothing else changes.

## Consequences

- It works on plain JUnit classes and on Spring test classes; the container and the Spring context stay as they are.
- `AnnotationConfigRegistry.verifyRequests()` includes the paths of the method while it runs.
- A method-level `@WireMockConfig` without WireMock, which used to be ignored, now fails.
- Stubs a test adds through `WireMock.stubFor` are not removed by the library.
