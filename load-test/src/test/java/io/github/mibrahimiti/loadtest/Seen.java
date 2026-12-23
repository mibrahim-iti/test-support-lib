package io.github.mibrahimiti.loadtest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.context.ApplicationContext;
import org.testcontainers.containers.GenericContainer;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * What the scenarios have seen so far in this JVM: which containers and which application contexts. A scenario checks its own containers against it, and the
 * check of the final state writes the totals.
 */
public final class Seen {
  private static final Set<String> allContainerIds = new HashSet<>();
  private static final Set<ApplicationContext> contexts = Collections.newSetFromMap(new IdentityHashMap<>());
  private static final Map<String, String> idsByOwner = new HashMap<>();
  // The newest container per kind. One emulator serves every AWS service, so all of them share a kind
  private static final Map<String, String> lastIdByKind = new HashMap<>();
  private static int peakRunning;
  // The scenario that was the first to see a container
  private static final Map<String, String> scenarioByContainerId = new HashMap<>();
  private static final Set<String> scenarios = new HashSet<>();

  private Seen() {
  }

  /**
   * Checks the containers of a scenario against what ran before.
   *
   * @param owner the scenario, or the part of it, that asked for the containers; the same owner must see the same containers every time
   * @param fresh whether the owner asked for fresh containers: then no earlier scenario may have seen them
   */
  public static void check(String owner, Set<ContainerType> types, boolean fresh) {
    boolean kept = keepsContainers();
    String scenario = owner.split("[#/]")[0];
    scenarios.add(scenario);

    for (Map.Entry<String, ContainerType> kind : kindsOf(types).entrySet()) {
      String id = ContainerRegistry.get(kind.getValue()).getContainerId();
      String first = idsByOwner.putIfAbsent(owner + "/" + kind.getKey(), id);
      if (first != null) {
        assertEquals(first, id, "%s got another %s container while it ran".formatted(owner, kind.getKey()));
        continue;
      }

      if (fresh) {
        assertFalse(allContainerIds.contains(id), "%s asked for a fresh %s container and got one that was used before".formatted(owner, kind.getKey()));
      } else if (kept && lastIdByKind.containsKey(kind.getKey())) {
        String replaced = "The kept %s container was replaced although %s did not ask for that".formatted(kind.getKey(), owner);
        assertEquals(lastIdByKind.get(kind.getKey()), id, replaced);
      }
      String firstScenario = scenarioByContainerId.putIfAbsent(id, scenario);
      if (!kept && firstScenario != null) {
        assertEquals(firstScenario, scenario, "Nothing keeps containers, and %s got the %s container of another scenario".formatted(owner, kind.getKey()));
      }
      allContainerIds.add(id);
      lastIdByKind.put(kind.getKey(), id);
    }
  }

  public static void context(ApplicationContext context) {
    contexts.add(context);
  }

  /**
   * Whether the run was started to keep containers. It comes from a property of its own, {@code expect.kept}, and not from the setting of the library: a
   * setting that does not arrive must fail the checks and not turn them into the checks of the other mode.
   */
  static boolean keepsContainers() {
    return Boolean.getBoolean("expect.kept");
  }

  /**
   * The containers that run at this moment, whether a scenario uses them or not.
   */
  static int runningContainers() {
    Set<GenericContainer<?>> running = Collections.newSetFromMap(new IdentityHashMap<>());
    for (ContainerType type : ContainerType.values()) {
      RunningContainers.findRunning(type).ifPresent(running::add);
    }
    return running.size();
  }

  static boolean sawContainers() {
    return !allContainerIds.isEmpty();
  }

  static void sample() {
    peakRunning = Math.max(peakRunning, runningContainers());
  }

  static void writeSummary() {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("run expects kept containers", keepsContainers());
    summary.put("seed", Long.getLong("load.seed", 1L));
    summary.put("scenarios that used containers", scenarios.size());
    summary.put("containers started", allContainerIds.size());
    summary.put("most containers running at once", peakRunning);
    summary.put("application contexts built", contexts.size());
    summary.put("containers running at the end", runningContainers());

    List<String> lines = summary.entrySet().stream().map(entry -> entry.getKey() + ": " + entry.getValue()).toList();
    try {
      Files.createDirectories(Path.of("target"));
      Files.write(Path.of("target", "load-test-summary.txt"), lines);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static Map<String, ContainerType> kindsOf(Set<ContainerType> types) {
    Map<String, ContainerType> kinds = new LinkedHashMap<>();
    for (ContainerType type : types) {
      kinds.putIfAbsent(type.isAwsService() ? "aws" : type.getName(), type);
    }
    return kinds;
  }
}
