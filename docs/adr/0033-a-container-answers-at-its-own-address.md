# 33. A container has to answer at its own address

- **Status:** Accepted
- **Date:** 2026-12-26

## Context

On a Mac, a run of the consumer project `spring-boot-app` failed twice: Redis answered with an `H`, and PostgreSQL did not answer for 50 seconds. IntelliJ was
listening on both ports, `127.0.0.1:63139` and `127.0.0.1:62789`. Docker Desktop opens a port of a container on all addresses and takes its number from the
range that the programs of the Mac use as well. macOS allows both at the same time, and a connection to `localhost` goes to the program that listens on
`127.0.0.1`.

The library had waited for a line in the log of the container, which says nothing about the address. IntelliJ alone had more than twenty such ports open at that
moment, so this can happen to everybody who runs tests next to an IDE.

## Decision

After the start of a container, `ServiceCheck` says the smallest thing that its service understands and looks at the first bytes of the answer. When another
program answers, `ContainerStarter` stops the container and starts it again, which gives it another port. After three starts it fails and names the addresses.

This covers Artemis, Kafka, PostgreSQL, Redis and Valkey. MySQL, WireMock and the AWS emulator count as started only after an answer to a real request, so tests
never talk to another program instead of them.

## Options considered

- `withStartupAttempts` of Testcontainers: it repeats every start that fails, also one that can never work, and each of them can take a minute.
- Try to open the port on `127.0.0.1` to see whether it is taken: that depends on how a runtime opens its ports, so it would be right for one and wrong for
  another.
- Choose the ports in the library: between the choice and the start another program can take the port, and Docker can run on another computer.
- Use the driver of each service: a service would need the driver of everything it starts, also in a project without Spring.

## Consequences

- One more connection per container, on the same computer.
- An image that does not speak the protocol of its container type fails at the start and not in the first test.
- When another program has the port of MySQL, WireMock or the AWS emulator, the start still waits until it runs out of time and is not repeated, see
  [open items](../open-items.md).
