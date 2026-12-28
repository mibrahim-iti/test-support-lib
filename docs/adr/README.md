# Decision records

One file per decision that shaped the library. Each says what the situation was, what was decided, what else was considered and what follows from it.

| No. | Decision                                                                                                         |
|-----|------------------------------------------------------------------------------------------------------------------|
| 1   | [Floci is the AWS emulator](0001-floci-as-aws-emulator.md)                                                       |
| 2   | [The emulator container is named after its role](0002-emulator-container-named-after-its-role.md)                |
| 3   | [One container type per AWS service, one container for all of them](0003-one-container-type-per-aws-service.md)  |
| 4   | [Containers start side by side on virtual threads](0004-parallel-container-start.md)                             |
| 5   | [One source for all properties, and system properties are put back](0005-one-source-for-properties.md)           |
| 6   | [Images are pinned, Renovate proposes updates](0006-pinned-images-and-renovate.md)                               |
| 7   | [The build runs on amd64 and on arm64](0007-build-on-amd64-and-arm64.md)                                         |
| 8   | [Consumer projects test the library from the outside](0008-consumer-projects.md)                                 |
| 9   | [A test method can declare WireMock stubs under a class-level container](0009-wiremock-stubs-per-method.md)      |
| 10  | [The licence stays Apache 2.0](0010-apache-licence.md)                                                           |
| 11  | [Enabling annotations next to each other add up](0011-enabling-annotations-add-up.md)                            |
| 12  | [Containers live until the outermost annotated class ends](0012-containers-until-the-outermost-class-ends.md)    |
| 13  | [Containers can be kept for the whole test run](0013-kept-containers.md)                                         |
| 14  | [A test class can ask for fresh containers](0014-fresh-containers.md)                                            |
| 15  | [A generated load test, started by hand](0015-load-test.md)                                                      |
| 16  | [The public API is small, everything else is internal](0016-public-api-and-internal-classes.md)                  |
| 17  | [Spring is optional in one artifact](0017-spring-is-optional.md)                                                 |
| 18  | [Java 17 and JUnit 5.12 are the lowest supported versions](0018-java-17-and-junit-5.md)                          |
| 19  | [The names are those of the GitHub account](0019-names-for-maven-central.md)                                     |
| 20  | [A release is started by hand and finds its own version](0020-release-workflow-and-automatic-version.md)         |
| 21  | [The public names before the first release](0021-public-names-before-the-first-release.md)                       |
| 22  | [A project can choose its image versions](0022-a-project-chooses-its-images.md)                                  |
| 23  | [The shortcut annotations are grouped by kind](0023-annotation-packages.md)                                      |
| 24  | [Kafka runs from the native image, and its annotation has a longer name](0024-kafka-and-its-name.md)             |
| 25  | [MySQL runs its long-term version, and the project brings the driver](0025-mysql-and-its-driver.md)              |
| 26  | [NullAway checks null at compile time](0026-nullaway.md)                                                         |
| 27  | [A container counts as started as soon as it is ready](0027-start-as-soon-as-ready.md)                           |
| 28  | [A test does not reach another server unnoticed](0028-a-test-does-not-reach-another-server.md)                   |
| 29  | [The build of a release has no secrets](0029-the-build-of-a-release-has-no-secrets.md)                           |
| 30  | [A scan looks for known vulnerabilities every week](0030-a-weekly-security-scan.md)                              |
| 31  | [Every shortcut annotation can name an image](0031-every-annotation-can-name-an-image.md)                        |
| 32  | [Kept containers keep the AWS credentials](0032-kept-containers-keep-the-aws-credentials.md)                     |
| 33  | [A container has to answer at its own address](0033-a-container-answers-at-its-own-address.md)                   |
| 34  | [MySQL and HTTP containers notice another program](0034-mysql-and-the-http-containers-notice-another-program.md) |
| 35  | [A test class gets all its containers or none](0035-all-containers-of-a-test-class-or-none.md)                   |
| 36  | [MariaDB is a type of its own and shares the greeting of MySQL](0036-mariadb.md)                                 |
| 37  | [The security scan sees what a user gets, and a release waits for it](0037-the-scan-sees-what-a-user-gets.md)    |
| 38  | [A project without Spring gets nothing of Spring](0038-no-spring-without-spring.md)                              |

## Adding a record

Copy the newest file, take the next number and keep the sections: Context, Decision, Options considered, Consequences, and Evidence when there are
measurements. A record is not edited when a decision changes; a new record replaces it and the old one gets the status "Superseded by" with a link.
