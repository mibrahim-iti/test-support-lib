package io.github.mibrahimiti.containers.internal.registry;

import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Sets system properties for the running containers and remembers what was there before, so the properties can be put back when the containers stop. Without
 * that, a later test class would still see the addresses of containers that no longer run.
 */
public final class SystemPropertyRegistry {
  private static final ConcurrentMap<String, Optional<String>> previousValues = new ConcurrentHashMap<>();

  private SystemPropertyRegistry() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Puts every property back to the value it had before it was first set here, and removes the ones that did not exist.
   */
  public static void restore() {
    restoreExcept(Set.of());
  }

  /**
   * The same as {@link #restore()} for every property but the given ones. These stay as they are until a later call puts them back as well.
   */
  public static void restoreExcept(Set<String> namesToKeep) {
    Assert.notNull(namesToKeep, "namesToKeep must not be null");

    previousValues.forEach((name, previousValue) -> {
      if (namesToKeep.contains(name)) {
        return;
      }
      if (previousValue.isPresent()) {
        System.setProperty(name, previousValue.get());
      } else {
        System.clearProperty(name);
      }
      previousValues.remove(name);
    });
  }

  public static void set(Map<String, String> properties) {
    Assert.notNull(properties, "properties must not be null");

    properties.forEach((name, value) -> {
      // Only the value from before the first change is the one to go back to
      previousValues.computeIfAbsent(name, key -> Optional.ofNullable(System.getProperty(key)));
      System.setProperty(name, value);
    });
  }
}
