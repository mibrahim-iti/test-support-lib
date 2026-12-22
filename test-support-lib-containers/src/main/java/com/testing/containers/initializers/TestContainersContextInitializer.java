package com.testing.containers.initializers;

import org.springframework.context.ApplicationContextInitializer;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.core.env.MapPropertySource;

import com.testing.containers.customizers.TestContainersPropertyBuilder;

public class TestContainersContextInitializer implements ApplicationContextInitializer<ConfigurableApplicationContext> {
  @Override
  public void initialize(ConfigurableApplicationContext applicationContext) {
    applicationContext.getEnvironment()
        .getPropertySources()
        .addFirst(new MapPropertySource(TestContainersPropertyBuilder.PROPERTY_SOURCE_NAME, TestContainersPropertyBuilder.buildProperties()));
  }
}
