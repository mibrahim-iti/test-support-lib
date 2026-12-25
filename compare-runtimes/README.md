# Comparing container runtimes

Is Kiri faster than Docker Desktop? Does OrbStack need less memory? The script in this folder answers that for your own computer. It runs the integration tests
of this repository on two runtimes, in turns, and writes a table that you can share.

## What you need

- Java 17 or newer, Maven, and `perl`, which a Mac and most Linux systems have
- Two container runtimes that both run and both have a [Docker context](https://docs.docker.com/engine/manage-resources/contexts/). `docker context ls` shows
  them
- Some time in which you do not need the computer, and a laptop that is plugged in

## In three steps

```bash
git clone https://github.com/mibrahim-iti/test-support-lib.git
cd test-support-lib

compare-runtimes/compare.sh check                    # 1. is anything in the way?
compare-runtimes/compare.sh speed                    # 2. how long do the tests take?
compare-runtimes/compare.sh memory                   # 3. how much memory do both need? Only on a Mac with Docker Desktop and Kiri
```

Without names it compares `desktop-linux`, which is Docker Desktop, with `kiri`. For two others, name their contexts:

```bash
compare-runtimes/compare.sh speed orbstack colima
```

On a Mac, write `caffeinate -i` in front, so that it does not fall asleep:

```bash
caffeinate -i compare-runtimes/compare.sh speed
```

The tests take about a minute per run on a fast laptop. `speed` runs them twelve times, and `memory` eight times with a wait of six minutes after most of them.
`--rounds` and `--wait` change that.

## What keeps the comparison fair

| What can go wrong                                      | What the script does                                                          |
|--------------------------------------------------------|-------------------------------------------------------------------------------|
| Another container runs on one side, such as a database | It stops before it starts, and names the command that stops the container     |
| A test run that was stopped halfway left containers    | It waits until Testcontainers has removed them                                |
| Such a container comes back when its runtime restarts  | It looks again after the restart, and says how to switch that off for a while |
| Images have to be downloaded                           | One run on each does not count                                                |
| The computer gets warm and slower                      | The two take turns, and who begins changes every round                        |
| Testcontainers quietly uses another Docker             | It reads in the log which one was used, and stops when it is the wrong one    |
| A test fails or hangs                                  | The run does not count, and the test is named                                 |
| A runtime still holds memory from earlier work         | `memory` restarts both. It asks first, unless you say `--yes`                 |
| A runtime gives memory back only after some minutes    | It waits six minutes. The default of Docker Desktop is five                   |
| The virtual machine of another program is counted      | It looks which disk a virtual machine has open                                |

It never stops a container of yours, and it deletes nothing. Every measurement gets a folder of its own under `target/compare-runtimes`.

## What it cannot do for you

- **Limits.** Runtimes come with different numbers of processors and amounts of memory. The result names them. For a comparison under the same conditions, set
  them to the same values first.
- **Kubernetes.** A cluster inside a runtime takes memory, and its containers do not show up. Switch it off.
- **Other programs.** A big build or a video call next to it changes the result.
- **Other work than ours.** These tests start many small containers. A runtime can be better at that and worse at something else, such as reading files from
  your disk.

## Sharing the result

`result.md` in the folder of the measurement is ready to paste. It holds your processor, the versions, the limits and the table, but no names of files or
people. We would like to see it in the [discussions](https://github.com/mibrahim-iti/test-support-lib/discussions), also when it says the opposite of ours.
