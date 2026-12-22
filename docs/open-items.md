# Open items

What is known and not done yet. Most of it comes from a review of the code on 22 December 2026 by four reviewers who read the code and could not run it.
An item marked "verified" can be read in the code; an item marked "suspected" rests on how a framework is believed to behave. None of them has a failing
test yet.

## Correctness

| Item                                                                                                                        | State     |
|-----------------------------------------------------------------------------------------------------------------------------|-----------|
| `@Nested` classes: the first nested class that ends stops the containers of the outer class                                | Suspected |
| Two shortcut annotations on one class or method start only one of them, without a message                                   | Verified  |
| If stopping a container throws, the remaining containers are not stopped and the registry still reports them as enabled     | Verified  |
| The registry does not check whether an enabled container still runs, so a crashed container is not replaced                 | Verified  |
| Cleanup stops every container and takes no lock, so test classes must not run in parallel inside one JVM                    | Verified  |
| Spring is detected through `@SpringBootTest` only; slice tests such as `@DataJpaTest` and composed annotations are not seen | Verified  |
| An interrupt while containers start is only reported after every start has ended                                            | Verified  |

## Performance

- Containers stop and the Spring context is rebuilt after every test class. For a service with many integration test classes this is the largest cost by
  far. Keeping containers for the whole test run, and resetting their state between classes, would remove most of it. An estimate for 100 test classes
  that use PostgreSQL: 4 to 6 minutes of container restarts and 8 to 33 minutes of context rebuilds. Not measured.
- Containers that a method enables are started for every method. They could live until the class ends.
- Services can run Surefire with several forks today; each fork has its own containers.

## For services that use the library

- The library is not published to a repository; it has the fixed version `1.0.0` although breaking changes went in.
- The setup with `spring-boot-starter-parent` on Spring Boot 3.5 is documented and not tested.
- A service cannot change an image version, add environment variables or add a container type of its own without changing the library.
- The constant for a private registry in `CommonTestContainers` could be replaced by the setting Testcontainers already has.
- Everything the library needs is a compile dependency, so a service gets Spring Boot's test starter and WireMock whether it uses them or not.
- Most internal classes are public; a service could call `ContainerRegistry.cleanup()` in the middle of a test.

## AWS services

- STS, SES, Cognito and Lambda are not covered. In the comparison they got one or two operations each.
- The emulator does not enforce IAM. An opt-in for AWS Emulator, which does, was considered and not built.
- The emulator ran on amd64 and arm64 with version 2.4.0. Newer versions arrive through Renovate and are not merged automatically.

## Build

- `verify-arm64` and the two consumer jobs are not required checks.
- GitHub Actions are pinned by tag, not by commit.
- No test covers a container that fails to start.
- The image table in the README is kept by hand.
