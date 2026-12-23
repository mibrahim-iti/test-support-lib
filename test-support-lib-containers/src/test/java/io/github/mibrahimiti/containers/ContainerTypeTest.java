package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumSet;
import java.util.Set;

import org.junit.jupiter.api.Test;

import io.github.mibrahimiti.containers.enums.ContainerType;

class ContainerTypeTest {
  @Test
  void shouldCollectTypesWithoutDuplicates() {
    assertEquals(EnumSet.of(ContainerType.POSTGRES, ContainerType.SQS), ContainerType.setOf(ContainerType.SQS, ContainerType.POSTGRES, ContainerType.SQS));
  }

  @Test
  void shouldKnowWhichTypesAreAwsServices() {
    Set<ContainerType> awsServices = EnumSet.of(
        ContainerType.COGNITO,
        ContainerType.DYNAMODB,
        ContainerType.LAMBDA,
        ContainerType.PARAMETER_STORE,
        ContainerType.S3,
        ContainerType.SECRETS_MANAGER,
        ContainerType.SES,
        ContainerType.SNS,
        ContainerType.SQS,
        ContainerType.STS);

    assertEquals(awsServices, ContainerType.awsServices());
    assertTrue(ContainerType.S3.isAwsService());
    assertFalse(ContainerType.POSTGRES.isAwsService());
  }

  @Test
  void shouldReturnEmptySetForNoTypes() {
    assertTrue(ContainerType.setOf().isEmpty());
  }
}
