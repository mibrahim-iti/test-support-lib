# 13. Containers can be kept for the whole test run

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

Containers stopped when their test class ended, and the Spring listener discarded the application context because it held addresses of containers that
were gone. A service with many integration test classes therefore started its containers and its application context once per class. The review named
this the largest cost of the library by far.

## Decision

A setting, `test-support-lib.keep-containers`, keeps containers alive between test classes. It is off by default. The first of these places that has
it decides: a system property; for a Spring test class the `Environment` of its application context, so `application.yml` and profiles work; a file
`test-support-lib.yml`, `.yaml` or `.properties` on the test classpath.

The library needs the setting only when a class ends, and by then the application context of a Spring test class exists. That is why it can ask
Spring instead of reading `application.yml` itself. The setting must be the same for the whole run: a class without a setting goes with what earlier
classes did, and a class that says `false` after containers were kept fails.

With the setting, the end of a class releases its containers instead of stopping them: no container is enabled any more, the system properties are put
back, and the containers keep running. The next class that asks for a container type gets the kept container of that type, at the same address. Because
addresses no longer change, the Spring listener leaves the application context in Spring's cache, and classes with the same containers and
configuration share it. The JVM shutdown hook stops everything.

A class still sees only the containers it asked for. "Enabled" means in use by the current class; "running" can be more than that.

The library empties the WireMock container at the end of every class, because the stubs in it came from that class. It leaves the data of all other
containers alone.

## Options considered

- Make it the default: every service gets the speed, and tests that rely on an empty database per class break without a change on their side.
- An attribute on the annotation instead of a setting: classes with and without kept containers would mix in one run, and a context built for one kind
  could be handed to the other.
- Report every running container as enabled: a class would see containers and properties it never asked for, and its application context would differ
  from the one it gets when it runs alone.
- Read `application.yml` and the profile files directly: the library would repeat a part of what Spring Boot does to find configuration, and would
  disagree with it for imports, environment variables and test property sources.
- Let classes differ in the setting: a class that stops containers would take them away from the cached application context of a class that kept them.
- Reset data between classes: there is no reset that fits every container type, and wiping a database under a shared application context breaks it
  (migrations do not run again). A class that needs fresh containers should be able to ask for them; that is a later step.
- Testcontainers' own reuse feature: it keeps containers across JVM runs, needs a switch on every developer machine and leaves containers behind.

## Consequences

- The cost per test class drops to what the class itself does, for classes that share containers and configuration.
- Data stays between classes. Tests clean up after themselves or use their own names. This is the reason the setting is opt-in.
- A shared application context keeps running between classes, including its message listeners.
- More containers run at the same time, for example Redis and Valkey when different classes use them.
- Containers that a single method enables are kept as well, so method-level annotations no longer cost a start per method.
- The consumer projects run three times in CI: without the setting, with it as a system property, and the Spring project with it in a Spring profile.
  Two test classes in each project check that a container, and on Spring the application context, is shared exactly when the setting is on.
