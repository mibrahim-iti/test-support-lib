package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.lang.annotation.Annotation;
import java.lang.annotation.ElementType;
import java.lang.annotation.Target;
import java.lang.reflect.Method;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.core.annotation.AnnotationUtils;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.aws.EnableCognito;
import io.github.mibrahimiti.containers.annotations.aws.EnableDynamoDb;
import io.github.mibrahimiti.containers.annotations.aws.EnableEventBridge;
import io.github.mibrahimiti.containers.annotations.aws.EnableKinesis;
import io.github.mibrahimiti.containers.annotations.aws.EnableKms;
import io.github.mibrahimiti.containers.annotations.aws.EnableLambda;
import io.github.mibrahimiti.containers.annotations.aws.EnableParameterStore;
import io.github.mibrahimiti.containers.annotations.aws.EnableS3;
import io.github.mibrahimiti.containers.annotations.aws.EnableSecretsManager;
import io.github.mibrahimiti.containers.annotations.aws.EnableSes;
import io.github.mibrahimiti.containers.annotations.aws.EnableSns;
import io.github.mibrahimiti.containers.annotations.aws.EnableSqs;
import io.github.mibrahimiti.containers.annotations.aws.EnableStepFunctions;
import io.github.mibrahimiti.containers.annotations.aws.EnableSts;
import io.github.mibrahimiti.containers.annotations.cache.EnableRedis;
import io.github.mibrahimiti.containers.annotations.cache.EnableValkey;
import io.github.mibrahimiti.containers.annotations.database.EnableMariaDb;
import io.github.mibrahimiti.containers.annotations.database.EnableMySql;
import io.github.mibrahimiti.containers.annotations.database.EnablePostgres;
import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.messaging.EnableArtemis;
import io.github.mibrahimiti.containers.annotations.messaging.EnableKafkaContainer;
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
        Arguments.of(EnableKafkaContainer.class, ContainerType.KAFKA),
        Arguments.of(EnableKinesis.class, ContainerType.KINESIS),
        Arguments.of(EnableKms.class, ContainerType.KMS),
        Arguments.of(EnableLambda.class, ContainerType.LAMBDA),
        Arguments.of(EnableMariaDb.class, ContainerType.MARIADB),
        Arguments.of(EnableMySql.class, ContainerType.MYSQL),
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

  @ParameterizedTest
  @MethodSource("shortcutAnnotations")
  void shouldLetATestNameAnImage(Class<? extends Annotation> shortcutAnnotation) throws NoSuchMethodException {
    Method image = shortcutAnnotation.getDeclaredMethod("image");

    assertEquals(String.class, image.getReturnType());
    // Without a default, every use of the annotation would have to name an image
    assertEquals("", image.getDefaultValue());
  }

  @ParameterizedTest
  @MethodSource("shortcutAnnotations")
  void shouldHaveTheAwsServicesInAPackageOfTheirOwn(Class<? extends Annotation> shortcutAnnotation, ContainerType containerType) {
    assertEquals(containerType.isAwsService(), shortcutAnnotation.getPackageName().endsWith(".annotations.aws"));
  }
}
