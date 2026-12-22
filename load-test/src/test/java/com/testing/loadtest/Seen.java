package com.testing.loadtest;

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

import com.testing.containers.enums.ContainerType;
import com.testing.containers.registry.ContainerRegistry;
import com.testing.containers.services.LibrarySettings;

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
    scenarios.add(owner.split("[#/]")[0]);

    for (Map.Entry<String, ContainerType> kind : kindsOf(types).entrySet()) {
      String id = ContainerRegistry.get(kind.getValue()).getContainerId();
      String first = idsByOwner.putIfAbsent(owner + "/" + kind.getKey(), id);
      if (first != null) {
        assertEquals(first, id, owner + " got another " + kind.getKey() + " container while it ran");
        continue;
      }

      if (fresh) {
        assertFalse(allContainerIds.contains(id), owner + " asked for a fresh " + kind.getKey() + " container and got one that was used before");
      } else if (kept && lastIdByKind.containsKey(kind.getKey())) {
        assertEquals(lastIdByKind.get(kind.getKey()), id, "The kept " + kind.getKey() + " container was replaced although " + owner + " did not ask for that");
      }
      allContainerIds.add(id);
      lastIdByKind.put(kind.getKey(), id);
    }
  }

  public static void context(ApplicationContext context) {
    contexts.add(context);
  }

  static boolean keepsContainers() {
    return LibrarySettings.keepContainers().orElse(false);
  }

  /**
   * The containers that run at this moment, whether a scenario uses them or not.
   */
  static int runningContainers() {
    Set<GenericContainer<?>> running = Collections.newSetFromMap(new IdentityHashMap<>());
    for (ContainerType type : ContainerType.values()) {
      ContainerRegistry.findRunning(type).ifPresent(running::add);
    }
    return running.size();
  }

  static void sample() {
    peakRunning = Math.max(peakRunning, runningContainers());
  }

  static void writeSummary() {
    Map<String, Object> summary = new LinkedHashMap<>();
    summary.put("containers kept", keepsContainers());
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
