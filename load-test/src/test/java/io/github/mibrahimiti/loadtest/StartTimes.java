package io.github.mibrahimiti.loadtest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;

/**
 * Measures how long the library takes to start and to stop each container, and several of them together. Its name does not end in "Test", so the load test
 * leaves it out. The workflow "Start times" runs it with the library of main and with the one of a pull request, on the same machine. From the root:
 *
 * <pre>mvn --file load-test/pom.xml test -Dtest=StartTimes</pre>
 */
class StartTimes {
  private static final int ROUNDS = 7;

  private static long median(List<Long> times) {
    return times.stream().sorted().skip(times.size() / 2).findFirst().orElseThrow();
  }

  private static long millisecondsOf(Runnable action) {
    long started = System.nanoTime();
    action.run();
    return (System.nanoTime() - started) / 1_000_000;
  }

  private static Map<String, Set<ContainerType>> scenarios() {
    Map<String, Set<ContainerType>> scenarios = new LinkedHashMap<>();
    for (ContainerType type : EnumSet.of(ContainerType.ARTEMIS, ContainerType.KAFKA, ContainerType.MARIADB, ContainerType.MYSQL, ContainerType.POSTGRES,
        ContainerType.REDIS, ContainerType.SQS, ContainerType.VALKEY, ContainerType.WIREMOCK)) {
      scenarios.put(type.name(), EnumSet.of(type));
    }
    scenarios.put("POSTGRES, REDIS, SQS and WIREMOCK", EnumSet.of(ContainerType.POSTGRES, ContainerType.REDIS, ContainerType.SQS, ContainerType.WIREMOCK));
    return scenarios;
  }

  @Test
  void measure() throws IOException {
    // The first container of a JVM waits for the setup of Testcontainers
    DockerContainersManager.init(EnumSet.of(ContainerType.VALKEY));
    DockerContainersManager.endUse(KeepContainers.NO);

    List<String> lines = new ArrayList<>();
    for (Map.Entry<String, Set<ContainerType>> scenario : scenarios().entrySet()) {
      List<Long> starts = new ArrayList<>();
      List<Long> stops = new ArrayList<>();
      for (int round = 0; round < ROUNDS; round++) {
        starts.add(millisecondsOf(() -> DockerContainersManager.init(scenario.getValue())));
        stops.add(millisecondsOf(() -> DockerContainersManager.endUse(KeepContainers.NO)));
      }
      lines.add("%s|%d|%d".formatted(scenario.getKey(), median(starts), median(stops)));
    }
    Files.createDirectories(Path.of("target"));
    Files.write(Path.of("target", "start-times.txt"), lines);
  }
}
