package com.testing.containers.extensions;

import java.lang.reflect.Method;
import java.util.Arrays;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.extension.AfterAllCallback;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeAllCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.platform.commons.support.AnnotationSupport;
import org.junit.platform.commons.support.HierarchyTraversalMode;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import com.testing.containers.annotations.EnableTestContainers;
import com.testing.containers.services.DockerContainersManager;
import com.testing.containers.services.EnabledContainers;
import com.testing.containers.services.LibrarySettings;
import com.testing.containers.services.WireMockStubs;

public class JupiterContainersExtension implements BeforeAllCallback, AfterAllCallback, BeforeEachCallback, AfterEachCallback {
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
   * On a Spring test class with containers, the listener of the library starts and stops them and takes care of the stubs. A Spring test class without
   * containers has no such listener.
   */
  private static boolean leavesTheWorkToTheListener(Class<?> testClass) {
    return isSpringTest(testClass) && hasClassLevelContainers(testClass);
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
      DockerContainersManager.release(LibrarySettings.keepContainers());
    }
  }

  @Override
  public void afterEach(@NonNull ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();
    // Only containers started for this method end here; class-level containers (plain JUnit or Spring) outlive single tests.
    if (!runsClassLevelContainers(testClass) && EnabledContainers.isPresent(extensionContext.getRequiredTestMethod())) {
      DockerContainersManager.release(LibrarySettings.keepContainers());
    } else if (!leavesTheWorkToTheListener(testClass)) {
      WireMockStubs.removeMethodStubs();
    }
  }

  @Override
  public void beforeAll(ExtensionContext extensionContext) {
    Class<?> testClass = extensionContext.getRequiredTestClass();

    // Composed annotations such as @EnablePostgresOnlyTest and inherited methods count as well, because the Spring listener also starts containers for them
    if (hasClassLevelContainers(testClass) && hasMethodLevelContainers(testClass)) {
      throw new IllegalStateException(
          "@EnableTestContainers must be applied either on the class or methods, but not both in class: " + testClass.getName()
      );
    }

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
}
