package io.github.mibrahimiti.containers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.core.env.Environment;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.mibrahimiti.containers.annotations.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.WireMockStub;

/**
 * {@code @WebMvcTest} with a controller that calls a remote service: the container stands in for that service, and the controller finds its address in the
 * property of the library.
 */
@WebMvcTest(WebMvcSliceIntegrationTest.GreetingController.class)
@EnableWireMock
@WireMockStub(path = "/api/greeting", status = 202)
class WebMvcSliceIntegrationTest {
  @Autowired
  private MockMvc mockMvc;

  @Test
  void shouldReachTheContainerFromTheController() throws Exception {
    mockMvc.perform(get("/greeting")).andExpect(status().isOk()).andExpect(content().string("The remote service answered 202"));
  }

  @Test
  @WireMockStub(path = "/api/greeting", status = 503)
  void shouldSeeTheStubOfTheMethod() throws Exception {
    mockMvc.perform(get("/greeting")).andExpect(status().isOk()).andExpect(content().string("The remote service answered 503"));
  }

  /**
   * The other Spring tests of this package find this controller too, so it asks for the address of the container only when it is called.
   */
  @RestController
  static class GreetingController {
    private final Environment environment;

    GreetingController(Environment environment) {
      this.environment = environment;
    }

    @GetMapping("/greeting")
    String greeting() {
      return "The remote service answered " + new TestHttpClient().getStatus(environment.getRequiredProperty("wiremock.server.base-url") + "/api/greeting");
    }
  }
}
