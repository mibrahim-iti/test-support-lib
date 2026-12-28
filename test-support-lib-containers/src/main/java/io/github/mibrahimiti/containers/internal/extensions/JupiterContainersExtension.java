package io.github.mibrahimiti.containers.internal.extensions;

import java.lang.reflect.Method;

import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.junit.jupiter.api.extension.TestInstancePreConstructCallback;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.commons.support.HierarchyTraversalMode;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;
import io.github.mibrahimiti.containers.internal.services.EnabledContainers;
import io.github.mibrahimiti.containers.internal.services.LibrarySettings;
import io.github.mibrahimiti.containers.internal.services.WireMockStubManager;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.internal.support.Classpath;

public class JupiterContainersExtension
    implements TestInstancePreConstructCallback, BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {
  private static final String EXTENSION_CONTEXT_REQUIRED = "extensionContext must not be null";
  private static final String LISTENER_IS_MISSING = """
      %s declares @TestExecutionListeners without the listener of this library, so nothing would start its containers. Without a merge mode the \
      declaration replaces every default listener of Spring. Add mergeMode = MergeMode.MERGE_WITH_DEFAULTS, or ContainersTestExecutionListener.class to the \
      listeners.""";
  private static final String SPRING_NEEDS_CONTAINERS_ON_THE_CLASS = """
      %s is a Spring test class and has containers on a test method. Spring builds the application context before a test method runs, so the context \
      would not know those containers. Put the annotation on the class.""";

  // The classes of Spring that the Spring part of this extension needs. They come from spring-test, which a project without Spring does not have
  private static final boolean SPRING_IS_PRESENT =
      Classpath.has("org.springframework.test.context.junit.jupiter.SpringExtension", JupiterContainersExtension.class.getClassLoader());

  /**
   * Whether containers run for the whole class: its own, or the ones of a class around a {@code @Nested} class.
   */
  private static boolean hasClassLevelContainers(Class<?> testClass) {
    return EnabledContainers.isPresent(testClass) || EnabledContainers.isPresentOnEnclosingClass(testClass);
  }

  private static boolean hasMethodLevelContainers(Class<?> testClass) {
    return !AnnotationSupport.findAnnotatedMethods(testClass, EnableTestContainers.class, HierarchyTraversalMode.TOP_DOWN).isEmpty();
  }

  /**
   * A {@code @Nested} class takes the Spring configuration of the class around it, so it is a Spring test when that class is one.
   */
  private static boolean isSpringTest(Class<?> testClass) {
    if (!SPRING_IS_PRESENT) {
      return false;
    }
    return SpringTestClasses.runWithTheSpringExtension(testClass)
        || EnabledContainers.enclosingClassesOfNested(testClass).stream().anyMatch(SpringTestClasses::runWithTheSpringExtension);
  }

  /**
   * On a Spring test class with containers, the listener of the library starts and stops them and takes care of the stubs. On a Spring test class without
   * containers it does nothing.
   */
  private static boolean leavesTheWorkToTheListener(Class<?> testClass) {
    return isSpringTest(testClass) && hasClassLevelContainers(testClass);
  }

  private static void rejectUnusableAnnotations(Class<?> testClass) {
    // Composed annotations such as @EnablePostgres and inherited methods count as well, because the Spring listener also starts containers for them
    if (hasClassLevelContainers(testClass) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(
          "@EnableTestContainers must be applied either on the class or methods, but not both in class: " + testClass.getName()
      );
    }

    if (leavesTheWorkToTheListener(testClass) && !SpringTestClasses.haveTheListener(testClass)) {
      throw new IllegalStateException(LISTENER_IS_MISSING.formatted(testClass.getName()));
    }
  }

  /**
   * Whether this extension keeps containers running for the whole class. On a Spring test class the listener does that.
   */
  private static boolean runsClassLevelContainers(Class<?> testClass) {
    return hasClassLevelContainers(testClass) && !isSpringTest(testClass);
  }

  @Override
  public void afterAll(ExtensionContext extensionContext) {
    Assert.notNull(extensionContext, EXTENSION_CONTEXT_REQUIRED);

    Class<?> testClass = extensionContext.getRequiredTestClass();
    // A @Nested class leaves the containers to the class around it: they must still run for the nested classes that follow
    if (runsClassLevelContainers(testClass) && !EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      DockerContainersManager.endUse(LibrarySettings.keepContainers());
    }
  }

  @Override
  public void afterEach(ExtensionContext extensionContext) {
    Assert.notNull(extensionContext, EXTENSION_CONTEXT_REQUIRED);

    Class<?> testClass = extensionContext.getRequiredTestClass();
    // Only containers started for this method end here; class-level containers (plain JUnit or Spring) outlive single tests.
    if (!runsClassLevelContainers(testClass) && EnabledContainers.isPresent(extensionContext.getRequiredTestMethod())) {
      DockerContainersManager.endUse(LibrarySettings.keepContainers());
    } else if (!leavesTheWorkToTheListener(testClass)) {
      WireMockStubManager.removeMethodStubs();
    }
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Assert.notNull(extensionContext, EXTENSION_CONTEXT_REQUIRED);

    Class<?> testClass = extensionContext.getRequiredTestClass();
    rejectUnusableAnnotations(testClass);

    if (runsClassLevelContainers(testClass)) {
      // A @Nested class can add containers to the ones of the class around it; the ones that run already are left as they are
      DockerContainersManager.init(testClass);
      WireMockStubManager.apply(testClass);
    } else if (!hasClassLevelContainers(testClass)) {
      // No container runs for the whole class, so a @WireMockStub on the class has nothing to stub; this reports it
      WireMockStubManager.apply(testClass);
    }
  }

  @Override
  public void beforeEach(ExtensionContext extensionContext) {
    Assert.notNull(extensionContext, EXTENSION_CONTEXT_REQUIRED);

    Class<?> testClass = extensionContext.getRequiredTestClass();

    if (isSpringTest(testClass) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(SPRING_NEEDS_CONTAINERS_ON_THE_CLASS.formatted(testClass.getName()));
    }

    Method testMethod = extensionContext.getRequiredTestMethod();

    if (!runsClassLevelContainers(testClass) && EnabledContainers.isPresent(testMethod)) {
      DockerContainersManager.init(testMethod);
      WireMockStubManager.apply(testMethod);
    } else if (!leavesTheWorkToTheListener(testClass)) {
      // The containers of the class run already: a method can still declare stubs of its own, which last for that method. Without a WireMock container
      // this reports a @WireMockStub that has nothing to stub
      WireMockStubManager.applyMethodStubs(testMethod);
    }
  }

  /**
   * With one test instance per class, JUnit creates the instance and Spring builds the application context before anything else runs for the class. The
   * containers are prepared here, before both: otherwise the context would be built with a kept container that {@code @FreshContainers} is about to replace,
   * and without the stubs of the class. The listener finds the containers in use afterwards and leaves them as they are.
   */
  @Override
  public void preConstructTestInstance(TestInstanceFactoryContext factoryContext, ExtensionContext extensionContext) {
    Assert.notNull(factoryContext, "factoryContext must not be null");
    Assert.notNull(extensionContext, EXTENSION_CONTEXT_REQUIRED);

    Class<?> testClass = factoryContext.getTestClass();
    boolean oneInstancePerClass = extensionContext.getTestInstanceLifecycle().filter(TestInstance.Lifecycle.PER_CLASS::equals).isPresent();

    if (oneInstancePerClass && leavesTheWorkToTheListener(testClass)) {
      rejectUnusableAnnotations(testClass);
      DockerContainersManager.init(testClass);
      WireMockStubManager.apply(testClass);
    }
  }
}
