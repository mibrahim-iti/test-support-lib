package io.github.mibrahimiti.containers;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

import io.github.mibrahimiti.containers.annotations.EnableTestContainers;
import io.github.mibrahimiti.containers.annotations.WireMockConfig;
import io.github.mibrahimiti.containers.enums.ContainerType;
import io.github.mibrahimiti.containers.registry.AnnotationConfigRegistry;
import io.github.mibrahimiti.containers.registry.ContainerRegistry;

@SpringBootTest
@EnableTestContainers(value = {ContainerType.WIREMOCK},
    wireMockConfig = {
        @WireMockConfig(path = "/api/test1"),
        @WireMockConfig(path = "/api/test2", status = 404)
    }
)
class WireMockContainersIntegrationTest {
  @Test
  void shouldVerifyRequests() {
    TestHttpClient client = new TestHttpClient();

    int status1 = client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/test1");
    int status2 = client.getStatus(ContainerRegistry.getWireMock().getBaseUrl() + "/api/test2");

    assertEquals(200, status1);
    assertEquals(404, status2);
    AnnotationConfigRegistry.verifyRequests();
  }
}
