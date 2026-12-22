package com.testing.containers.listeners;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

import com.testing.containers.services.DockerContainersManager;
import com.testing.containers.services.EnabledContainers;
import com.testing.containers.services.KeptApplicationContexts;
import com.testing.containers.services.LibrarySettings;
import com.testing.containers.services.WireMockStubs;

public class SelectiveContainersListener implements TestExecutionListener {
  // The @Nested classes that have ended while the containers of the class around them still run. Their contexts are discarded when those containers stop.
  private static final List<TestContext> endedNestedClasses = new ArrayList<>();

  /**
   * The setting as this test class sees it. Its application context knows {@code application.yml} and the active profiles; without a context, for example
   * when every test of the class is disabled, only the system property and the files of the library are left.
   */
  private static Optional<Boolean> keepContainersSetting(TestContext testContext) {
    if (testContext.hasApplicationContext()) {
      return LibrarySettings.keepContainers(testContext.getApplicationContext().getEnvironment());
    }
    return LibrarySettings.keepContainers();
  }

  @Override
  public void afterTestClass(TestContext testContext) {
    Class<?> testClass = testContext.getTestClass();

    if (EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      // The containers belong to the class around this one and must still run for the nested classes that follow
      endedNestedClasses.add(testContext);
      return;
    }

    List<TestContext> endedClasses = new ArrayList<>(endedNestedClasses);
    endedNestedClasses.clear();
    if (EnabledContainers.isPresent(testClass)) {
      endedClasses.add(testContext);
    }

    // A context holds the addresses of containers that stop here, so it must not be reused from the context cache. Kept containers keep their addresses,
    // and Spring can hand the context to the next test class with the same configuration, until one of those containers is replaced.
    Optional<Boolean> keepContainers = keepContainersSetting(testContext);
    boolean containersAreKept = DockerContainersManager.keepsContainers(keepContainers);
    for (TestContext endedClass : endedClasses) {
      if (containersAreKept) {
        KeptApplicationContexts.remember(endedClass, EnabledContainers.typesOfClassAndEnclosingClasses(endedClass.getTestClass()));
      } else {
        endedClass.markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
      }
    }

    DockerContainersManager.release(keepContainers);
  }

  @Override
  public void afterTestMethod(TestContext testContext) {
    // Containers declared on the class live until afterTestClass; only method-level containers end with their method.
    if (EnabledContainers.isPresent(testContext.getTestMethod())) {
      DockerContainersManager.release(keepContainersSetting(testContext));
    } else {
      WireMockStubs.removeMethodStubs();
    }
  }

  @Override
  public void beforeTestClass(TestContext testContext) {
    Class<?> testClass = testContext.getTestClass();

    if (EnabledContainers.isPresent(testClass) || EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      // A @Nested class can add containers to the ones of the class around it; the ones that run already are left as they are
      DockerContainersManager.init(EnabledContainers.typesOf(testClass), EnabledContainers.asksForFreshContainers(testClass));
      WireMockStubs.apply(testClass);
    }
  }

  @Override
  public void beforeTestMethod(TestContext testContext) {
    if (EnabledContainers.isPresent(testContext.getTestMethod())) {
      Method testMethod = testContext.getTestMethod();
      DockerContainersManager.init(EnabledContainers.typesOf(testMethod), EnabledContainers.asksForFreshContainers(testMethod));
      WireMockStubs.apply(testContext.getTestMethod());
    } else {
      // The containers of the class run already: a method can still declare stubs of its own, which last for that method
      WireMockStubs.applyMethodStubs(testContext.getTestMethod());
    }
  }
}
