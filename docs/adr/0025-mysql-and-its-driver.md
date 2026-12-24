# 25. MySQL runs its long-term version, and the project brings the driver

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

MySQL is the second database. It is announced through the same Spring properties as PostgreSQL, and Testcontainers waits for it with a JDBC connection, while it
waits for PostgreSQL with a line in the log. So the driver is needed to start the container, not only to use it.

## Decision

- The type is `MYSQL`, the shortcut `@EnableMySql` with an `image` like `@EnablePostgres`, and the registry has `getMySql()`.
- The image is `mysql:9.7.4`, the long-term support version. Renovate stays on `9.7`.
- The driver `mysql-connector-j` is not a dependency of the library. When it is missing, the library says so before it starts anything.
- Types that are announced through the same properties form a group, and a test can use one type of a group. The rule for Redis and Valkey became a list of
  groups, so another database only joins the list.

## Options considered

- The driver as a dependency: it works at once, but its licence is the GPL with an exception for open source, and every user of the library would get it, also
  those who use no MySQL and those whose software is not open source.
- Leaving a missing driver to Testcontainers: it tries three times and then hides the reason behind a failed start.
- PostgreSQL and MySQL in one test with properties of their own: an application with two data sources configures them under names of its own, which the library
  cannot know. Such a test can take the addresses from the registry only when both may run, and that needs a design of its own.
- The newest MySQL: it is supported only until the next one appears.

## Consequences

- A project without the driver gets a message instead of a container.
- MariaDB needs a type of its own.
- An application with two kinds of databases cannot be tested as a whole.
