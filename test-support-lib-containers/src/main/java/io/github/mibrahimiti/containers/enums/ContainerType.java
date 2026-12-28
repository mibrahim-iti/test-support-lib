package io.github.mibrahimiti.containers.enums;

/**
 * The containers a test can ask for. One AWS emulator serves all the types that are AWS services.
 */
public enum ContainerType {
  POSTGRES("postgres"), REDIS("redis"), VALKEY("valkey"), ARTEMIS("artemis"),
  DYNAMODB("dynamodb", true), SQS("sqs", true), WIREMOCK("wiremock"),
  PARAMETER_STORE("parameterstore", true), S3("s3", true), SECRETS_MANAGER("secretsmanager", true), SNS("sns", true),
  COGNITO("cognito", true), LAMBDA("lambda", true), SES("ses", true), STS("sts", true),
  KMS("kms", true), KINESIS("kinesis", true), EVENTBRIDGE("eventbridge", true),
  STEP_FUNCTIONS("stepfunctions", true),
  KAFKA("kafka"), MYSQL("mysql"), MARIADB("mariadb");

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
