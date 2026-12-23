# 18. Java 17 and JUnit 5.12 are the lowest supported versions

- **Status:** Accepted
- **Date:** 2026-12-23

Replaces the virtual threads of [record 4](0004-parallel-container-start.md). The containers still start side by side.

## Context

The library needed Java 25 and JUnit 6. It is meant for every Java project, and many are on Java 17 or 21 and on JUnit 5. A Spring Boot 3.5 service had to
change its JUnit version only for this library.

Little stood in the way. The one thing in the library that Java 17 does not have was the executor for virtual threads, and record 4 already noted that they
add nothing measurable. Everything the JUnit extension calls exists in JUnit 5 as well.

## Decision

- The library is compiled for Java 17. `ParallelRunner` starts one ordinary thread per container.
- It supports JUnit 5.12, the version of Spring Boot 3.5, and everything newer, JUnit 6 included. A project decides its own JUnit version.
- Only what CI runs is promised, so both ends are tested: Java 17 with JUnit 5.12, and Java 25 with JUnit 6.
  `plain-junit` also runs on the latest JUnit 5.

## Options considered

- Java 21 as the lowest version: no change to the library at all, but projects on 17 stay out.
- Lower than Java 17: not possible, because Spring 6 needs 17.
- JUnit versions before 5.12: the methods the library calls exist there too, but no run proves that they behave the same.
- Virtual threads where the JVM has them, ordinary threads elsewhere: two ways to do the same thing, without a gain.

## Consequences

- The code cannot use anything newer than Java 17; the compiler rejects it.
- A Spring Boot 3.5 service only has to select Testcontainers 2.
- The library itself is built with JUnit 6, so a project without a JUnit version of its own gets JUnit 6.
- The job `verify-java-17` builds the library on the lowest versions. The consumer projects run on Java 17 and JUnit 5 with Spring Boot 3.5, and on Java 25
  and JUnit 6 with Spring Boot 4.2.
- Renovate leaves the JUnit 5.12 of `plain-junit` alone and keeps its latest JUnit 5 and 6 up to date. A higher lowest version is a decision for
  a person, and a breaking change.
