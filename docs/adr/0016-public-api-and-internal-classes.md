# 16. The public API is small and explicit, everything else is internal

- **Status:** Accepted; the package has another name since [record 19](0019-names-for-maven-central.md), some classes since
  [record 21](0021-public-names-before-the-first-release.md)
- **Date:** 2026-12-23

## Context

Nothing has been released yet. With the first release every public class becomes a promise: removing or renaming it needs a new major version. The second
review suggested three changes to the structure: split `ContainerRegistry`, give `release`, `cleanup` and `stop` clearer names, and separate the core from
the test types of Spring. This record looks at which of them have to happen before the first release.

What the code looks like today:

- Apart from the annotations, the library has 21 public classes. The guide and the examples tell a user about 7 of them: `ContainerRegistry`,
  `ContainerType`, `ContainerNotEnabledException`, `AwsEmulatorContainer`, `WireMockContainer`, `AnnotationConfigRegistry` (for `verifyRequests()`) and
  `SelectiveContainersListener` (for a class with `@TestExecutionListeners` of its own).
- `ContainerRegistry` has 24 public methods. 16 answer a question of a test, such as `getPostgres()` and `isEnabled()`. The other 8 run the life cycle,
  such as `register()`, `release()` and `cleanup()`. No consumer project changes anything through them, but a test could: `ContainerRegistry.cleanup()`
  in a test stops the containers of the whole class.
- The confusing names all belong to those 8 methods and to the classes that call them. No user needs them.
- The imports between the packages form no cycle, except that the annotations name the extension and the listener that read them.
- 9 classes import Spring. Two of them only read annotations with it, and one reads the settings files.

So the structure inside is workable. What a release would make expensive is that all of it is visible.

## Decision

Option B, and option C as a step of its own after it. The library separates what a user may rely on from what it needs for itself.

- The 7 classes above and the annotations stay in their packages. Imports in the tests of a service do not change.
- `ContainerRegistry` keeps the 16 methods that read. The other 8 move to an internal class that holds the state; `ContainerRegistry` asks it.
- `AnnotationConfigRegistry` keeps `verifyRequests()` only.
- Every other class, and the two annotations that only the library uses, move to `com.testing.containers.internal`.
- Internal classes can change in any release. The guide says so.
- The methods that move get clearer names on the way: `stopAll()` for `cleanup()`, and `endUse()` for `release()`, which ends the use of the containers
  and lets them run.

## Options considered

**A. Leave everything as it is.** No work and no risk now. Every later clean-up of the inside is then a breaking change, and a tool that derives the
version from the public API would ask for a major version each time an internal class changes.

**B. Hide the inside behind an internal package.** Mostly moves of classes; the one real change is the split of `ContainerRegistry`. The names and the
structure inside can then improve at any time, also after the release. Java does not enforce the boundary: a service can still import an internal class,
but it does so knowingly.

**C. B, and separate modules for the core and for Spring.** A project without Spring would no longer get `spring-boot-starter-test` on its test
classpath. The price is high: the library reads its annotations and its YAML settings with Spring, so both would have to be written again, and the
reading of the annotations is where several bugs were found. It does not break anybody: today's artifact stays and brings the core along. The library
is meant for everybody, and projects without Spring exist that want to use it, so this follows as the next step.

**D. Java modules (`module-info.java`).** The only option in which Java enforces the boundary. Tests usually run on the class path, where it has no
effect.

## Consequences

- Before the first release the change breaks nobody. After it, the same change needs a major version. That is the reason to decide now.
- The load test looks inside the library on purpose; it will import internal classes. The consumer projects need no change.
- 23 of the 45 test classes of the library get new imports. The behaviour does not change, so the existing tests, the load test and the workflow that
  proves it are the check. The faults in `load-test/Break.java` have to follow the lines that move.
- The build fails when a consumer project, the README, the guide or the examples use an internal class.
- An automatic version can be derived from the public API, because the internal package can be left out of the comparison.
- `ContainerRegistry` stays static. That fits one test run per JVM, and test classes in parallel inside one JVM stay unsupported.
- A project without Spring keeps Spring on its test classpath until option C is done.

## Not decided here

The coordinates. The groupId is `com.test.support.lib` and the package is `com.testing.containers`. Maven Central accepts a groupId only from somebody who
can show that the domain, or the GitHub account, belongs to them; `io.github.mibrahim-iti` would qualify. GitHub Packages does not ask for that. Both names
are as hard to change after a release as the API, so this belongs to the decision on publishing.
