# 30. A scan looks for known vulnerabilities every week

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

A vulnerability can become known in a version that has been in use for months. Nothing changes in the repository then, so no build notices it. The alerts of
GitHub read the poms, and see neither everything that the dependencies bring along nor the images. The security review of 25 December 2026 found a
vulnerable WireMock and old images by hand.

## Decision

- The workflow "Security scan" runs every Monday, by hand, and on a pull request that changes the poms, an image or the scan.
- It asks for vulnerabilities in what a user of the library gets, with the versions that Maven chooses. When it finds one, the run fails, and GitHub sends an
  e-mail.
- Optional dependencies are left out. The Spring part of the library is one: a project with Spring has its own version, and a project without gets none.
- For the images it only writes a table. Their systems always have some vulnerabilities, most of them out of reach of a test, and Renovate proposes newer
  versions anyway.
- [OSV-Scanner](https://github.com/google/osv-scanner) does the search. Its licence is Apache 2.0, it needs no account, and Go builds it from the source and
  checks the download.
- An exception goes into `security/osv-scanner.toml`, with a reason and a date after which it is looked at again.
- The scan is not a required check, because it can fail without any change.

## Options considered

- Trivy or Grype: they do the same. Their usual actions would be code of another party in the workflows, where so far only actions of GitHub run.
- OWASP Dependency-Check: it compares names and often finds a vulnerability of another product. It needs a key for the database.
- A scan of the poms without Maven: it has to guess which versions Maven chooses.
- An issue for each finding: it needs the right to write, and somebody has to close it.

## Consequences

- Libraries that are packed inside another one, as in `wiremock-standalone`, are only found when the vulnerability names the outer one.
- A vulnerability that GitHub has not reviewed yet names no package in its database, so the scan does not find it. CVE-2026-119078 in Commons Codec was one: an
  IDE showed it on 28 December 2026, seven weeks after it became known.
- A newer version of something that Testcontainers brings has to be a dependency of the library itself. Managed in the parent only, it is what the scan sees and
  not what a user gets. That hid three vulnerabilities of Commons Lang 3.18.0.
- A finding says that a version is affected, not that the library is. Somebody has to look.
