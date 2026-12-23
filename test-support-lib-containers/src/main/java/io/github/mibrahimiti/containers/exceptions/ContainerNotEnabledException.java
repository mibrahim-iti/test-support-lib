package io.github.mibrahimiti.containers.exceptions;

import java.io.Serial;

/**
 * Says that a test asks for a container that no enabling annotation has started for it.
 */
public class ContainerNotEnabledException extends RuntimeException {
  @Serial
  private static final long serialVersionUID = 1L;

  public ContainerNotEnabledException(String message) {
    super(message);
  }
}
