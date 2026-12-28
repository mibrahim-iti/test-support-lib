package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.jspecify.annotations.NullMarked;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.test.context.ContextCustomizerFactory;

import io.github.mibrahimiti.containers.internal.services.DockerContainersManager;

/**
 * The rules of the code that no compiler checks: a method refuses {@code null}, never returns it, and takes no {@link Optional}, and every package says so to
 * tools with {@link NullMarked}. The test finds the classes of the library itself, so new code follows the rules or fails here.
 */
class CodeRulesTest {
  private static Stream<Class<?>> classes() throws IOException, URISyntaxException {
    Path root = Path.of(DockerContainersManager.class.getProtectionDomain().getCodeSource().getLocation().toURI());
    List<String> names;
    try (Stream<Path> files = Files.walk(root)) {
      names = files.map(file -> root.relativize(file).toString())
          .filter(file -> file.endsWith(".class") && !file.endsWith("package-info.class"))
          .map(file -> file.substring(0, file.length() - ".class".length()).replace(root.getFileSystem().getSeparator(), "."))
          .toList();
    }
    return names.stream().<Class<?>>map(CodeRulesTest::load).filter(type -> !type.isInterface() && !type.isSynthetic());
  }

  private static Stream<Executable> executables() throws IOException, URISyntaxException {
    return classes().flatMap(type -> Stream.concat(Arrays.stream(type.getDeclaredMethods()), Arrays.stream(type.getDeclaredConstructors())))
        .filter(executable -> !executable.isSynthetic());
  }

  private static Object instanceOf(Class<?> type) throws ReflectiveOperationException {
    Constructor<?> constructor = type.getDeclaredConstructor();
    constructor.setAccessible(true);
    return constructor.newInstance();
  }

  private static void invoke(Executable executable, Object[] arguments) throws ReflectiveOperationException {
    executable.setAccessible(true);
    if (executable instanceof Constructor<?> constructor) {
      constructor.newInstance(arguments);
    } else {
      Method method = (Method) executable;
      boolean isStatic = Modifier.isStatic(method.getModifiers());
      method.invoke(isStatic ? null : instanceOf(method.getDeclaringClass()), arguments);
    }
  }

  private static Class<?> load(String name) {
    try {
      return Class.forName(name, false, CodeRulesTest.class.getClassLoader());
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(e);
    }
  }

  /**
   * {@code null}, or for a primitive type, which cannot be {@code null}, its zero.
   */
  private static @Nullable Object nothing(Class<?> type) {
    return type.isPrimitive() ? Array.get(Array.newInstance(type, 1), 0) : null;
  }

  private static Stream<Method> methods() throws IOException, URISyntaxException {
    return executables().filter(Method.class::isInstance).map(Method.class::cast);
  }

  /**
   * What other classes can call with an object. Left out are the methods the compiler adds to an enum, {@code equals}, which has to accept {@code null},
   * exceptions, and the customizer, which has no constructor without arguments.
   */
  private static Stream<Executable> executablesWithInput() throws IOException, URISyntaxException {
    return executables().filter(executable -> !Modifier.isPrivate(executable.getModifiers()))
        .filter(executable -> Arrays.stream(executable.getParameterTypes()).anyMatch(type -> !type.isPrimitive()))
        .filter(executable -> !(executable.getDeclaringClass().isEnum() && executable.getName().equals("valueOf")))
        .filter(executable -> !executable.getName().equals("equals") && !executable.getName().equals("customizeContext"))
        .filter(executable -> !Throwable.class.isAssignableFrom(executable.getDeclaringClass()));
  }

  /**
   * Without the annotation on its package, an IDE, a null checker or Kotlin cannot know that a method neither takes nor returns {@code null}.
   */
  @ParameterizedTest
  @MethodSource("classes")
  void shouldBeInANullMarkedPackage(Class<?> type) {
    assertTrue(type.getPackage().isAnnotationPresent(NullMarked.class), "Add a package-info.java with @NullMarked: " + type.getPackageName());
  }

  @ParameterizedTest
  @MethodSource("methods")
  void shouldNotReturnNull(Method method) {
    // Spring wants null for a test class that needs no customizer
    boolean isDemandedBySpring = ContextCustomizerFactory.class.isAssignableFrom(method.getDeclaringClass());

    assertTrue(isDemandedBySpring || !method.getAnnotatedReturnType().isAnnotationPresent(Nullable.class), "Return an Optional: " + method);
  }

  @ParameterizedTest
  @MethodSource("executables")
  void shouldNotTakeAnOptional(Executable executable) {
    assertFalse(Arrays.asList(executable.getParameterTypes()).contains(Optional.class), "Overload the method or use an enum: " + executable);
  }

  @ParameterizedTest
  @MethodSource("executablesWithInput")
  void shouldRefuseNull(Executable executable) {
    Object[] arguments = Arrays.stream(executable.getParameterTypes()).map(CodeRulesTest::nothing).toArray();

    InvocationTargetException failure = assertThrowsExactly(InvocationTargetException.class, () -> invoke(executable, arguments));

    assertInstanceOf(IllegalArgumentException.class, failure.getCause(), "Validate the input with Assert.notNull: " + executable);
  }
}
