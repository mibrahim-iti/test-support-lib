package com.testing.loadtest;

import java.util.Collections;
import java.util.Comparator;
import java.util.Random;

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
    Comparator<ClassDescriptor> finalStateLast = Comparator.comparing(descriptor -> descriptor.getTestClass() == FinalStateTest.class);

    Collections.shuffle(context.getClassDescriptors(), new Random(Long.getLong("load.seed", 1L)));
    context.getClassDescriptors().sort(finalStateLast);
  }
}
