import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the test classes of the load test. Every class is a scenario: a way to use the library, with container types the seed picks. Run it from the root of
 * the repository:
 *
 * <pre>java load-test/Generate.java &lt;number of classes&gt; &lt;seed&gt;</pre>
 *
 * The same numbers give the same classes, so a failure can be repeated. The classes are not committed.
 */
public final class Generate {
  private static final Path OUTPUT = Path.of("load-test", "src", "test", "java", "com", "testing", "loadtest", "generated");
  private static final Map<String, String> SHORTCUTS = Map.of(
      "ARTEMIS", "EnableArtemisOnlyTest",
      "POSTGRES", "EnablePostgresOnlyTest",
      "REDIS", "EnableRedisOnlyTest",
      "S3", "EnableS3OnlyTest",
      "SQS", "EnableSqsOnlyTest",
      "STS", "EnableStsOnlyTest",
      "VALKEY", "EnableValkeyOnlyTest",
      "WIREMOCK", "EnableWireMockOnlyTest");
  // Artemis is the slowest to start, so it appears once; the others twice
  private static final List<String> TYPES = List.of("POSTGRES", "POSTGRES", "REDIS", "REDIS", "VALKEY", "VALKEY", "WIREMOCK", "WIREMOCK", "SQS", "SQS",
      "S3", "S3", "STS", "STS", "ARTEMIS");

  private final Random random;

  private Generate(long seed) {
    this.random = new Random(seed);
  }

  public static void main(String[] arguments) throws IOException {
    int classes = arguments.length > 0 ? Integer.parseInt(arguments[0]) : 120;
    long seed = arguments.length > 1 ? Long.parseLong(arguments[1]) : 1L;

    if (Files.exists(OUTPUT)) {
      try (Stream<Path> old = Files.list(OUTPUT)) {
        for (Path file : old.toList()) {
          Files.delete(file);
        }
      }
    }
    Files.createDirectories(OUTPUT);

    Generate generate = new Generate(seed);
    for (int number = 1; number <= classes; number++) {
      generate.writeScenario(number);
    }
    System.out.println("Wrote " + classes + " scenarios with seed " + seed + " to " + OUTPUT);
  }

  private static String annotation(List<String> types, boolean shortcuts, String indent) {
    if (shortcuts) {
      return types.stream().map(type -> indent + "@" + SHORTCUTS.get(type) + "\n").collect(Collectors.joining());
    }
    return indent + "@EnableTestContainers({" + types.stream().map(type -> "ContainerType." + type).collect(Collectors.joining(", ")) + "})\n";
  }

  private static String enumSet(List<String> types) {
    if (types.isEmpty()) {
      return "EnumSet.noneOf(ContainerType.class)";
    }
    return "EnumSet.of(" + types.stream().map(type -> "ContainerType." + type).collect(Collectors.joining(", ")) + ")";
  }

  private static boolean fits(String type, List<String> types) {
    // Redis and Valkey are announced through the same properties and cannot run for the same test
    boolean otherCache = (type.equals("REDIS") && types.contains("VALKEY")) || (type.equals("VALKEY") && types.contains("REDIS"));
    return !types.contains(type) && !otherCache;
  }

  private static String header() {
    return """
        package com.testing.loadtest.generated;

        import static org.junit.jupiter.api.Assertions.assertEquals;

        import java.util.EnumSet;
        import java.util.Set;

        import org.junit.jupiter.api.Nested;
        import org.junit.jupiter.api.Test;
        import org.springframework.beans.factory.annotation.Autowired;
        import org.springframework.boot.test.context.SpringBootTest;
        import org.springframework.context.ApplicationContext;

        import com.testing.containers.annotations.*;
        import com.testing.containers.enums.ContainerType;
        import com.testing.loadtest.Probe;
        import com.testing.loadtest.Seen;

        """;
  }

