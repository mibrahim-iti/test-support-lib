# 15. A generated load test, started by hand

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

The tests of the library and the consumer projects each check one way of using it. A service uses many ways in one test run: classes with and without
Spring, containers on classes and on methods, nested classes, fresh containers, in an order nobody chose. Failures that need a certain order, containers
and properties that one class leaves for the next, and the cost of many application contexts do not show in single tests. The time that kept containers
save had only been seen in builds where the first run also paid for pulling the images.

## Decision

A generator writes test classes, each a scenario with container types that a seed picks. A separate project, `load-test`, runs them in one JVM in an
order the same seed fixes. Every test checks the same invariants through one class: the scenario sees exactly its containers, they answer a real call,
their properties are set and nobody else's, a Spring context holds the addresses of the containers that run now, a fresh scenario gets containers no
other has seen, and with kept containers a container is not replaced unless a scenario asked for it. A last class checks that nothing is in use or left
over, and the run script checks that no container survives the JVM. It counts right after the JVM has ended, while the reaper of Testcontainers still
waits, so that the count shows what the library itself has stopped.

The workflow runs the same scenarios twice, without and with kept containers, on amd64 and arm64, after the dependencies, the compilation and the image
pulls, so the two times can be compared. It is started by hand, and by itself only for a pull request that changes the code of the library or the load
test.

A second workflow proves the load test itself: it breaks the library in known ways and expects the load test to notice each of them.

## Options considered

- Hand-written scenarios: they cover the combinations someone thought of, which are the ones the other tests already have.
- Run it on every pull request: it takes minutes on two runners for a result that changes only when the life cycle code changes.
- A new random seed on every run: finds more over time, and a failure cannot be repeated until the seed is known. The seed is an input instead and is
  printed with the result.
- Measure with a benchmark harness: the question is what a test run of a service costs, and a Maven run of test classes is that.

## Consequences

- A failure names the scenario, and the same numbers produce it again on any machine.
- The generated classes are not committed; the generator is the source.
- One seed is one order. Running it with other seeds from time to time is part of using it.
- The scenarios use eight of the fifteen container types, and the Spring application has only a data source as a client.
