# 12. Containers live until the outermost annotated class ends

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

JUnit runs the callbacks of an extension, and Spring the callbacks of a listener, for every `@Nested` class of a test class. The library stopped all
containers in that callback. The first nested class that ended therefore stopped the containers of the outer class, which the nested classes after it
still needed. On a Spring test class a nested class also got no context customizer, so its application context was not the one of the outer class and
was not discarded when the containers stopped; a later test class with the same configuration could be handed addresses of stopped containers. Both were
read in the code and had no test.

Stopping had a second gap: when one container could not be stopped, the others kept running and the registry kept reporting all of them as enabled.

## Decision

Containers belong to the outermost class that carries an enabling annotation. A `@Nested` class uses them. It can add containers and stubs with an
annotation of its own; they join the others and stop with them. Only the end of the outermost annotated class stops containers, and on a Spring test
class it also discards the contexts of the nested classes that ran.

A nested class without containers of its own gets the same context customizer as the class around it, so Spring gives it the same application context.

Stopping always finishes: every container is stopped, the registry and the system properties are reset, and only then a failure to stop is reported, as
an `IllegalStateException` with the first failure as its cause.

## Options considered

- Stop the containers a nested class added when that class ends: the registry would have to know who started what, and the emulator that serves several
  AWS services could be shared between the outer and the nested class. More state for a small gain.
- Discard the Spring context after every nested class: always correct, and it rebuilds the context once per nested class.
- Log a failure to stop and carry on: the test run stays green while containers leak until the JVM exits.

## Consequences

- Grouping tests in `@Nested` classes costs no container start. On Spring it should cost no further application context either; that the context is
  shared is expected from how Spring builds its cache key and is not measured.
- A container that a nested class adds runs longer than that class needs it.
- Mixing an enabling annotation on a class with one on a method of its nested class is rejected, as it is within one class.
- A failed stop fails the test class, as it did before; the difference is that nothing is left half stopped.
- A nested class is recognised through `@Nested`. `@NestedTestConfiguration(OVERRIDE)` of Spring is not taken into account.
