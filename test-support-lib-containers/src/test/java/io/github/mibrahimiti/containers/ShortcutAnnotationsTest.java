package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.annotation.AnnotationUtils;

import io.github.mibrahimiti.containers.annotations.EnableArtemis;
import io.github.mibrahimiti.containers.annotations.EnableCognito;
import io.github.mibrahimiti.containers.annotations.EnableDynamoDb;
import io.github.mibrahimiti.containers.annotations.EnableEventBridge;
import io.github.mibrahimiti.containers.annotations.EnableKinesis;
import io.github.mibrahimiti.containers.annotations.EnableKms;
import io.github.mibrahimiti.containers.annotations.EnableLambda;
import io.github.mibrahimiti.containers.annotations.EnableParameterStore;
import io.github.mibrahimiti.containers.annotations.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.EnableRedis;
import io.github.mibrahimiti.containers.annotations.EnableS3;
import io.github.mibrahimiti.containers.annotations.EnableSecretsManager;
import io.github.mibrahimiti.containers.annotations.EnableSes;
import io.github.mibrahimiti.containers.annotations.EnableSns;
import io.github.mibrahimiti.containers.annotations.EnableSqs;
import io.github.mibrahimiti.containers.annotations.EnableStepFunctions;
import io.github.mibrahimiti.containers.annotations.EnableSts;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.EnableValkey;
import io.github.mibrahimiti.containers.annotations.EnableWireMock;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Every container type has a shortcut annotation that enables exactly that type and can be placed on a class or on a method.
 */
class ShortcutAnnotationsTest {
  private static Stream<Arguments> shortcutAnnotations() {
    return Stream.of(
        Arguments.of(EnableArtemis.class, ContainerType.ARTEMIS),
        Arguments.of(EnableCognito.class, ContainerType.COGNITO),
        Arguments.of(EnableDynamoDb.class, ContainerType.DYNAMODB),
        Arguments.of(EnableEventBridge.class, ContainerType.EVENTBRIDGE),
        Arguments.of(EnableKinesis.class, ContainerType.KINESIS),
        Arguments.of(EnableKms.class, ContainerType.KMS),
        Arguments.of(EnableLambda.class, ContainerType.LAMBDA),
        Arguments.of(EnableParameterStore.class, ContainerType.PARAMETER_STORE),
        Arguments.of(EnablePostgres.class, ContainerType.POSTGRES),
        Arguments.of(EnableRedis.class, ContainerType.REDIS),
        Arguments.of(EnableS3.class, ContainerType.S3),
        Arguments.of(EnableSecretsManager.class, ContainerType.SECRETS_MANAGER),
        Arguments.of(EnableSes.class, ContainerType.SES),
        Arguments.of(EnableSns.class, ContainerType.SNS),
        Arguments.of(EnableSqs.class, ContainerType.SQS),
        Arguments.of(EnableStepFunctions.class, ContainerType.STEP_FUNCTIONS),
        Arguments.of(EnableSts.class, ContainerType.STS),
        Arguments.of(EnableValkey.class, ContainerType.VALKEY),
        Arguments.of(EnableWireMock.class, ContainerType.WIREMOCK));
  }

  @ParameterizedTest
  @MethodSource("shortcutAnnotations")
  void shouldEnableExactlyItsContainerTypeOnClassesAndMethods(Class<? extends Annotation> shortcutAnnotation, ContainerType containerType) {
    EnableTestContainers enableTestContainers = AnnotationUtils.findAnnotation(shortcutAnnotation, EnableTestContainers.class);
    Target target = shortcutAnnotation.getAnnotation(Target.class);

    assertNotNull(enableTestContainers);
    assertArrayEquals(new ContainerType[] {containerType}, enableTestContainers.value());
    assertNotNull(target);
    assertArrayEquals(new ElementType[] {ElementType.TYPE, ElementType.METHOD}, target.value());
  }
}
