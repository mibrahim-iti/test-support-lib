package io.github.mibrahimiti.loadtest;

import java.util.Collections;
import java.util.Comparator;

import org.junit.jupiter.api.ClassDescriptor;
import org.junit.jupiter.api.ClassOrderer;
import org.junit.jupiter.api.ClassOrdererContext;

/**
 * Runs the test classes in a random order that the system property {@code load.seed} fixes, so a failure that depends on the order can be repeated. The check
 * of the final state always runs last.
 */
public class SeededOrder implements ClassOrderer {
  @Override
  public void orderClasses(ClassOrdererContext context) {
    Comparator<ClassDescriptor> byName = Comparator.comparing(descriptor -> descriptor.getTestClass().getName());
    Comparator<ClassDescriptor> finalStateLast = Comparator.comparing(descriptor -> descriptor.getTestClass() == FinalStateTest.class);

    // The classes arrive in the order the file system lists them, which differs between machines; the seed must give the same order everywhere
    context.getClassDescriptors().sort(byName);
    // JUnit asks once for the scenarios and once for the nested classes of each. The names go into the seed, or every pair of nested classes would run in
    // the same order
    long seed = Long.getLong("load.seed", 1L);
    for (ClassDescriptor descriptor : context.getClassDescriptors()) {
      seed = 31 * seed + descriptor.getTestClass().getName().hashCode();
    }
    // Inside a ClassOrderer the simple name Random means ClassOrderer.Random, so the one of java.util is written out
    Collections.shuffle(context.getClassDescriptors(), new java.util.Random(seed));
    context.getClassDescriptors().sort(finalStateLast);
  }
}
