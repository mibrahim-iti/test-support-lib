import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Writes the test classes of the load test. Every class is a scenario: a way to use the library, with container types the seed picks. Run it from the root of
 * the repository:
 *
 * <pre>java load-test/Generate.java &lt;number of classes&gt; &lt;seed&gt;</pre>
 *
 * The same numbers give the same classes, so a failure can be repeated. The classes are not committed.
 * <p>
 * Each kind of scenario is a template below. A template names the parts that differ from class to class as <code>${part}</code>, and {@link #fill} puts them
 * in.
 */
public final class Generate {
  private static final String CLASS_LEVEL = """
      ${annotations}class ${name} {
        private static final Set<ContainerType> ADDED = ${added};
        private static final String OWNER = "${name}";
        private static final Set<ContainerType> TYPES = ${types};

      ${context}  @Test
        void shouldSeeExactlyItsContainers() {
          ${verify}TYPES, ADDED);
          Seen.check(OWNER, TYPES, ${fresh});
        }

        @Test
        void shouldSeeThemInAnotherMethodAsWell() {
          ${verify}TYPES, ADDED);
          Seen.check(OWNER, TYPES, ${fresh});
        }
      ${wireMockTests}${nestedClasses}}
      """;
  private static final String CONTEXT_FIELD = """
        @Autowired
        private ApplicationContext context;

      """;
  private static final String HEADER = """
      package io.github.mibrahimiti.loadtest.generated;

      import static org.junit.jupiter.api.Assertions.assertEquals;

      import java.util.EnumSet;
      import java.util.Set;

      import org.junit.jupiter.api.Nested;
      import org.junit.jupiter.api.Test;
      import org.junit.jupiter.api.TestInstance;
      import org.springframework.beans.factory.annotation.Autowired;
      import org.springframework.boot.test.context.SpringBootTest;
      import org.springframework.context.ApplicationContext;

      import io.github.mibrahimiti.containers.annotations.*;
      import io.github.mibrahimiti.containers.annotations.aws.*;
      import io.github.mibrahimiti.containers.annotations.cache.*;
      import io.github.mibrahimiti.containers.annotations.database.*;
      import io.github.mibrahimiti.containers.annotations.http.*;
      import io.github.mibrahimiti.containers.annotations.messaging.*;
      import io.github.mibrahimiti.containers.enums.ContainerType;
      import io.github.mibrahimiti.loadtest.Probe;
      import io.github.mibrahimiti.loadtest.Seen;

      """;
  private static final String METHOD_LEVEL = """
      class ${name} {
        private static final Set<ContainerType> NONE = EnumSet.noneOf(ContainerType.class);

        @Test
      ${firstAnnotations}  void shouldStartTheContainersOfThisMethod() {
          Probe.verify(${first}, NONE);
          Seen.check("${name}#first", ${first}, ${fresh});
        }

        @Test
      ${secondAnnotations}  void shouldStartTheContainerOfTheShortcut() {
          Probe.verify(${second}, NONE);
          Seen.check("${name}#second", ${second}, false);
        }

        @Test
        void shouldStartNothingForAMethodWithoutAnnotation() {
          Probe.verify(NONE, NONE);
        }
      }
      """;
  private static final String MARIADB = "MARIADB";
  private static final String MYSQL = "MYSQL";
  private static final String NESTED_CLASSES = """

        @Nested
        class UsesTheContainersOfTheOuterClass {
      ${nestedContext}    @Test
          void shouldSeeTheContainersOfTheOuterClass() {
            ${verify}TYPES, ADDED);
            Seen.check(OWNER, TYPES, ${fresh});
          }
        }

        @Nested
      ${addedAnnotations}  class AddsAContainer {
      ${nestedContext}    @Test
          void shouldSeeItsOwnContainerAndTheOnesOfTheOuterClass() {
            ${verify}${withAdded}, EnumSet.noneOf(ContainerType.class));
            Seen.check(OWNER, TYPES, ${fresh});
            Seen.check(OWNER + "/added", ADDED, false);
          }
        }
      """;
  // A nested class looks at a context of its own: with one instance per class, the field of the outer class keeps the context of the outer class
  private static final String NESTED_CONTEXT_FIELD = """
          @Autowired
          private ApplicationContext context;

      """;
  private static final String NO_CONTAINERS = """
      ${annotations}class ${name} {
        private static final Set<ContainerType> NONE = EnumSet.noneOf(ContainerType.class);

      ${context}  @Test
        void shouldSeeNoContainer() {
          ${verify}NONE, NONE);
        }
      }
      """;
  private static final Path OUTPUT = Path.of("load-test", "src", "test", "java", "io", "github", "mibrahimiti", "loadtest", "generated");
  private static final String POSTGRES = "POSTGRES";
  private static final String REDIS = "REDIS";
  private static final String VALKEY = "VALKEY";
  private static final String WIREMOCK = "WIREMOCK";
  private static final Map<String, String> SHORTCUTS = Map.ofEntries(
      Map.entry("ARTEMIS", "EnableArtemis"),
      Map.entry("EVENTBRIDGE", "EnableEventBridge"),
      Map.entry("KAFKA", "EnableKafkaContainer"),
      Map.entry("KINESIS", "EnableKinesis"),
      Map.entry("KMS", "EnableKms"),
      Map.entry(MARIADB, "EnableMariaDb"),
      Map.entry(MYSQL, "EnableMySql"),
      Map.entry(POSTGRES, "EnablePostgres"),
      Map.entry(REDIS, "EnableRedis"),
      Map.entry("S3", "EnableS3"),
      Map.entry("SQS", "EnableSqs"),
      Map.entry("STEP_FUNCTIONS", "EnableStepFunctions"),
      Map.entry("STS", "EnableSts"),
      Map.entry(VALKEY, "EnableValkey"),
      Map.entry(WIREMOCK, "EnableWireMock"));
  // The containers that take longest to start or need the most memory appear once, and so do most AWS services, which share one container; the others twice
  private static final List<String> TYPES = List.of(POSTGRES, POSTGRES, REDIS, REDIS, VALKEY, VALKEY, WIREMOCK, WIREMOCK, "SQS", "SQS",
      "S3", "S3", "STS", "KMS", "KINESIS", "EVENTBRIDGE", "STEP_FUNCTIONS", "ARTEMIS", "KAFKA", MARIADB, MYSQL);
  private static final String WIREMOCK_TESTS = """

        @Test
        void shouldAnswerWithTheStubOfTheClass() {
          Probe.verifyOnlyTheStubOf("/api/${name}");
        }

        @Test
        @WireMockStub(path = "/api/${name}", status = 503)
        void shouldAnswerWithTheStubOfTheMethod() {
          assertEquals(503, Probe.status("/api/${name}"));
        }
      """;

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
    writeTwins(classes);
    System.out.println("Wrote %d scenarios with seed %d and two twins to %s".formatted(classes, seed, OUTPUT));
  }

  private static String classLevel(String name, boolean spring, boolean oneInstance, List<String> types, List<String> added, boolean shortcuts, boolean fresh) {
    boolean wireMock = types.contains(WIREMOCK);
    List<String> withAdded = Stream.concat(types.stream(), added.stream()).toList();

    Map<String, String> common = Map.of(
        "name", name,
        "fresh", String.valueOf(fresh),
        "verify", spring ? "Probe.verifySpring(context, " : "Probe.verify(");
    String annotations = String.join("",
        spring ? "@SpringBootTest\n" : "",
        oneInstance ? "@TestInstance(TestInstance.Lifecycle.PER_CLASS)\n" : "",
        enabling(types, shortcuts, ""),
        fresh ? "@FreshContainers\n" : "",
        wireMock ? "@WireMockStub(path = \"/api/%s\", status = 201)\n".formatted(name) : "");
    String nestedClasses = !added.isEmpty()
        ? fill(fill(NESTED_CLASSES, Map.of(
            "addedAnnotations", enabling(added, true, "  "),
            "nestedContext", spring ? NESTED_CONTEXT_FIELD : "",
            "withAdded", enumSet(withAdded))), common)
        : "";

    return HEADER.concat(fill(fill(CLASS_LEVEL, Map.of(
        "annotations", annotations,
        "added", enumSet(added),
        "types", enumSet(types),
        "context", spring ? CONTEXT_FIELD : "",
        "wireMockTests", wireMock ? WIREMOCK_TESTS : "",
        "nestedClasses", nestedClasses)), common));
  }

  /**
   * The annotations that enable the given types, each on a line of its own: one {@code @EnableTestContainers}, or a shortcut annotation per type.
   */
  private static String enabling(List<String> types, boolean shortcuts, String indent) {
    if (shortcuts) {
      return types.stream().map(type -> "%s@%s\n".formatted(indent, SHORTCUTS.get(type))).collect(Collectors.joining());
    }
    return "%s@EnableTestContainers({%s})\n".formatted(indent, typeList(types));
  }

  private static String enumSet(List<String> types) {
    return types.isEmpty() ? "EnumSet.noneOf(ContainerType.class)" : "EnumSet.of(%s)".formatted(typeList(types));
  }

  /**
   * Puts the values into a template, each in place of its <code>${name}</code>.
   */
  private static String fill(String template, Map<String, String> values) {
    String filled = template;
    for (Map.Entry<String, String> value : values.entrySet()) {
      filled = filled.replace("${%s}".formatted(value.getKey()), value.getValue());
    }
    return filled;
  }

  private static boolean fits(String type, List<String> types) {
    // The types of a group are announced through the same properties and cannot run for the same test
    boolean sameProperties = Stream.of(Set.of(REDIS, VALKEY), Set.of(MARIADB, MYSQL, POSTGRES))
        .anyMatch(group -> group.contains(type) && types.stream().anyMatch(group::contains));
    return !types.contains(type) && !sameProperties;
  }

  private static String typeList(List<String> types) {
    return types.stream().map("ContainerType."::concat).collect(Collectors.joining(", "));
  }

  /**
   * Two Spring classes with the same containers, on the class and on a nested class. Whichever runs second would get the application context of the first one
   * when the library forgot to discard it. By chance two such classes meet less often with every container type that is added.
   */
  private static void writeTwins(int classes) throws IOException {
    for (int number = classes + 1; number <= classes + 2; number++) {
      String name = "Scenario%04dSpringClassTest".formatted(number);
      Files.writeString(OUTPUT.resolve("%s.java".formatted(name)), classLevel(name, true, false, List.of(POSTGRES), List.of(REDIS), true, false));
    }
  }

  /**
   * A class with containers on the class: with or without Spring, with one annotation or shortcuts, sometimes with fresh containers, WireMock stubs and
   * nested classes.
   *
   * @param oneInstance whether JUnit creates one test instance for the whole class, which makes Spring build the context earlier
   */
  private String classLevel(String name, boolean spring, boolean oneInstance) {
    List<String> types = pick(1 + random.nextInt(3), List.of());
    // One class in ten, and more of the classes with one instance: there Spring builds the context early, so a fresh container is easier to miss
    int chance = random.nextInt(10);
    boolean fresh = chance == 0 || (oneInstance && chance < 5);
    boolean nested = random.nextInt(4) == 0;
    List<String> added = nested ? pick(1, types) : List.of();
    boolean shortcuts = types.size() <= 2 && random.nextBoolean();

    return classLevel(name, spring, oneInstance, types, added, shortcuts, fresh);
  }

  /**
   * A plain JUnit class with containers on single methods, and one method without any.
   */
  private String methodLevel(String name) {
    List<String> first = pick(1 + random.nextInt(2), List.of());
    List<String> second = pick(1, List.of());
    boolean fresh = random.nextInt(10) == 0;

    return HEADER.concat(fill(METHOD_LEVEL, Map.of(
        "name", name,
        "first", enumSet(first),
        "firstAnnotations", enabling(first, false, "  ").concat(fresh ? "  @FreshContainers\n" : ""),
        "fresh", String.valueOf(fresh),
        "second", enumSet(second),
        "secondAnnotations", enabling(second, true, "  "))));
  }

  /**
   * A class that asks for no container: without any annotation, with the empty annotation, or a Spring test class without containers.
   */
  private String noContainers(String name, int variant) {
    boolean spring = variant == 2;

    return HEADER.concat(fill(NO_CONTAINERS, Map.of(
        "name", name,
        "annotations", List.of("", "@EnableTestContainers\n", "@SpringBootTest\n").get(variant),
        "context", spring ? CONTEXT_FIELD : "",
        "verify", spring ? "Probe.verifySpring(context, " : "Probe.verify(")));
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
    // Taken from the number and not from the seed, so the other choices for a seed stay what they were
    boolean oneInstance = number % 3 == 0;
    String name;
    String source;

    if (kind < 35) {
      name = "Scenario%04dPlainClassTest".formatted(number);
      source = classLevel(name, false, oneInstance);
    } else if (kind < 65) {
      name = "Scenario%04dSpringClassTest".formatted(number);
      source = classLevel(name, true, oneInstance);
    } else if (kind < 85) {
      name = "Scenario%04dMethodLevelTest".formatted(number);
      source = methodLevel(name);
    } else {
      int variant = kind % 3;
      name = "Scenario%04d%s".formatted(number, List.of("NoAnnotationTest", "EmptyAnnotationTest", "SpringWithoutContainersTest").get(variant));
      source = noContainers(name, variant);
    }
    Files.writeString(OUTPUT.resolve("%s.java".formatted(name)), source);
  }
}
