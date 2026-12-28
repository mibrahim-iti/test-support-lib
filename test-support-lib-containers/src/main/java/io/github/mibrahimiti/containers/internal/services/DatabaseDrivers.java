package io.github.mibrahimiti.containers.internal.services;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.internal.support.Classpath;

/**
 * Testcontainers waits for MariaDB and MySQL with a JDBC connection, so these containers cannot start without the driver. The library does not bring the
 * drivers: their licences are the LGPL and the GPL with an exception for open source, and the project that uses the database has its driver already.
 */
final class DatabaseDrivers {
  private static final Map<ContainerType, Driver> DRIVERS = new EnumMap<>(Map.of(
      ContainerType.MARIADB, new Driver("org.mariadb.jdbc.Driver", "org.mariadb.jdbc:mariadb-java-client"),
      ContainerType.MYSQL, new Driver("com.mysql.cj.jdbc.Driver", "com.mysql:mysql-connector-j")));
  private static final String DRIVER_IS_MISSING = """
      The %s container needs its JDBC driver, which is not on the test classpath. Add %s to the project, with test scope if only the tests use it\
      """;

  private DatabaseDrivers() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * @throws IllegalStateException when a container of the given types needs a driver that the class loader does not find
   */
  static void requirePresent(Set<ContainerType> containerTypes, ClassLoader classpath) {
    Assert.notNull(containerTypes, "containerTypes must not be null");
    Assert.notNull(classpath, "classpath must not be null");

    DRIVERS.forEach((containerType, driver) -> {
      if (containerTypes.contains(containerType) && !Classpath.has(driver.className(), classpath)) {
        throw new IllegalStateException(DRIVER_IS_MISSING.formatted(containerType, driver.artifact()));
      }
    });
  }

  /**
   * @param artifact what a project adds to its build, without the version
   */
  private record Driver(String className, String artifact) {
  }
}
