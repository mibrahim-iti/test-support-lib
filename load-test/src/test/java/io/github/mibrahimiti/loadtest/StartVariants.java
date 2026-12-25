package io.github.mibrahimiti.loadtest;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.jupiter.api.Test;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.internal.common.CommonTestContainers;
import io.github.mibrahimiti.containers.internal.common.ContainerImage;

/**
 * Temporary: compares settings of the containers, to see which of them are worth having.
 */
class StartVariants {
  private static final String LIGHT_JVM = "-XX:TieredStopAtLevel=1 -XX:+UseSerialGC -Xshare:auto";
  private static final int ROUNDS = 5;

  private static DockerImageName image(ContainerImage image) {
    return DockerImageName.parse(image.getImageName().value()).asCompatibleSubstituteFor(image.getRepository());
  }

  private static Map<String, Supplier<GenericContainer<?>>> variants() {
    DockerImageName artemis = image(ContainerImage.ARTEMIS);
    DockerImageName mysql = image(ContainerImage.MYSQL);
    DockerImageName postgres = image(ContainerImage.POSTGRES);
    DockerImageName wiremock = image(ContainerImage.WIREMOCK);
    String[] careless = {"mysqld", "--innodb-doublewrite=0", "--innodb-flush-log-at-trx-commit=0", "--innodb-flush-method=nosync", "--sync-binlog=0"};
    String[] carelessWithoutBinlog = {"mysqld", "--innodb-doublewrite=0", "--innodb-flush-log-at-trx-commit=0", "--innodb-flush-method=nosync",
        "--skip-log-bin"};

    Map<String, Supplier<GenericContainer<?>>> variants = new LinkedHashMap<>();
    variants.put("artemis", () -> CommonTestContainers.artemis(artemis));
    variants.put("artemis, light JVM", () -> CommonTestContainers.artemis(artemis).withEnv("JAVA_ARGS_APPEND", LIGHT_JVM));
    variants.put("mysql", () -> CommonTestContainers.mysql(mysql));
    variants.put("mysql, tmpfs", () -> CommonTestContainers.mysql(mysql).withTmpFs(Map.of("/var/lib/mysql", "rw")));
    variants.put("mysql, no sync", () -> CommonTestContainers.mysql(mysql).withCommand(careless));
    variants.put("mysql, no sync, tmpfs", () -> CommonTestContainers.mysql(mysql).withCommand(careless).withTmpFs(Map.of("/var/lib/mysql", "rw")));
    variants.put("mysql, no sync, no binlog", () -> CommonTestContainers.mysql(mysql).withCommand(carelessWithoutBinlog));
    variants.put("postgres", () -> CommonTestContainers.postgres(postgres));
    variants.put("postgres, no sync", () -> CommonTestContainers.postgres(postgres).withEnv("POSTGRES_INITDB_ARGS", "--no-sync"));
    variants.put("postgres, tmpfs", () -> CommonTestContainers.postgres(postgres).withTmpFs(Map.of("/var/lib/postgresql", "rw")));
    variants.put("postgres, no sync, tmpfs", () -> CommonTestContainers.postgres(postgres).withEnv("POSTGRES_INITDB_ARGS", "--no-sync")
        .withTmpFs(Map.of("/var/lib/postgresql", "rw")));
    variants.put("wiremock", () -> CommonTestContainers.wiremock(wiremock));
    variants.put("wiremock, light JVM", () -> CommonTestContainers.wiremock(wiremock).withEnv("JAVA_OPTS", LIGHT_JVM));
    return variants;
  }

  @Test
  void compare() throws IOException {
    Map<String, List<Long>> times = new LinkedHashMap<>();
    // Every round has every variant, so a slow moment of the machine does not hit one of them only
    for (int round = 0; round < ROUNDS; round++) {
      for (Map.Entry<String, Supplier<GenericContainer<?>>> variant : variants().entrySet()) {
        try (GenericContainer<?> container = variant.getValue().get()) {
          long started = System.nanoTime();
          container.start();
          times.computeIfAbsent(variant.getKey(), name -> new ArrayList<>()).add((System.nanoTime() - started) / 1_000_000);
        } catch (RuntimeException e) {
          times.computeIfAbsent(variant.getKey() + " FAILED: " + e.getMessage(), name -> new ArrayList<>()).add(-1L);
        }
      }
    }
    List<String> lines = times.entrySet().stream().map(entry -> "| %s | %s | %s |".formatted(entry.getKey(),
        entry.getValue().stream().sorted().skip(entry.getValue().size() / 2).findFirst().orElseThrow(), entry.getValue())).toList();
    Files.createDirectories(Path.of("target"));
    Files.write(Path.of("target", "start-variants.txt"), lines);
  }
}
