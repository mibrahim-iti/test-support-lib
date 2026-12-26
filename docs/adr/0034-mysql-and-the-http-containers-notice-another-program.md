# 34. MySQL, WireMock and the AWS emulator notice another program during the start

- **Status:** Accepted
- **Date:** 2026-12-26

## Context

[Decision 33](0033-a-container-answers-at-its-own-address.md) checks the address of a container after its start. For MySQL, WireMock and the AWS emulator that
is too late: they count as started only when they answer at that address, so with another program there the start itself waits. WireMock and the emulator waited
for one minute and failed. The driver of MySQL waits for the first word of the server without a limit, and an IDE waits for the client in turn, so a test run
could hang.

## Decision

These containers look at the address while they wait, and end the start with an `AddressTakenException` when another program is there. `ContainerStarter` starts
them again then, three times at most, as it does for the others. Any other failure of a start is not repeated.

- **WireMock and the AWS emulator:** as long as they start, nothing answers. An answer with another status than 200 for three seconds comes from something else.
- **MySQL:** the library waits for the greeting of the server before the driver connects. Another greeting comes from something else, and so does silence for
  two seconds once the log of the container says that MySQL listens on its port. Before that, silence says nothing.

## Options considered

- Give the driver of MySQL a time limit with `socketTimeout`: that ends the waiting, but does not say why, and it would be a setting of the connection only.
- Take the first wrong answer over HTTP as proof: a service that is almost ready could answer with 503 for a moment.
- Wait for a line in the log of these containers and check the address afterwards, as for the others: the health endpoint says more than a log, and it is what
  made the start quick, see [decision 27](0027-start-as-soon-as-ready.md).

## Consequences

- Testcontainers writes the failed start into the log as an error, with the output of the container, also when the next start works.
- A program that does not speak HTTP is not noticed at the address of WireMock or the AWS emulator. The start then runs out of time, as before.
- One more connection to MySQL when it starts.

## Evidence

On a Mac with Docker Desktop, `load-test/BusyPorts.java` listened on 2500 or 3000 of the 16384 ports that Docker Desktop gives to containers, and answered as an
IDE does. The tests of these containers ran ten times next to it, and all of them passed:

| Container    | Starts that met the other program | How long until the library knew |
|--------------|-----------------------------------|---------------------------------|
| WireMock     | 6                                 | About 3 seconds                 |
| MySQL        | 4, two of them in a row           | About 6.5 seconds               |
| AWS emulator | 1                                 | About 3 seconds                 |

With 1600 ports, the same happened to Artemis, Kafka and PostgreSQL once each, which decision 33 covers. The library knew it a moment after their start.
