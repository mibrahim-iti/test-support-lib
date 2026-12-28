package io.github.mibrahimiti.containers.internal.support;

/**
 * Tells what a project has on its classpath, for the parts of the library that need something it does not bring.
 */
public final class Classpath {
  private Classpath() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * Whether the class loader finds the class. A class that is there but cannot be loaded, because something it needs is missing, does not count.
   */
  public static boolean has(String className, ClassLoader classpath) {
    Assert.hasText(className, "className must not be empty");
    Assert.notNull(classpath, "classpath must not be null");

    try {
      Class.forName(className, false, classpath);
      return true;
    } catch (ClassNotFoundException | LinkageError missing) {
      return false;
    }
  }
}
