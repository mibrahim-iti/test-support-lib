# 36. MariaDB is a type of its own and shares the greeting of MySQL

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

MariaDB began as a copy of MySQL, and an application often says MySQL and runs MariaDB. The image `mariadb` does not start in the MySQL container of
Testcontainers, so `@EnableMySql(image = "mariadb:...")` fails. [Decision 25](0025-mysql-and-its-driver.md) left MariaDB for later.

## Decision

- The type is `MARIADB`, the shortcut `@EnableMariaDb` with an `image`, and the registry has `getMariaDb()`.
- The image is `mariadb:12.3.4`, the newest long-term version, which its makers maintain until June 2029. Renovate stays on `12.3`.
- PostgreSQL, MySQL and MariaDB form one group: a test class can use one of them.
- The driver `mariadb-java-client` is not a dependency of the library. When it is missing, the library says so before it starts anything, as for MySQL.
- MariaDB greets a client in the protocol of MySQL and writes the same line into its log when it listens. So `MySqlGreeting` also notices another program at the
  address of MariaDB, see [decision 34](0034-mysql-and-the-http-containers-notice-another-program.md).
- The address of the container has `sslMode=disable`. Version 4 of the driver wants an encrypted connection by default, and MariaDB 10.11 has no certificate for
  one, so the container would not start. Version 3.5 does not encrypt by default either.

## Options considered

- Let `@EnableMySql` accept the image of MariaDB: one annotation less, but the address would start with `jdbc:mysql:`, which the driver of MariaDB refuses. The
  test would also not say which database it runs.
- The driver as a dependency: its licence, the LGPL, is easier to live with than the one of MySQL, but every user of the library would get a driver that most
  do not need.
- Tell people to use version 3.5 of the driver with an older MariaDB: the library makes the address, so it can avoid the problem.
- `sslMode=allow`, which encrypts when the server can: only version 4 of the driver knows it.
- MariaDB 13: newer, but its versions are maintained only until the next one appears.

## Consequences

- The library has one more module of Testcontainers, `testcontainers-mariadb`, as a dependency.
- The next long-term version of MariaDB needs a change in `renovate.json`.
- A test does not show whether the application can reach a MariaDB over an encrypted connection.

## Evidence

Tried on 28 December 2026 with MariaDB 10.11.14: version 4.0.0 of the driver fails with "Trying to connect with ssl, but ssl not enabled in the server", and
connects with `sslMode=disable`. `OlderMariaDbTest` of the consumer project without Spring runs MariaDB 10.11.
