package com.testing.containers.internal.extensions;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.TestInstanceFactoryContext;
import org.junit.jupiter.api.extension.TestInstancePreConstructCallback;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.commons.support.HierarchyTraversalMode;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.test.context.TestContextAnnotationUtils;
import org.springframework.test.context.TestContextAnnotationUtils.AnnotationDescriptor;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.internal.services.DockerContainersManager;
import com.testing.containers.internal.services.EnabledContainers;
import com.testing.containers.internal.services.LibrarySettings;
import com.testing.containers.internal.services.WireMockStubs;
import com.testing.containers.listeners.SelectiveContainersListener;

public class JupiterContainersExtension
    implements TestInstancePreConstructCallback, BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {
  private static final String LISTENER_IS_MISSING = """
      %s declares @TestExecutionListeners without the listener of this library, so nothing would start its containers. Spring takes the declaration on \
      the class and does not see the one that the enabling annotation brings. Add SelectiveContainersListener.class to the listeners of the class.""";
  private static final String SPRING_NEEDS_CONTAINERS_ON_THE_CLASS = """
      %s is a Spring test class and has containers on a test method. Spring builds the application context before a test method runs, so the context \
      would not know those containers. Put the annotation on the class.""";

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
    for (Class<?> current = testClass; current != null; current = current.isAnnotationPresent(Nested.class) ? current.getEnclosingClass() : null) {
      if (runsWithTheSpringExtension(current)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Whether Spring runs the listener of the library for the test class. Spring takes one declaration of {@code @TestExecutionListeners} per class, the one
   * on the class itself before one that an annotation brings, and goes on to the superclass or the enclosing class when that declaration inherits.
   */
  private static boolean isListenerRegistered(Class<?> testClass) {
    AnnotationDescriptor<TestExecutionListeners> declaration = TestContextAnnotationUtils.findAnnotationDescriptor(testClass, TestExecutionListeners.class);
    while (declaration != null) {
      TestExecutionListeners testExecutionListeners = declaration.getAnnotation();
      if (Arrays.asList(testExecutionListeners.listeners()).contains(SelectiveContainersListener.class)) {
        return true;
      }
      declaration = testExecutionListeners.inheritListeners() ? declaration.next() : null;
    }
    return false;
  }

  /**
   * On a Spring test class with containers, the listener of the library starts and stops them and takes care of the stubs. A Spring test class without
   * containers has no such listener.
   */
  private static boolean leavesTheWorkToTheListener(Class<?> testClass) {
    return isSpringTest(testClass) && hasClassLevelContainers(testClass);
  }

  private static void rejectUnusableAnnotations(Class<?> testClass) {
    // Composed annotations such as @EnablePostgresOnlyTest and inherited methods count as well, because the Spring listener also starts containers for them
    if (hasClassLevelContainers(testClass) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(
          "@EnableTestContainers must be applied either on the class or methods, but not both in class: " + testClass.getName()
      );
    }

    if (leavesTheWorkToTheListener(testClass) && !isListenerRegistered(testClass)) {
      throw new IllegalStateException(LISTENER_IS_MISSING.formatted(testClass.getName()));
    }
  }

  /**
   * Whether this extension keeps containers running for the whole class. On a Spring test class the listener does that.
   */
  private static boolean runsClassLevelContainers(Class<?> testClass) {
    return hasClassLevelContainers(testClass) && !isSpringTest(testClass);
  }

  /**
   * Spring runs a test class through its JUnit extension, and every annotation that makes a class a Spring test carries it: {@code @SpringBootTest}, the
   * slices such as {@code @DataJpaTest} and {@code @WebMvcTest}, {@code @SpringJUnitConfig}, and annotations composed of them. Looking for the extension
   * finds them all, also on a superclass.
   */
  private static boolean runsWithTheSpringExtension(Class<?> testClass) {
    return MergedAnnotations.from(testClass, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY)
        .stream(ExtendWith.class)
        .anyMatch(extendWith -> Arrays.asList(extendWith.getClassArray(MergedAnnotation.VALUE)).contains(SpringExtension.class));
  }

  @Override
  public void afterAll(@NonNull ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    // A @Nested class leaves the containers to the class around it: they must still run for the nested classes that follow
    if (runsClassLevelContainers(testClass) && !EnabledContainers.isPresentOnEnclosingClass(testClass)) {
      DockerContainersManager.endUse(LibrarySettings.keepContainers());
    }
  }

  @Override
  public void afterEach(@NonNull ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    // Only containers started for this method end here; class-level containers (plain JUnit or Spring) outlive single tests.
    if (!runsClassLevelContainers(testClass) && EnabledContainers.isPresent(extensionContext.getRequiredTestMethod())) {
      DockerContainersManager.endUse(LibrarySettings.keepContainers());
    } else if (!leavesTheWorkToTheListener(testClass)) {
      WireMockStubs.removeMethodStubs();
    }
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    rejectUnusableAnnotations(testClass);

    if (runsClassLevelContainers(testClass)) {
      // A @Nested class can add containers to the ones of the class around it; the ones that run already are left as they are
      DockerContainersManager.init(EnabledContainers.typesOf(testClass), EnabledContainers.asksForFreshContainers(testClass));
      WireMockStubs.apply(testClass);
    } else if (!hasClassLevelContainers(testClass)) {
      // No container runs for the whole class, so a @WireMockConfig on the class has nothing to stub; this reports it
      WireMockStubs.apply(testClass);
    }
  }

  @Override
  public void beforeEach(@NonNull ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();

    if (isSpringTest(testClass) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(SPRING_NEEDS_CONTAINERS_ON_THE_CLASS.formatted(testClass.getName()));
    }

    Method testMethod = extensionContext.getRequiredTestMethod();

    if (!runsClassLevelContainers(testClass) && EnabledContainers.isPresent(testMethod)) {
      DockerContainersManager.init(EnabledContainers.typesOf(testMethod), EnabledContainers.asksForFreshContainers(testMethod));
      WireMockStubs.apply(testMethod);
    } else if (!leavesTheWorkToTheListener(testClass)) {
      // The containers of the class run already: a method can still declare stubs of its own, which last for that method. Without a WireMock container
      // this reports a @WireMockConfig that has nothing to stub
      WireMockStubs.applyMethodStubs(testMethod);
    }
  }

  /**
   * With one test instance per class, JUnit creates the instance and Spring builds the application context before anything else runs for the class. The
   * containers are prepared here, before both: otherwise the context would be built with a kept container that {@code @FreshContainers} is about to replace,
   * and without the stubs of the class. The listener finds the containers in use afterwards and leaves them as they are.
   */
  @Override
  public void preConstructTestInstance(TestInstanceFactoryContext factoryContext, ExtensionContext extensionContext) {
    Class<?> testClass = factoryContext.getTestClass();
    boolean oneInstancePerClass = extensionContext.getTestInstanceLifecycle().filter(TestInstance.Lifecycle.PER_CLASS::equals).isPresent();

    if (oneInstancePerClass && leavesTheWorkToTheListener(testClass)) {
      rejectUnusableAnnotations(testClass);
      DockerContainersManager.init(EnabledContainers.typesOf(testClass), EnabledContainers.asksForFreshContainers(testClass));
      WireMockStubs.apply(testClass);
    }
  }
}