  /**
   * A class with containers on the class: with or without Spring, with one annotation or shortcuts, sometimes with fresh containers, WireMock stubs and
   * nested classes.
   */
  private String classLevel(String name, boolean spring) {
    List<String> types = pick(1 + random.nextInt(3), List.of());
    boolean fresh = random.nextInt(10) == 0;
    boolean nested = random.nextInt(4) == 0;
    List<String> added = nested ? pick(1, types) : List.of();
    String verify = spring ? "Probe.verifySpring(context, " : "Probe.verify(";
    String check = verify + "TYPES, ADDED);\n      Seen.check(OWNER, TYPES, " + fresh + ");\n";

    StringBuilder source = new StringBuilder(header());
    source.append(spring ? "@SpringBootTest\n" : "");
    source.append(annotation(types, types.size() <= 2 && random.nextBoolean(), ""));
    source.append(fresh ? "@FreshContainers\n" : "");
    source.append(types.contains("WIREMOCK") ? "@WireMockConfig(path = \"/api/" + name + "\", status = 201)\n" : "");
    source.append("class ").append(name).append(" {\n");
    source.append("  private static final Set<ContainerType> ADDED = ").append(enumSet(added)).append(";\n");
    source.append("  private static final String OWNER = \"").append(name).append("\";\n");
    source.append("  private static final Set<ContainerType> TYPES = ").append(enumSet(types)).append(";\n\n");
    source.append(spring ? "  @Autowired\n  private ApplicationContext context;\n\n" : "");
    source.append("  @Test\n  void shouldSeeExactlyItsContainers() {\n    ").append(check.replace("\n      ", "\n    ")).append("  }\n\n");
    source.append("  @Test\n  void shouldSeeThemInAnotherMethodAsWell() {\n    ").append(check.replace("\n      ", "\n    ")).append("  }\n");
    if (types.contains("WIREMOCK")) {
      source.append("\n  @Test\n  void shouldAnswerWithTheStubOfTheClass() {\n");
      source.append("    assertEquals(201, Probe.status(\"/api/").append(name).append("\"));\n");
      source.append("    assertEquals(404, Probe.status(\"/api/of-another-class\"));\n  }\n");
      source.append("\n  @Test\n  @WireMockConfig(path = \"/api/").append(name).append("\", status = 503)\n");
      source.append("  void shouldAnswerWithTheStubOfTheMethod() {\n");
      source.append("    assertEquals(503, Probe.status(\"/api/").append(name).append("\"));\n  }\n");
    }
    if (nested) {
      List<String> withAdded = new ArrayList<>(types);
      withAdded.addAll(added);
      source.append("\n  @Nested\n  class UsesTheContainersOfTheOuterClass {\n    @Test\n    void shouldSeeTheContainersOfTheOuterClass() {\n      ");
      source.append(check).append("    }\n  }\n");
      source.append("\n  @Nested\n").append(annotation(added, true, "  ")).append("  class AddsAContainer {\n");
      source.append("    @Test\n    void shouldSeeItsOwnContainerAndTheOnesOfTheOuterClass() {\n      ");
      source.append(verify).append(enumSet(withAdded)).append(", EnumSet.noneOf(ContainerType.class));\n");
      source.append("      Seen.check(OWNER, TYPES, ").append(fresh).append(");\n");
      source.append("      Seen.check(OWNER + \"/added\", ADDED, false);\n    }\n  }\n");
    }
    return source.append("}\n").toString();
  }

  /**
   * A plain JUnit class with containers on single methods, and one method without any.
   */
  private String methodLevel(String name) {
    List<String> first = pick(1 + random.nextInt(2), List.of());
    List<String> second = pick(1, List.of());
    boolean fresh = random.nextInt(10) == 0;

    StringBuilder source = new StringBuilder(header());
    source.append("class ").append(name).append(" {\n");
    source.append("  private static final Set<ContainerType> NONE = EnumSet.noneOf(ContainerType.class);\n\n");
    source.append("  @Test\n").append(annotation(first, false, "  ")).append(fresh ? "  @FreshContainers\n" : "");
    source.append("  void shouldStartTheContainersOfThisMethod() {\n");
    source.append("    Probe.verify(").append(enumSet(first)).append(", NONE);\n");
    source.append("    Seen.check(\"").append(name).append("#first\", ").append(enumSet(first)).append(", ").append(fresh).append(");\n  }\n\n");
    source.append("  @Test\n").append(annotation(second, true, "  "));
    source.append("  void shouldStartTheContainerOfTheShortcut() {\n");
    source.append("    Probe.verify(").append(enumSet(second)).append(", NONE);\n");
    source.append("    Seen.check(\"").append(name).append("#second\", ").append(enumSet(second)).append(", false);\n  }\n\n");
    source.append("  @Test\n  void shouldStartNothingForAMethodWithoutAnnotation() {\n    Probe.verify(NONE, NONE);\n  }\n");
    return source.append("}\n").toString();
  }

  /**
   * A class that asks for no container: without any annotation, with the empty annotation, or a Spring test class without containers.
   */
  private String noContainers(String name, int variant) {
    StringBuilder source = new StringBuilder(header());
    source.append(variant == 1 ? "@EnableTestContainers\n" : "").append(variant == 2 ? "@SpringBootTest\n" : "");
    source.append("class ").append(name).append(" {\n");
    source.append("  private static final Set<ContainerType> NONE = EnumSet.noneOf(ContainerType.class);\n\n");
    source.append(variant == 2 ? "  @Autowired\n  private ApplicationContext context;\n\n" : "");
    source.append("  @Test\n  void shouldSeeNoContainer() {\n    ");
    source.append(variant == 2 ? "Probe.verifySpring(context, NONE, NONE);\n" : "Probe.verify(NONE, NONE);\n").append("  }\n");
    return source.append("}\n").toString();
  }

  /**
   * Picks container types that can run together and are not among the excluded ones.
   */
  private List<String> pick(int count, List<String> excluded) {
    List<String> candidates = new ArrayList<>(TYPES);
    Collections.shuffle(candidates, random);

    List<String> picked = new ArrayList<>();
    List<String> taken = new ArrayList<>(excluded);
    for (String candidate : candidates) {
      if (picked.size() < count && fits(candidate, taken)) {
        picked.add(candidate);
        taken.add(candidate);
      }
    }
    Collections.sort(picked);
    return picked;
  }

  private void writeScenario(int number) throws IOException {
    int kind = random.nextInt(100);
    String prefix = String.format("Scenario%04d", number);
    String name;
    String source;

    if (kind < 35) {
      name = prefix + "PlainClassTest";
      source = classLevel(name, false);
    } else if (kind < 65) {
      name = prefix + "SpringClassTest";
      source = classLevel(name, true);
    } else if (kind < 85) {
      name = prefix + "MethodLevelTest";
      source = methodLevel(name);
    } else {
      int variant = kind % 3;
      name = prefix + List.of("NoAnnotationTest", "EmptyAnnotationTest", "SpringWithoutContainersTest").get(variant);
      source = noContainers(name, variant);
    }
    Files.writeString(OUTPUT.resolve(name + ".java"), source);
  }
}
