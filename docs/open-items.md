# Open items

What is known and not done yet. Most of it comes from a review of the code on 22 December 2026 by four reviewers who read the code and could not run it.
An item marked "verified" can be read in the code; an item marked "suspected" rests on how a framework is believed to behave. None of them has a failing
test yet. Three items of the review are closed and no longer listed: `@Nested` classes, two shortcut annotations on one class, and a container that
cannot be stopped.

## Correctness

| Item                                                                                                                             | State    |
|----------------------------------------------------------------------------------------------------------------------------------|----------|
| The registry does not check whether an enabled container still runs, so a crashed container is not replaced                      | Verified |
| When a class ends, the containers of every class stop, so test classes must not run in parallel inside one JVM                   | Verified |
| A Spring test class with `@TestInstance(PER_CLASS)` whose context does not start leaves its containers in use for the next class | Verified |
| Without Spring, a `PER_CLASS` test class cannot use a container in a field initialiser or constructor: they start after it       | Verified |
| A program that does not speak HTTP is not noticed on the port of WireMock or the AWS emulator, so the start runs out of time     | Verified |
| An interrupt while containers start is only reported after every start has ended                                                 | Verified |
| A `@Nested` class is recognised through `@Nested`; Spring's `@NestedTestConfiguration(OVERRIDE)` is not taken into account       | Verified |

## Performance

- By default containers stop and the Spring context is rebuilt after every test class. `test-support-lib.keep-containers=true` removes both; it is opt-in
  because data then stays between classes. What it saves for a real service is not measured.
- With kept containers nothing but WireMock is reset between classes. A class that needs empty containers asks for new ones with `@FreshContainers`,
  which costs a container start and the contexts that used the old container.
- `KeptApplicationContexts` remembers one entry per Spring test class until the JVM exits.
- `@FreshContainers` on a `@Nested` class does not replace a container that another nested class of the same outer class has added. The library does
  not record which class added a container.
- A kept container that crashed is replaced by a new one at a new address; a Spring context that was built with the old address is not discarded.
- Containers that a `@Nested` class adds live until the outermost class ends. They could stop with the nested class.
- Services can run Surefire with several forks today; each fork has its own containers.

## For services that use the library

- A service cannot add environment variables or a container type of its own without changing the library.
- A test class cannot use two of PostgreSQL, MySQL and MariaDB together, because each is announced as the one data source of the application. An application
  with two databases would need names of its own for the second one.
- With kept containers, test classes that alternate between two versions of an image restart the container each time. Keeping one per version would avoid that.
- Everything the library needs is a compile dependency, so a service gets WireMock and the database modules of Testcontainers whether it uses them or not.
- Java does not stop a service from importing a class of `io.github.mibrahimiti.containers.internal`; only the name warns.

## AWS services

- Cognito, EventBridge, Kinesis, KMS, Lambda, SES, Step Functions and STS are covered with one or a few operations each. Running a Lambda function is
  not tested; it needs a container runtime inside the emulator.
- The emulator waits at most 30 seconds in a `Wait` state of Step Functions, where AWS waits the full time.
- IAM has no container type of its own. The emulator answers IAM calls on the same endpoint, which the Lambda test uses to create a role.
- The AWS SDK can take a per-service endpoint from a system property, so a client would need no endpoint in code. The library does not set it; the
  property names in the two AWS guides differ and were not tried.
- The emulator does not enforce IAM. An opt-in for AWS Emulator, which does, was considered and not built.
- The emulator ran on amd64 and arm64 with version 2.7.0. Newer versions arrive through Renovate and are not merged automatically.

## Ideas

- Emulators for Azure and Google Cloud. The makers of Floci have one for each, `floci-az` and `floci-gcp`, under the same licence. Each would need container
  types, properties and tests of its own.
- Another container runtime than Docker. [Kiri](https://github.com/libracoder/kiri) works on a Mac, see
  [the usage guide](usage.md#another-runtime-than-docker). That was tried and measured by hand; no build does it.

## Build

- The build runs one or two older versions of a container, not every version that somebody can choose.
- The security scan looks at the versions that the build of the library chooses, where the parent manages some of them. Maven does not hand a managed version on
  to a project that uses the library: it gets the one that the library or Testcontainers names. For the Commons libraries a consumer project tests that.
- The load test does not ask for another image version. The integration tests cover a kept container that is replaced because of its version.
- The load test covers PostgreSQL, MySQL, MariaDB, Redis, Valkey, Artemis, Kafka, WireMock and seven AWS services. It does not run test classes in
  parallel, does not mix kept and not kept classes in one run, and its Spring application has a data source as its only client.
