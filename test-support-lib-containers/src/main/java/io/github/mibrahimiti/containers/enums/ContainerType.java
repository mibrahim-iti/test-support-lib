package io.github.mibrahimiti.containers.enums;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;

public enum ContainerType {
  POSTGRES("postgres"), REDIS("redis"), VALKEY("valkey"), ARTEMIS("artemis"),
  DYNAMODB("dynamodb", true), SQS("sqs", true), WIREMOCK("wiremock"),
  PARAMETER_STORE("parameterstore", true), S3("s3", true), SECRETS_MANAGER("secretsmanager", true), SNS("sns", true),
  COGNITO("cognito", true), LAMBDA("lambda", true), SES("ses", true), STS("sts", true);

  private final boolean awsService;
  private final String name;

  ContainerType(String name) {
    this(name, false);
  }

  ContainerType(String name, boolean awsService) {
    this.name = name;
    this.awsService = awsService;
  }

  /**
   * The types that are AWS services. One AWS emulator container serves all of them.
   */
  public static Set<ContainerType> awsServices() {
    Set<ContainerType> types = EnumSet.noneOf(ContainerType.class);
    for (ContainerType type : values()) {
      if (type.isAwsService()) {
        types.add(type);
      }
    }
    return types;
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

  /**
   * The name of the type. For an AWS service it is also the name in its properties, as in {@code s3.endpoint}, and where Spring Cloud AWS configures the
   * service, the name Spring Cloud AWS uses, as in {@code spring.cloud.aws.s3.endpoint}.
   */
  public String getName() {
    return name;
  }

  public boolean isAwsService() {
    return awsService;
  }
}
