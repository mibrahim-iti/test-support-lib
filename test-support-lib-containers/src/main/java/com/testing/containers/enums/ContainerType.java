package com.testing.containers.enums;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

public enum ContainerType {
  POSTGRES("postgres"), REDIS("redis"), VALKEY("valkey"), ARTEMIS("artemis"),
  DYNAMODB("dynamodb"), SQS("sqs"), WIREMOCK("wiremock");

  private final String name;

  ContainerType(String name) {
    this.name = name;
  }

  /**
   * Collects the given types into a set. Unlike {@link EnumSet#copyOf(java.util.Collection)}, no types gives an empty set and does not throw, so an annotation
   * without container types simply starts nothing.
   */
  public static Set<ContainerType> setOf(ContainerType... containerTypes) {
    Set<ContainerType> types = EnumSet.noneOf(ContainerType.class);
    types.addAll(Arrays.asList(containerTypes));
    return types;
  }

  public String getName() {
    return name;
  }
}
