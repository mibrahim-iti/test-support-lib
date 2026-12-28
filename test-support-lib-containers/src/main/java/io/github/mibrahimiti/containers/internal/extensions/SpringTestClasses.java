package io.github.mibrahimiti.containers.internal.extensions;

import java.util.Arrays;

import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.core.annotation.MergedAnnotation;
import org.springframework.core.annotation.MergedAnnotations;
import org.springframework.test.context.TestContextAnnotationUtils;
import org.springframework.test.context.TestContextAnnotationUtils.AnnotationDescriptor;
import org.springframework.test.context.TestExecutionListeners;
import org.springframework.test.context.junit.jupiter.SpringExtension;

import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.listeners.ContainersTestExecutionListener;

/**
 * What the JUnit extension has to know about Spring test classes. It is a class of its own because it needs spring-test: a project without Spring does not
 * have that, so nothing may load this class there.
 */
final class SpringTestClasses {
  private SpringTestClasses() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Whether Spring runs the listener of the library for the test class. It is a default listener, so a class without {@code @TestExecutionListeners} has it.
   * A declaration replaces the defaults, unless the last one that counts merges with them: the one on the class, or when it inherits, the one furthest up
   * the superclasses and enclosing classes. This follows what Spring does in {@code AbstractTestContextBootstrapper}.
   */
  static boolean haveTheListener(Class<?> testClass) {
    Assert.notNull(testClass, "testClass must not be null");

    AnnotationDescriptor<TestExecutionListeners> declaration = TestContextAnnotationUtils.findAnnotationDescriptor(testClass, TestExecutionListeners.class);
    if (declaration == null) {
      return true;
    }

    while (true) {
      TestExecutionListeners testExecutionListeners = declaration.getAnnotation();
      if (Arrays.asList(testExecutionListeners.listeners()).contains(ContainersTestExecutionListener.class)) {
        return true;
      }

      AnnotationDescriptor<TestExecutionListeners> next = testExecutionListeners.inheritListeners() ? declaration.next() : null;
      if (next == null) {
        return testExecutionListeners.mergeMode() == TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS;
      }
      declaration = next;
    }
  }

  /**
   * Spring runs a test class through its JUnit extension, and every annotation that makes a class a Spring test carries it: {@code @SpringBootTest}, the
   * slices such as {@code @DataJpaTest} and {@code @WebMvcTest}, {@code @SpringJUnitConfig}, and annotations composed of them. Looking for the extension
   * finds them all, also on a superclass.
   */
  static boolean runWithTheSpringExtension(Class<?> testClass) {
    Assert.notNull(testClass, "testClass must not be null");

    return MergedAnnotations.from(testClass, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY)
        .stream(ExtendWith.class)
        .anyMatch(extendWith -> Arrays.asList(extendWith.getClassArray(MergedAnnotation.VALUE)).contains(SpringExtension.class));
  }
}
