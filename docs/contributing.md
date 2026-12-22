# Contributing

How to change the library, and what a change has to pass.

## Building

```bash
mvn verify                                    # the library: tests with real containers, coverage, SpotBugs
mvn install -DskipTests                       # put the library into the local Maven repository
mvn --file consumer-tests/pom.xml verify      # the consumer projects on Spring Boot 3.5, with and without spring-boot-starter-parent
mvn --file consumer-tests/pom.xml verify --activate-profiles boot-4.2
mvn --file consumer-tests/pom.xml verify -Dtest-support-lib.keep-containers=true   # the same tests with kept containers
```

The build needs Docker and Java 25.

## What the build enforces

| Gate                    | Where                         | Rule                                                              |
|-------------------------|-------------------------------|-------------------------------------------------------------------|
| Compiler                | `maven-compiler-plugin`       | A warning fails the build                                         |
| Tests                   | Surefire                      | Real containers, no mocks of the containers                       |
| Coverage                | JaCoCo                        | At least 95 percent of the lines                                  |
| Static analysis         | SpotBugs, effort Max, Low     | One finding fails the build. It runs after the tests              |
| Architectures           | CI                            | amd64 and arm64                                                   |
| Consumers               | CI                            | Spring Boot 3.5 and 4.2, and a project without Spring Boot        |

SpotBugs looks at the compiled classes of the library, not at the tests. It is strict: for example it rejects a method that throws a plain
`RuntimeException`.

## Code style

- The formatter is the IntelliJ scheme of the project; `.editorconfig` holds the basics: two spaces, a line of at most 160 characters.
- New code uses the full line width. Line breaks in existing code stay as they are; a change does not reformat the lines around it.
- A chain of calls that does not fit on one line gets one call per line.
- Members are ordered: constants and fields first, then static methods, then instance methods, each group in alphabetical order.
- Comments and messages are plain English and say why, not what.
- Design follows SOLID. A class has one reason to change; adding a container or a service should not mean editing code that is unrelated to it.
- Only dependencies and images under a free licence.

## Adding an AWS service

1. `enums/ContainerType`: a constant with `true`. Where Spring Cloud AWS configures the service, its name must be the one in
   `spring.cloud.aws.<name>.endpoint`.
2. `registry/ContainerRegistry`: a `getXxx()` method.
3. `annotations/EnableXxxOnlyTest`: the shortcut annotation.
4. `services/ContainerProperties`: only when the service needs a property of its own, as S3 does.
5. Tests: `ContainerTypeTest`, `ShortcutAnnotationsTest`, and a real call in `AwsEmulatorAnswersIntegrationTest`.
6. `consumer-tests`: a case in `AwsIntegrationTest`.
7. Documentation: `README.md` and `docs/usage.md`.

The start code needs no change: one emulator serves every AWS service.

## Adding another container

Everything above, and in addition:

1. `enums/ContainerImage`: the image with a fixed version that exists for amd64 and arm64.
2. `common/CommonTestContainers`: how the container is created.
3. `services/DockerContainersManager`: an `initXxx` method and its entry in `INIT_ACTIONS`.
4. `services/ContainerProperties`: the properties of the container.

## Changing an image version

Change the version in `enums/ContainerImage` and in the table of the README. Renovate does the first for you: it reads the enum and proposes updates as
pull requests. The arm64 job shows whether the new image exists for both architectures.

## Pull requests

- One topic per branch and per pull request.
- `main` is protected: changes arrive through a pull request, and the check `verify` must pass.
- The description has the sections Summary, Changes, Behaviour changes and Tests. A change in behaviour is always named, also a small one.
- A new feature gets a test in the library and a case in both consumer projects.
- A decision that shapes the library gets a record in [`docs/adr`](adr/README.md).
