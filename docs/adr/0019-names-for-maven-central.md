# 19. The names are those of the GitHub account

- **Status:** Accepted
- **Date:** 2026-12-23

Decides what [record 16](0016-public-api-and-internal-classes.md) left open: the coordinates.

## Context

The library will be published to Maven Central, so that everybody can use it without a login. Central accepts a groupId only from somebody who can show that
the name is theirs. The old names, `com.test.support.lib` and `com.testing.containers`, look like they belong to the owners of two domains. After the first
release the names are as hard to change as the API.

## Decision

| What                               | Name                                                                   |
|------------------------------------|------------------------------------------------------------------------|
| groupId                            | `io.github.mibrahim-iti`                                               |
| Artifacts                          | `test-support-lib-parent` and `test-support-lib-containers`, as before |
| Java package                       | `io.github.mibrahimiti.containers`                                     |
| Consumer projects, never published | `com.example.consumer`                                                 |
| Version until the first release    | `1.0.0-SNAPSHOT`                                                       |

- The package has no hyphen, because Java does not allow one.
- `com.example` is reserved for examples, and the consumer projects play the part of somebody else's project.
- The first release is `1.0.0`, because the library is ready to be used. From then on, a change that breaks the public API of
  [record 16](0016-public-api-and-internal-classes.md) needs a new major version.
- Central refuses a version that ends in `-SNAPSHOT`, so an unfinished version cannot be released by accident.

Central also asks for the name, description, address, licence, developer and source repository in the pom, and for jars with the sources and the Javadoc. Every
build makes these jars, so a broken Javadoc comment fails a pull request and not a release. The Javadoc leaves out the internal package.

## Options considered

- A domain of our own: a shorter name, but it costs money every year, and the names are lost with the domain.
- GitHub Packages: accepts any groupId, but everybody who downloads the library needs a GitHub token.
- `0.1.0` as the first release: it leaves room to change the API without a new major version, but it tells people that the library is not ready.
- Changing the groupId only: the package would still carry the name of somebody else's domain, and both change the build of every user.

## Consequences

- A project that uses the library already has to change the groupId, the version and its imports once.
- The names contain the account. If the repository moves to an organisation, the groupId can stay, but it will not match any more.
- Signing and publishing came later, with [record 20](0020-release-workflow-and-automatic-version.md).
