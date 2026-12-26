# Does your test talk to your IDE?

On a Mac, a test can reach another program instead of its container, for example your IDE. Docker Desktop publishes a container on all addresses, a program that
listens on `127.0.0.1` can have the same port number, and a connection to `localhost` then goes to that program. The test fails with a strange error or hangs,
and is green in the next run. This page shows how to see it on your own computer. The first two steps don't need this library.

| Step                                                           | You need                                    | It shows                                        |
|----------------------------------------------------------------|---------------------------------------------|-------------------------------------------------|
| [1. Ten seconds with nginx](#1-ten-seconds-with-nginx)         | Docker, Python 3                            | Whether your computer has the problem           |
| [2. Your own tests](#2-your-own-tests)                         | Docker, Java 17+, tests with Testcontainers | What it does to your tests                      |
| [3. The same with this library](#3-the-same-with-this-library) | Docker, Java 17+, Maven, Git                | That the containers start again on another port |

All programs here listen on your own computer only. Nothing is left when they have stopped.

## 1. Ten seconds with nginx

Python takes port 55123 on `127.0.0.1`, then Docker starts nginx on the same port:

```bash
python3 -m http.server 55123 --bind 127.0.0.1 --directory "$(mktemp -d)" >/dev/null 2>&1 &
server=$!
sleep 1
container=$(docker run -d --rm -p 55123:80 nginx:alpine)
sleep 2
curl -sI http://127.0.0.1:55123 | grep -i server
docker stop "$container"; kill "$server"
```

| Result                                         | Meaning                                                        |
|------------------------------------------------|----------------------------------------------------------------|
| `Server: SimpleHTTP/…`, and no error of Docker | Your computer has the problem: Python answered, not nginx      |
| Docker says that the port is in use            | It cannot happen to you this way: Docker noticed the other one |

Docker Desktop 4.100.0 and 4.103.0 on macOS have it, see [docker/desktop-feedback#963](https://github.com/docker/desktop-feedback/issues/963). Linux refuses the
second program with "Address already in use". Windows is not tested yet; if you try it, please
[tell us what you see](https://github.com/mibrahim-iti/test-support-lib/issues).

## 2. Your own tests

With a random port this happens rarely, so [`BusyPorts.java`](../load-test/BusyPorts.java) behaves like an IDE with very many open ports. Start it in one
terminal:

```bash
curl -O https://raw.githubusercontent.com/mibrahim-iti/test-support-lib/main/load-test/BusyPorts.java
java BusyPorts.java 2500        # how many ports; stop it with Ctrl+C
```

Then run your tests in another one. Each time a test reaches the wrong program, the first terminal says so:

```
1. A client reached port 63139 instead of a container
```

Tests that now fail or hang can do the same next to an IDE, only much less often. With more ports it happens more often; there are 16384 in the range.

## 3. The same with this library

Leave `BusyPorts` running and start the tests of the consumer projects:

```bash
git clone https://github.com/mibrahim-iti/test-support-lib.git
cd test-support-lib
mvn install -DskipTests
mvn --file consumer-tests/pom.xml verify
```

The first terminal still shows clients that reached the wrong program. The tests pass, because the library says a short hello to each service after the start
and starts a container again when something else answers. For MySQL, WireMock and the AWS emulator the log then shows an error of Testcontainers for the first
start. When a container meets the program three times in a row, its test fails and names the addresses; with 2500 ports that is rare.

## When it happens to you

Take the port from the log or the error message and look who listens there:

| System  | Command                                                                               |
|---------|---------------------------------------------------------------------------------------|
| macOS   | `lsof -nP -iTCP:63139 -sTCP:LISTEN`                                                   |
| Linux   | `sudo ss -ltnp 'sport = :63139'`                                                      |
| Windows | `Get-Process -Id (Get-NetTCPConnection -LocalPort 63139 -State Listen).OwningProcess` |

Docker's own program is called `com.docke` there. Any other name, such as `idea`, is the program that answered your test. Running the test again gives the
container another port.

What the library does about it, and which version covers which container, is in
[the usage guide](usage.md#another-program-has-the-port-of-a-container). The reasons are in
[decision 33](adr/0033-a-container-answers-at-its-own-address.md) and [decision 34](adr/0034-mysql-and-the-http-containers-notice-another-program.md).
