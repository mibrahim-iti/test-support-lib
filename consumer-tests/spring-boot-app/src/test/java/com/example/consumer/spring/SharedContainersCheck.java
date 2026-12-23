package com.example.consumer.spring;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;

import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

/**
 * Two test classes extend this one, so they ask for the same container and have the same configuration. With {@code test-support-lib.keep-containers} they
 * share the container and the application context; without it each class gets its own. The setting can come from a system property or from the
 * configuration of the application, for example the profile {@code kept}.
 * <p>
 * What the run expects comes from the system property {@code expect.kept} and not from the setting of the library, so a setting that does not arrive fails
 * the test. A run that keeps containers passes both, for example {@code -Dspring.profiles.active=kept -Dexpect.kept=true}.
 */
@SpringBootTest
@EnablePostgresOnlyTest
abstract class SharedContainersCheck {
  // What the classes that ran so far have seen. They run in one JVM, in an order that is not fixed.
  private static final List<String> containerIds = new ArrayList<>();
  private static final List<ApplicationContext> contexts = new ArrayList<>();

  @Autowired
  private ApplicationContext context;

  @Test
  void shouldShareContainerAndContextWithTheOtherClassOnlyWhenContainersAreKept() {
    containerIds.add(ContainerRegistry.getPostgres().getContainerId());
    contexts.add(context);
    if (contexts.size() < 2) {
      // The class that runs first has nothing to compare with
      return;
    }

    boolean kept = Boolean.getBoolean("expect.kept");
    assertEquals(kept, containerIds.get(0).equals(containerIds.get(1)), "same container");
    assertEquals(kept, contexts.get(0) == contexts.get(1), "same application context");
  }
}
