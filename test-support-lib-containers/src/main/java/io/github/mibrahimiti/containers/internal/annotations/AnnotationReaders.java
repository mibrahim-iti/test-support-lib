package io.github.mibrahimiti.containers.internal.annotations;

import io.github.mibrahimiti.containers.internal.support.Classpath;

/**
 * Chooses who reads the annotations. With {@code spring-core} in the project Spring does, so {@code @AliasFor} works. A project without it does not get it
 * from the library, and the library reads them itself.
 */
public final class AnnotationReaders {
  private static final AnnotationReader READER = of(AnnotationReaders.class.getClassLoader());

  private AnnotationReaders() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * The reader for the classpath of this project.
   */
  public static AnnotationReader reader() {
    return READER;
  }

  static AnnotationReader of(ClassLoader classpath) {
    if (Classpath.has("org.springframework.core.annotation.MergedAnnotations", classpath)) {
      return new SpringAnnotationReader();
    }
    return new PlainAnnotationReader();
  }
}
