# Releasing

How a version of the library gets to Maven Central. For the maintainer; a user of the library needs nothing from this page.

## Releasing a version

1. Open [Actions, Release](https://github.com/mibrahim-iti/test-support-lib/actions/workflows/release.yml), choose "Run workflow" on `main` with the mode
   `trial`, and look at the version in its summary.
2. Open a project without Spring that uses the library in IntelliJ, with `1.0.0-SNAPSHOT` after a `mvn install -DskipTests` here. Does the `pom.xml` show a
   vulnerability? The security scan runs before the release as well, but IntelliJ has a list of its own.
3. Is a change in there that no comparison of the API can see, such as another behaviour or a new major version of Testcontainers? Choose the least to raise
   with `at-least`.
4. Run it again with the mode `release`. The job `security` looks for known vulnerabilities, the job `bundle` builds and tests the library, and the job `sign`
   signs it and sends it to Maven Central, which checks it and holds it.
5. When it is "Validated", publish it on [central.sonatype.com](https://central.sonatype.com/publishing/deployments), or drop it there. **A published
   version can never be changed or removed.**
6. The workflow waits up to five and a half hours for the version to appear on Maven Central. Then it makes the
   [release on GitHub](https://github.com/mibrahim-iti/test-support-lib/releases) and its tag by itself. If the version appears later, re-run the job
   `github-release`. If you dropped the version on Central, cancel the run. The notes list every pull request; write above them what a user has to know, with
   a link to "Upgrading from" in the usage guide. The title and the notes can still be changed, the tag and the files cannot.
7. Renovate proposes the new version for the README and the usage guide. That pull request runs "Test the released version": the consumer projects with the
   library from Maven Central.
8. The documents say which version a feature comes with, and that it "is not released yet". Find these sentences with
   `git grep -n -A1 "not released" -- '*.md' ':!docs/adr'` and take the second half away. Check that the version in them is the one that was released.

It can take some time before a published version can be downloaded everywhere.

## When a step fails

- **"Maven Central answered 429"** in "Find the next version": Central gets too many requests from the servers of GitHub. Nothing is wrong with the release.
  Re-run the failed job after a few minutes.
- **The version in the trial is not the one you expect.** The log of "Find the next version" lists what was removed, changed or added since the last release.
- **A step after "Send the bundle to Maven Central" fails.** Look on [central.sonatype.com](https://central.sonatype.com/publishing/deployments) before you
  run anything again: the bundle may be there already.

## Where the secrets are

Only the job `sign` can see the key and the token. It runs the scripts of this repository, `gpg` and `curl`, and no Maven: every plugin, test and test
dependency of a build could read what its job can read. So do not add a build, a cache or an action that is not from GitHub to that job, and do not move
a secret to the job `bundle`. See [decision 29](adr/0029-the-build-of-a-release-has-no-secrets.md).

A release downloads everything it needs and does not use the Maven cache, so `bundle` takes some minutes longer than the other builds.

## How the version is found

The public API is compared with the last release on Maven Central by [semver-check](https://github.com/jagodevreede/semver-check):

| Change                                                                          | Next version after `1.4.2` |
|---------------------------------------------------------------------------------|----------------------------|
| Something public is removed or changed, or the library needs a newer Java       | `2.0.0`                    |
| Something public is added                                                       | `1.5.0`                    |
| Anything else, also every change in `io.github.mibrahimiti.containers.internal` | `1.4.3`                    |

`at-least` can raise the version, never lower it. The version in the poms on `main` ends in `-SNAPSHOT` and only counted for the first release; the workflow
writes the version it found into the poms of its own copy and does not commit it.

What the comparison does not see, so a person has to:

- another behaviour behind the same API,
- a new major version of a dependency, such as Testcontainers,
- an annotation element without a default value. It counts as something added, but breaks every use of the annotation. Give each new element a default.
- another `@Target` or `@Retention` of an annotation,
- the name of a property that the library sets or reads, such as `wiremock.server.base-url` or `test-support-lib.keep-containers`, and the names in
  `ContainerImage`, which are settings too. Renaming one breaks the tests of a user, so it needs a major version.

## The trial

A trial does everything except sending the release: it finds the version, runs the whole build, signs with a throwaway key, packs the bundle and checks it. It
needs no account and no secrets. It also runs on a pull request that changes the release workflow, its scripts or the poms of the library, together with
the tests of the scripts:

- `release/test-sign-bundle.sh` signs a small bundle and checks it, also with a wrong passphrase and with a file that does not belong there.
- `release/test-next-version.sh` changes the library in known ways and looks at the version that comes out.
- `release/test-github-release.sh` tests the last step with stand-ins for Central and GitHub.
- `release/test-expiry.sh` tests the reminder below with a stand-in for GitHub.

## Setting it up, once

Only the owner of the account can do this. Never put one of these values in an issue, a chat or a file of the repository.

1. **Account.** Sign in on [central.sonatype.com](https://central.sonatype.com) with the GitHub account `mibrahim-iti`. Under Namespaces,
   `io.github.mibrahim-iti` has to be verified.
2. **Token.** Generate one on [central.sonatype.com/usertoken](https://central.sonatype.com/usertoken). It is shown only once.
3. **Key.** The name and the address in the key are public. It gets no subkey, because Central checks only the main key.

   ```bash
   brew install gnupg
   gpg --quick-generate-key "Your Name <your address>" rsa4096 sign 2y
   gpg --list-secret-keys --keyid-format long            # the ID stands after rsa4096/
   gpg --keyserver keyserver.ubuntu.com --send-keys <ID>
   ```

   Check that the key server has it: `gpg --keyserver keyserver.ubuntu.com --recv-keys <ID>` has to say `unchanged: 1`. Without the public key, Central
   refuses the release with "Could not find a public key by the key fingerprint". Then send it again and re-run the failed job.

   Keep a copy of the key and its passphrase in a password manager.
4. **Secrets.** In the settings of the repository, under Environments, create `maven-central`. Allow it for the branch `main` only, and add four secrets there,
   not under the secrets of the repository, which every workflow on a branch could read:

   | Secret             | Value                                                                                |
   |--------------------|--------------------------------------------------------------------------------------|
   | `CENTRAL_USERNAME` | The username of the token                                                            |
   | `CENTRAL_PASSWORD` | The password of the token                                                            |
   | `GPG_PRIVATE_KEY`  | What `gpg --armor --export-secret-keys <ID>` prints, from the first to the last line |
   | `GPG_PASSPHRASE`   | The passphrase of the key                                                            |

5. **Dates.** In the settings of the repository, under Secrets and variables, Actions, Variables, add two repository variables with a date such as
   `2027-12-31`. They are no secrets.

   | Variable                | Value                                                     |
   |-------------------------|-----------------------------------------------------------|
   | `CENTRAL_TOKEN_EXPIRES` | The last day of the token                                 |
   | `GPG_KEY_EXPIRES`       | The last day of the key, as `gpg --list-secret-keys` says |

## Renewing the token and the key

The workflow "Expiry reminder" looks at the two dates every Monday and opens an issue two weeks before one of them. A release warns about the same, and stops
when a date has passed.

- **Token.** Generate a new one on [central.sonatype.com/usertoken](https://central.sonatype.com/usertoken), replace the secrets `CENTRAL_USERNAME` and
  `CENTRAL_PASSWORD`, and set `CENTRAL_TOKEN_EXPIRES`.
- **Key.** Extend it with `gpg --edit-key <ID>`, `expire` and `save`, send it to the key server again, replace the secret `GPG_PRIVATE_KEY`, and set
  `GPG_KEY_EXPIRES`.

GitHub switches off scheduled workflows in a public repository after 60 days without activity. It sends an e-mail first; one click on the Actions page keeps
the reminder on.
