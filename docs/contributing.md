# Contributing

How to change the library, and what a change has to pass.

## Building

```bash
mvn verify                                    # the library: tests with real containers, coverage, SpotBugs
mvn install -DskipTests                       # put the library into the local Maven repository
mvn --file consumer-tests/pom.xml verify      # the consumer projects on Spring Boot 3.5 and JUnit 5, with and without spring-boot-starter-parent
mvn --file consumer-tests/pom.xml verify --activate-profiles boot-4.2   # and on Spring Boot 4.2 and JUnit 6
mvn --file consumer-tests/pom.xml verify -Dtest-support-lib.keep-containers=true -Dexpect.kept=true   # the same tests with kept containers
(cd consumer-tests/gradle && ./gradlew test)  # the projects that Gradle builds
```

`expect.kept` is not a setting of the library. It tells the consumer tests and the load test what the run is meant to do, so that a setting which does
not arrive fails them. Without it they expect containers that stop after every class.

The build needs Docker and Java 17 or newer; the load test needs Java 25. The compiler rejects what Java 17 does not have, also on a newer JDK. To build
with the lowest JUnit version the library supports, add `-Djunit.version=5.12.2`.

## What the build enforces

| Gate            | Where                      | Rule                                                              |
|-----------------|----------------------------|-------------------------------------------------------------------|
| Compiler        | `maven-compiler-plugin`    | A warning fails the build                                         |
| Tests           | Surefire                   | Real containers, no mocks of the containers                       |
| Javadoc         | `maven-javadoc-plugin`     | An error in a comment fails the build, a missing comment does not |
| Coverage        | JaCoCo                     | At least 95 percent of the lines                                  |
| Null            | NullAway, Java 22 or newer | A `null` where the code does not expect one fails the build       |
| Static analysis | SpotBugs, effort Max, Low  | One finding fails the build. It runs after the tests              |
| Architectures   | CI                         | amd64 and arm64                                                   |
| Versions        | CI                         | Java 17 with JUnit 5.12 and the latest 5, Java 25 with JUnit 6    |
| Consumers       | CI                         | Spring Boot 3.5 and 4.2, and a project without Spring Boot        |
| Gradle          | CI                         | The same three with Gradle 9, and all but Spring Boot 4 with 7.6  |

SpotBugs looks at the compiled classes of the library, not at the tests. It is strict: for example it rejects a method that throws a plain
`RuntimeException`.

The jobs on GitHub keep what Maven downloads, see [`set-up-maven`](../.github/actions/set-up-maven/action.yml). When one still fails with
"429 Too Many Requests" from Maven Central, re-run the failed job.

## Code style

- The formatter is the IntelliJ scheme of the project; `.editorconfig` holds the basics: two spaces, a line of at most 160 characters.
- New code uses the full line width. Line breaks in existing code stay as they are; a change does not reformat the lines around it.
- A chain of calls that does not fit on one line gets one call per line.
- Members are ordered: constants and fields first, then static methods, then instance methods, each group in alphabetical order.
- A method never returns `null`. When there may be nothing to return, it returns an `Optional` or an empty collection. The one exception is a method of a
  framework that asks for `null`.
- A method or constructor does not take an `Optional`. An overload or an enum says the same without a wrapper.
- A method that other classes can call checks its input first, with `Assert` in `internal/support`: `Assert.notNull(image, "image must not be null")`. Do not
  use the one of Spring, a project without Spring does not have it. A private method relies on that. `CodeRulesTest` checks these three rules for every class
  of the library, and that every package has a `package-info.java` with `@NullMarked`.
