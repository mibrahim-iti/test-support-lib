package io.github.mibrahimiti.containers.internal.services;

/**
 * What a test class says about keeping its containers after it has ended, see {@link LibrarySettings#KEEP_CONTAINERS}.
 */
public enum KeepContainers {
  NO,
  /**
   * The class has no setting, so it goes with what earlier classes did.
   */
  NOT_SET,
  YES
}
