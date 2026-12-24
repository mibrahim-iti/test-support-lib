package io.github.mibrahimiti.containers.internal.services;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestContextAnnotationUtils;
import org.springframework.test.context.TestContextAnnotationUtils.AnnotationDescriptor;

/**
 * Reads {@link ActiveProfiles}. It is a class of its own because it needs spring-test: a project without Spring does not have that, so nothing may load this
 * class there.
 */
final class ActiveProfilesAnnotations {
  private ActiveProfilesAnnotations() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The profiles of the class. The ones of its superclasses and enclosing classes come first, unless it does not inherit them, as in Spring.
   */
  static List<String> of(Class<?> testClass) {
    List<String> profiles = new ArrayList<>();
    AnnotationDescriptor<ActiveProfiles> declaration = TestContextAnnotationUtils.findAnnotationDescriptor(testClass, ActiveProfiles.class);
    while (declaration != null) {
      ActiveProfiles activeProfiles = declaration.getAnnotation();
      profiles.addAll(0, Arrays.asList(activeProfiles.profiles()));
      declaration = activeProfiles.inheritProfiles() ? declaration.next() : null;
    }
    return profiles;
  }
}