- With `@NullMarked` everything is meant to be there. What can be missing, such as a field that is filled later, is marked with `@Nullable` of JSpecify.
  [NullAway](https://github.com/uber/NullAway) checks that when the library is compiled, see [decision 26](adr/0026-nullaway.md). When it reports a value
  that a map or a library may not have, handle the missing value; do not silence the check.
- A text that a class uses three times or more is a constant, also the message of a check: `IMAGE_REQUIRED = "image must not be null"`.
- A value with a rule of its own is not passed around as a `String` or an `int`. It gets a record in `internal/model` that checks it when it is created, such
  as `ImageName` or `ProfileName`. Annotations can only hold plain values, so the class that reads an annotation makes the record.
- A class that only holds values and compares them is a record, not a class with fields, `equals` and `hashCode` written by hand.
- Comments and messages are plain English and say why, not what.
- Design follows SOLID. A class has one reason to change; adding a container or a service should not mean editing code that is unrelated to it.
- Only dependencies and images under a free licence.

## Load test

The load test runs many generated test classes in one JVM and checks after every test that a class sees exactly the containers it asked for, that they
answer, and that nothing of another class is left: no property, no WireMock stub and, without kept containers, no container. It runs each set twice,
with containers that stop after every class and with kept containers, and reports the time, the number of containers started, the most that ran at
once and the application contexts built.

```bash
mvn install -DskipTests
java load-test/Generate.java 120 1        # number of classes, seed; the same numbers give the same classes in the same order
load-test/run.sh default
load-test/run.sh kept -Dtest-support-lib.keep-containers=true
```

On GitHub it is the workflow "Load test", started by hand with the number of classes and the seed. It runs by itself only for a pull request that
changes the code of the library or the load test. Run it with a new seed now and then: a seed fixes one order of the classes, and a failure that
depends on the order needs the right one to show.

### Proving that it can fail

A check that never fails says nothing. The workflow "Prove the load test" breaks the library in thirteen known ways, one per job, such as a stub that is not
removed or a kept container that is not stopped. A job is green when the load test has noticed. One more job runs the library as it is and has to pass.
It runs by itself for a pull request that changes the load test. Start it by hand after a change to the life cycle of the containers.

The faults are in `load-test/Break.java`: a line of the library and what takes its place. When such a line changes, the job stops and says so, and the
fault has to follow. A new check in the load test deserves a fault that only this check can notice. When only two particular classes together can notice
a fault, the generator writes them for every seed, as `writeTwins` does, and does not leave it to chance.

### Another program on the port of a container

On a Mac, Docker Desktop can give a container a port on which another program listens. The machines of GitHub cannot show that. `BusyPorts` behaves like an IDE
with very many open ports, so it happens in almost every run. Start it in one terminal and the consumer projects in another:

```bash
java load-test/BusyPorts.java 2500        # how many ports; stop it with Ctrl+C
mvn --file consumer-tests/pom.xml verify
```

[Does your test talk to your IDE?](port-test.md) explains it for users.

All tests have to pass. When a container meets the program three times in a row, its test fails and says so; with 2500 ports that is rare. Do this after a
change to how containers start, and for a new container.

## Adding an AWS service

1. `enums/ContainerType`: a constant with `true`. Where Spring Cloud AWS configures the service, its name must be the one in
   `spring.cloud.aws.<name>.endpoint`.
2. `registry/ContainerRegistry`: a `getXxx()` method.
3. `annotations/aws/EnableXxx`: the shortcut annotation.
4. `internal/services/ContainerProperties`: only when the service needs a property of its own, as S3 does.
5. Tests: `ContainerTypeTest`, `ShortcutAnnotationsTest`, and a real call in `AwsEmulatorAnswersIntegrationTest`.
6. `consumer-tests`: a case in `AwsIntegrationTest`.
7. Documentation: `README.md`, `docs/usage.md` and an example in `docs/examples.md`. Say there which version it comes with, because `main` is ahead
   of the last release.

The start code needs no change: one emulator serves every AWS service.

## Adding another container

Everything above, with the shortcut annotation in the package of its kind, such as `annotations/database` or `annotations/messaging`, and in addition:

1. `internal/common/ContainerImage`: the image with a fixed version that exists for amd64 and arm64, under the name of its container type. The setting
   `test-support-lib.images.<name>` follows from it; add it to the table in `docs/usage.md`.
2. `internal/common/CommonTestContainers`: how the container is created.
3. `internal/common/ServiceCheck`: what a client says first and how the service answers. A container that only counts as started after a real request, as
   WireMock does, has to notice another program while it waits: with `HealthEndpoint` when it speaks HTTP. See
   [decision 33](adr/0033-a-container-answers-at-its-own-address.md) and [decision 34](adr/0034-mysql-and-the-http-containers-notice-another-program.md).
4. `internal/services/DockerContainersManager`: its entry in `NEW_CONTAINERS`.
5. `internal/services/ContainerProperties`: the properties of the container. When another type sets the same ones, both belong to a group in
   `TYPES_WITH_THE_SAME_PROPERTIES` of `DockerContainersManager`, and in `fits` and `sharesItsProperty` of the load test.

The shortcut is called `@Enable` and the name of the technology. Only when Spring has an annotation with that name it ends in `Container`, as
`@EnableKafkaContainer` does, see [decision 24](adr/0024-kafka-and-its-name.md).

## Start times

The workflow "Start times" measures how long each container takes to start and to stop, with the library of `main` and with the one of the pull request, on
the same machine. It runs when the code of the library changes and writes a table into its summary. It has no limit that a change could break, because the
machines of GitHub are too uneven, so look at the table when a change touches how containers start. By hand, for the installed library:

```bash
mvn --file load-test/pom.xml test -Dtest=StartTimes   # writes load-test/target/start-times.txt: name, start and stop in milliseconds
```

## Versions of dependencies

Every version is a property of a parent, sorted by name: `pom.xml` for the library and `consumer-tests/pom.xml` for the projects that use it. A module names
what it needs without a version. In the consumer projects the BOMs and the drivers keep a `${...}` of the parent instead: what this parent manages would win
over Spring Boot, and the projects have to prove what Spring Boot brings.

Renovate goes by the file in which a version is written. When one moves, look at `matchFileNames` in `renovate.json`.

## Changing an image version

Change the version in `internal/common/ContainerImage` and in the table of the README. Renovate does both for you: it reads the enum and the table, and
proposes updates as pull requests. `ReadmeImageTableTest` fails when the two differ. The arm64 job shows whether the new image exists for both architectures.

Renovate follows the name of an image. When a project gives its image another name, no update comes any more and nothing says so, as with Artemis in 2026. The
table of the security scan shows it: the number of vulnerabilities of that image only grows.

## Known vulnerabilities

The workflow "Security scan" looks for known vulnerabilities every Monday, on a pull request that changes a dependency, and before a release, which stops when
something is found. See [decision 30](adr/0030-a-weekly-security-scan.md) and [decision 37](adr/0037-the-scan-sees-what-a-user-gets.md). When it fails, its
summary names the package and the version with the fix. Update the package. If the library cannot be affected, add the vulnerability to
`security/osv-scanner.toml`, with the reason and a date after which it is looked at again. The table of the images is for information.

A newer version of something that Testcontainers brings has to be a dependency of the library itself. A version that only the parent manages does not reach a
user.

`security/test-scan.sh` tests the script without a scanner. To look at what a user gets in the CVE list, which needs no scanner and downloads the list first:

```bash
mvn install -DskipTests
mvn --file security/consumer/pom.xml org.cyclonedx:cyclonedx-maven-plugin:2.9.3:makeBom -DoutputFormat=json -DoutputName=library.cdx
security/scan.sh cve-list security/consumer/target/library.cdx.json
```

The other two commands of the script need [OSV-Scanner](https://google.github.io/osv-scanner/).

## Pull requests

- One topic per branch and per pull request.
- `main` is protected: changes arrive through a pull request, and the checks `verify`, `verify-arm64`, `verify-java-17`, `consumer-boot-3.5`,
  `consumer-boot-4.2` and `consumer-gradle` must pass. The rule names the jobs, so a job that gets another name, for example for a new
  Spring Boot version, has to be renamed in the rule as well. The load test is not required, because it runs only for some changes and a pull request
  without it could never be merged.
- An action in a workflow is named by its commit, with the version behind it, such as `actions/checkout@<commit> # v5.1.0`. GitHub refuses others.
- A new setting also gets an entry in `META-INF/spring-configuration-metadata.json`, which IDEs read. `ConfigurationMetadataTest` fails without it.
- A new element of a public annotation gets a default value; without one it breaks every use of the annotation.
- The description has the sections Summary, Changes, Behaviour changes and Tests. A change in behaviour is always named, also a small one.
- A new feature gets a test in the library, a case in the consumer projects, with and without Spring, and an example in [`docs/examples.md`](examples.md).
- A decision that shapes the library gets a record in [`docs/adr`](adr/README.md).
