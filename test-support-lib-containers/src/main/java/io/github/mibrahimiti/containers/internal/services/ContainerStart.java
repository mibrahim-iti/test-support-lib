package io.github.mibrahimiti.containers.internal.services;

import java.util.List;
import java.util.function.Supplier;

import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.internal.common.ContainerStarter;
import io.github.mibrahimiti.containers.internal.registry.RunningContainers;
import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * The start of one container that a test class needs and that does not run yet.
 *
 * @param containerTypes the types it serves: one, or for the AWS emulator every AWS service that the test asks for
 * @param image          the image it runs
 * @param newContainer   creates the container without starting it
 */
public record ContainerStart(List<ContainerType> containerTypes, DockerImageName image, Supplier<? extends GenericContainer<?>> newContainer)
    implements Runnable {
  public ContainerStart {
    Assert.notEmpty(containerTypes, "containerTypes must not be empty");
    Assert.notNull(image, "image must not be null");
    Assert.notNull(newContainer, "newContainer must not be null");

    containerTypes = List.copyOf(containerTypes);
  }

  /**
   * Starts the container. It stops when the JVM exits from then on, but no test class uses it yet.
   */
  // Nothing closes the container here: it has to outlive this method
  @SuppressWarnings("resource")
  @Override
  public void run() {
    GenericContainer<?> container = ContainerStarter.start(containerTypes.get(0), newContainer.get());
    containerTypes.forEach(containerType -> RunningContainers.add(containerType, container));
  }
}
