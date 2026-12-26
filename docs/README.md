# Documentation

| Document                                                      | For whom                             | What it holds                                                                                             |
|---------------------------------------------------------------|--------------------------------------|-----------------------------------------------------------------------------------------------------------|
| [Using the library](usage.md)                                 | A team that adopts the library       | Setup per Spring Boot version, every container, properties, WireMock                                      |
| [When to use it](when-to-use.md)                              | Anyone who compares it with others   | What Spring Boot, Spring Cloud AWS and Floci do better, and what this library adds                        |
| [Examples](examples.md)                                       | Anyone who writes a test with it     | One test class to copy per situation, and the messages you may see                                        |
| [Flows](flows.md)                                             | Anyone who needs to see how it works | The life of a test class, properties, WireMock stubs and the build                                        |
| [Decision records](adr/README.md)                             | Anyone who asks "why is it so"       | The decisions with their options and consequences                                                         |
| [Comparing container runtimes](../compare-runtimes/README.md) | Anyone with two of them              | A script that measures time and memory of Docker Desktop, Kiri and others on your own computer            |
| [Does your test talk to your IDE?](port-test.md)              | Anyone with tests on a Mac           | How to see that a test reaches another program instead of its container, also without this library        |
| [Contributing](contributing.md)                               | Anyone who changes the library       | Build, gates, code style, how to add a container or a service                                             |
| [Releasing](releasing.md)                                     | The maintainer                       | The runbook: a release step by step, what to do when a step fails, and how to renew the token and the key |
| [Open items](open-items.md)                                   | Maintainers                          | Known gaps, with what is verified and what is only suspected                                              |

The [README](../README.md) of the repository is the short overview. The projects in [`consumer-tests`](../consumer-tests) are the examples that the
build runs; [Examples](examples.md) shows them by situation.

A new way to use the library gets an example there, with the test of the build that runs it.
