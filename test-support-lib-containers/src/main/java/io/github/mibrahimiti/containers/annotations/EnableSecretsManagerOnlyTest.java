package io.github.mibrahimiti.containers.annotations;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import io.github.mibrahimiti.containers.enums.ContainerType;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE, ElementType.METHOD})
@EnableTestContainers({ContainerType.SECRETS_MANAGER})
public @interface EnableSecretsManagerOnlyTest {
}
