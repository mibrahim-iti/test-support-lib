import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Breaks the library in one known way, to see whether the load test notices. Used by the workflow "Prove the load test"; from the root of the repository it
 * also runs by hand, and <code>git checkout test-support-lib-containers</code> repairs the library again:
 *
 * <pre>java load-test/Break.java &lt;fault&gt;</pre>
 *
 * A fault is one line of the library and what takes its place. When that line changes, the fault stops with a message and has to follow.
 */
public final class Break {
  private static final Path SOURCES = Path.of("test-support-lib-containers", "src", "main", "java", "io", "github", "mibrahimiti", "containers");
  private static final Map<String, Fault> FAULTS = Map.ofEntries(
      Map.entry("contexts-not-discarded", new Fault("listeners/ContainersTestExecutionListener.java",
          "endedClass.markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);", "endedClass.getTestClass();")),
      Map.entry("fresh-ignored", new Fault("internal/services/DockerContainersManager.java",
          "freshContainers ? containerTypes : typesThatRunAnotherImage(chosenImages)", "typesThatRunAnotherImage(chosenImages)")),
      Map.entry("fresh-keeps-contexts", new Fault("internal/services/KeptApplicationContexts.java",
          "testClass.getKey().markApplicationContextDirty(DirtiesContext.HierarchyMode.EXHAUSTIVE);", "testClass.getKey().getTestClass();")),
      Map.entry("fresh-per-class-ignored", new Fault("internal/extensions/JupiterContainersExtension.java", "if (oneInstancePerClass && ",
          "if (false && oneInstancePerClass && ")),
      Map.entry("kept-stay-enabled", new Fault("internal/registry/RunningContainers.java", "keptAfterUse.set(true);\n    enabled.clear();",
          "keptAfterUse.set(true);")),
      Map.entry("method-stubs-stay", new Fault("internal/services/WireMockStubManager.java", "WireMock.removeStub(methodMapping);", "methodMapping.getId();")),
      Map.entry("nested-contexts-stay", new Fault("listeners/ContainersTestExecutionListener.java", "endedNestedClasses.add(testContext);",
          "testContext.getTestClass();")),
      Map.entry("no-shutdown-cleanup", new Fault("internal/services/DockerContainersManager.java", "Runtime.getRuntime().addShutdownHook(SHUTDOWN_HOOK);", "")),
      Map.entry("properties-stay", new Fault("internal/registry/SystemPropertyRegistry.java", "System.clearProperty(name);", "System.getProperty(name);")),
      Map.entry("redis-not-stopped", new Fault("internal/registry/RunningContainers.java", "if (container.isRunning()) {",
          "if (container.isRunning() && !container.getDockerImageName().contains(\"redis\")) {")),
      Map.entry("setting-always-on", new Fault("internal/services/DockerContainersManager.java",
          "return RunningContainers.holdsKeptContainers() || keepContainers == KeepContainers.YES;", "return true;")),
      Map.entry("setting-ignored", new Fault("internal/services/DockerContainersManager.java",
          "return RunningContainers.holdsKeptContainers() || keepContainers == KeepContainers.YES;", "return false;")),
      Map.entry("stubs-stay", new Fault("internal/services/WireMockStubManager.java", "      WireMock.reset();\n", "")));

  private Break() {
  }

  public static void main(String[] arguments) throws IOException {
    if (arguments[0].equals("nothing")) {
      System.out.println("The library stays as it is");
      return;
    }
    Fault fault = FAULTS.get(arguments[0]);
    if (fault == null) {
      throw new IllegalArgumentException("Unknown fault %s, known are %s".formatted(arguments[0], FAULTS.keySet()));
    }

    Path file = SOURCES.resolve(fault.file());
    String source = Files.readString(file);
    if (source.split(Pattern.quote(fault.original()), -1).length != 2) {
      throw new IllegalStateException("The line to break does not stand exactly once in %s".formatted(file));
    }
    Files.writeString(file, source.replace(fault.original(), fault.broken()));
    System.out.println("Broke %s".formatted(file));
  }

  private record Fault(String file, String original, String broken) {
  }
}
