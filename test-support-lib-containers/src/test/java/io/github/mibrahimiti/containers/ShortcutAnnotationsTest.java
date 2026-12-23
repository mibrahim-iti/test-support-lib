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

import io.github.mibrahimiti.containers.annotations.EnableArtemisOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableCognitoOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableDynamodbOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableLambdaOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableParameterStoreOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnablePostgresOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableRedisOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableS3OnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableSecretsManagerOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableSesOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableSnsOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableSqsOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableStsOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.EnableValkeyOnlyTest;
import io.github.mibrahimiti.containers.annotations.EnableWireMockOnlyTest;
import io.github.mibrahimiti.containers.enums.ContainerType;

/**
 * Every container type has a shortcut annotation that enables exactly that type and can be placed on a class or on a method.
 */
class ShortcutAnnotationsTest {
  private static Stream<Arguments> shortcutAnnotations() {
    return Stream.of(
        Arguments.of(EnableArtemisOnlyTest.class, ContainerType.ARTEMIS),
        Arguments.of(EnableCognitoOnlyTest.class, ContainerType.COGNITO),
        Arguments.of(EnableDynamodbOnlyTest.class, ContainerType.DYNAMODB),
        Arguments.of(EnableLambdaOnlyTest.class, ContainerType.LAMBDA),
        Arguments.of(EnableParameterStoreOnlyTest.class, ContainerType.PARAMETER_STORE),
        Arguments.of(EnablePostgresOnlyTest.class, ContainerType.POSTGRES),
        Arguments.of(EnableRedisOnlyTest.class, ContainerType.REDIS),
        Arguments.of(EnableS3OnlyTest.class, ContainerType.S3),
        Arguments.of(EnableSecretsManagerOnlyTest.class, ContainerType.SECRETS_MANAGER),
        Arguments.of(EnableSesOnlyTest.class, ContainerType.SES),
        Arguments.of(EnableSnsOnlyTest.class, ContainerType.SNS),
        Arguments.of(EnableSqsOnlyTest.class, ContainerType.SQS),
        Arguments.of(EnableStsOnlyTest.class, ContainerType.STS),
        Arguments.of(EnableValkeyOnlyTest.class, ContainerType.VALKEY),
        Arguments.of(EnableWireMockOnlyTest.class, ContainerType.WIREMOCK));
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
