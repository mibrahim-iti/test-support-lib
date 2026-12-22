# 11. Enabling annotations next to each other add up

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

A class or method could carry two shortcut annotations, for example `@EnablePostgresOnlyTest` and `@EnableWireMockOnlyTest`. Each is an
`@EnableTestContainers` underneath, and the library read only the first one it found. The second container did not start and nothing said so; the test
failed later with "container is not enabled". The documentation told users to list the types in `@EnableTestContainers` instead.

## Decision

All enabling annotations on the same class or method count together, as one `@EnableTestContainers` that lists the container types and the
`wireMockConfig` entries of all of them. One class, `EnabledContainers`, reads the annotations; the extension, the Spring listener, the context customizer
and the stub service all ask it.

Across a class hierarchy the nearest class decides, as before: a subclass with an enabling annotation replaces the containers of its superclass, and a
subclass without one inherits them.

## Options considered

- Keep reading the first annotation and document the limit: the failure is silent and shows up far from its cause.
- Fail when a second enabling annotation is found: honest, but it forbids what reads naturally and has an obvious meaning.
- Add them up: the annotations mean what they say.

## Consequences

- `REDIS` and `VALKEY` shortcuts together fail with the existing message, because they cannot run at the same time.
- Annotations of a superclass are not added to the ones of a subclass. A subclass that wants both lists both.
- Reading the annotations in one place removed four copies of the same lookup.
