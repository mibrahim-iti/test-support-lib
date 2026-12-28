# 37. The security scan sees what a user gets, and a release waits for it

- **Status:** Accepted
- **Date:** 2026-12-28

Adds to [decision 30](0030-a-weekly-security-scan.md).

## Context

IntelliJ showed eight vulnerabilities in a project that uses version 2.2.0. The scan had found none of them on the same day, for three reasons:

- **Other versions.** It looked at the dependencies in the build of the library, where the parent manages Commons Lang 3.22.0. Maven does not hand a managed
  version on, so a user got 3.18.0 from Testcontainers.
- **A slow database.** OSV-Scanner knows a vulnerability of a Maven package when GitHub has reviewed it. The one of Commons Codec had waited for seven weeks.
- **No effect on a release.** The scan runs every Monday and on some pull requests. Nothing kept a release from going out.

## Decision

- `security/consumer` is a project that has only the library. The scan looks at what Maven chooses there.
- The scan also reads the official [CVE list](https://github.com/CVEProject/cvelistV5), the entries of this year and the last one. An entry counts when it names
  the Maven package and the version is affected. An exception in `security/osv-scanner.toml` counts for both.
- The release runs the scan of the dependencies. Nothing is signed or sent when it finds something.

## Options considered

- A test class: a new vulnerability would fail the tests of everybody, also of a pull request that has nothing to do with it, and the tests would need the
  internet.
- The name of the product where an entry names no package: tried with Spring. An entry says "Spring Framework" and not which part, so `spring-core` alone had 37
  findings, most of them about web applications.
- The National Vulnerability Database: it asks for a key to be used often, and its names of products need the same guessing.
- OSS Index of Sonatype: it needs an account and a token.

## Consequences

- A release can stop because of a vulnerability that became known the day before. It takes an update or an exception with a reason.
- The scan downloads the CVE list, which takes one to three minutes.
- No list is complete. The steps of a release therefore also say to look at the library in IntelliJ, which has a list of its own.

## Evidence

Tried on 28 December 2026 with the versions that a user of 2.2.0 gets, written down by hand: the CVE list has CVE-2026-119078 of Commons Codec and
CVE-2026-159123, CVE-2026-159125 and CVE-2026-159126 of Commons Lang, and nothing for the versions after the update. The other four that IntelliJ showed are
those of the Spring Framework.
