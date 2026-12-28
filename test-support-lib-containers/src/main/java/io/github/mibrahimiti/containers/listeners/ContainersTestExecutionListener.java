package io.github.mibrahimiti.containers.listeners;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.TestExecutionListener;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.EnabledContainers;
import io.github.mibrahimiti.containers.internal.services.KeepContainers;
import io.github.mibrahimiti.containers.internal.services.KeptApplicationContexts;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.internal.services.WireMockStubManager;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * Starts and stops the containers of a Spring test class. Spring runs it for every Spring test class by default; a class with {@code @TestExecutionListeners}
 * of its own that does not merge with the defaults has to name it.
 */
public class ContainersTestExecutionListener implements TestExecutionListener {
  private static final String TEST_CONTEXT_REQUIRED = "testContext must not be null";
  // The @Nested classes that have ended while the containers of the class around them still run. Their contexts are discarded when those containers stop.
  private static final List<TestContext> endedNestedClasses = new ArrayList<>();

  /**
   * Whether containers run for the class: its own, or the ones of a class around a {@code @Nested} class. Spring calls this listener for every Spring test
   * class, also for one that has nothing to do with the library, and must notice nothing then.
   */
  private static boolean hasContainers(TestContext testContext) {
    Class<?> testClass = testContext.getTestClass();
    return EnabledContainers.isPresent(testClass) || EnabledContainers.isPresentOnEnclosingClass(testClass);
  }

  /**
   * The setting as this test class sees it. Its application context knows {@code application.yml} and the active profiles; without a context, for example
   * when every test of the class is disabled, only the system property and the files of the library are left.
   *
   * @param unreadable receives the failure when the setting has a value that is neither true nor false. The class then counts as one without a setting, so
   *                   that the use of its containers can end before the failure is reported
   */
  private static KeepContainers keepContainersSetting(TestContext testContext, List<IllegalStateException> unreadable) {
    try {
      if (testContext.hasApplicationContext()) {
        return LibrarySettings.keepContainers(testContext.getApplicationContext().getEnvironment());
      }
      return LibrarySettings.keepContainers();
    } catch (IllegalStateException failure) {
      unreadable.add(failure);
      return KeepContainers.NOT_SET;
    }
  }

  private static void report(List<IllegalStateException> unreadable) {
    if (!unreadable.isEmpty()) {
      throw unreadable.get(0);
    }
  }

  @Override
  public void afterTestClass(TestContext testContext) {
    Assert.notNull(testContext, TEST_CONTEXT_REQUIRED);

    if (!hasContainers(testContext)) {
      return;
    }

    Class<?> testClass = testContext.getTestClass();
    if (EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      // The containers belong to the class around this one and must still run for the nested classes that follow
      endedNestedClasses.add(testContext);
      return;
    }

    List<TestContext> endedClasses = new ArrayList<>(endedNestedClasses);
    endedNestedClasses.clear();
    endedClasses.add(testContext);

    // A context holds the addresses of containers that stop here, so it must not be reused from the context cache. Kept containers keep their addresses,
    // and Spring can hand the context to the next test class with the same configuration, until one of those containers is replaced.
    List<IllegalStateException> unreadable = new ArrayList<>();
    KeepContainers keepContainers = keepContainersSetting(testContext, unreadable);
    boolean containersAreKept = DockerContainersManager.keepsContainers(keepContainers);
    // Every container that ran for the class or one of its nested classes: a context of any of them may have read its address
    Set<ContainerType> containerTypes = RunningContainers.enabledTypes();
    for (TestContext endedClass : endedClasses) {
      if (containersAreKept) {
        KeptApplicationContexts.remember(endedClass, containerTypes);
      } else {
        endedClass.markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);
      }
    }

    DockerContainersManager.endUse(keepContainers);
    report(unreadable);
  }

  @Override
  public void afterTestMethod(TestContext testContext) {
    Assert.notNull(testContext, TEST_CONTEXT_REQUIRED);

    // Only the stubs of the method end here. The containers belong to the class and live until afterTestClass
    if (hasContainers(testContext)) {
      WireMockStubManager.removeMethodStubs();
    }
  }

  @Override
  public void beforeTestClass(TestContext testContext) {
    Assert.notNull(testContext, TEST_CONTEXT_REQUIRED);

    if (hasContainers(testContext)) {
      Class<?> testClass = testContext.getTestClass();
      // A @Nested class can add containers to the ones of the class around it; the ones that run already are left as they are
      DockerContainersManager.init(testClass);
      WireMockStubManager.apply(testClass);
    }
  }

  @Override
  public void beforeTestMethod(TestContext testContext) {
    Assert.notNull(testContext, TEST_CONTEXT_REQUIRED);

    // The containers of the class run already: a method can still declare stubs of its own, which last for that method
    if (hasContainers(testContext)) {
      WireMockStubManager.applyMethodStubs(testContext.getTestMethod());
    }
  }
}
