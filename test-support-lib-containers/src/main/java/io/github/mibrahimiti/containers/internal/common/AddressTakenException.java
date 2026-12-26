package io.github.mibrahimiti.containers.internal.common;

/**
 * Another program of this computer answers at the address of a container, see {@link ContainerStarter}. A new start gives the container another port.
 */
public class AddressTakenException extends IllegalStateException {
  private static final long serialVersionUID = 1L;

  private final String address;

  /**
   * @param address the host and the port, such as {@code localhost:63139}
   */
  public AddressTakenException(String address) {
    super("Another program answers at %s, the address of a container".formatted(address));
    this.address = address;
  }

  public String getAddress() {
    return address;
  }
}
