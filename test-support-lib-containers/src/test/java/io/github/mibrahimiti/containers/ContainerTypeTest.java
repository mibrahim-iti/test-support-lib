package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.enums.ContainerType;

class ContainerTypeTest {
  @Test
  void shouldKnowWhichTypesAreAwsServices() {
    Set<ContainerType> awsServices = EnumSet.of(
        ContainerType.COGNITO,
        ContainerType.DYNAMODB,
        ContainerType.EVENTBRIDGE,
        ContainerType.KINESIS,
        ContainerType.KMS,
        ContainerType.LAMBDA,
        ContainerType.PARAMETER_STORE,
        ContainerType.S3,
        ContainerType.SECRETS_MANAGER,
        ContainerType.SES,
        ContainerType.SNS,
        ContainerType.SQS,
        ContainerType.STEP_FUNCTIONS,
        ContainerType.STS);

    for (ContainerType containerType : ContainerType.values()) {
      assertEquals(awsServices.contains(containerType), containerType.isAwsService(), containerType.name());
    }
  }
}
