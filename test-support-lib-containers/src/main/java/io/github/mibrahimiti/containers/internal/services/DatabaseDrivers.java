package io.github.mibrahimiti.containers.internal.services;

import java.util.Set;

import org.springframework.util.Assert;
import org.springframework.util.ClassUtils;

import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Testcontainers waits for MySQL with a JDBC connection, so the container cannot start without the driver. The library does not bring it: its licence is the
 * GPL with an exception for open source, and the project that uses MySQL has it already.
 */
final class DatabaseDrivers {
  private static final String MYSQL_DRIVER = "com.mysql.cj.jdbc.Driver";
  private static final String MYSQL_DRIVER_IS_MISSING = """
      The MYSQL container needs the JDBC driver of MySQL, which is not on the test classpath. \
      Add com.mysql:mysql-connector-j to the project, with test scope if only the tests use it\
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

    if (containerTypes.contains(ContainerType.MYSQL) && !ClassUtils.isPresent(MYSQL_DRIVER, classpath)) {
      throw new IllegalStateException(MYSQL_DRIVER_IS_MISSING);
    }
  }
}
