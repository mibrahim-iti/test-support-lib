package io.github.mibrahimiti.containers;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.github.mibrahimiti.containers.annotations.http.EnableWireMock;
import io.github.mibrahimiti.containers.annotations.http.WireMockStub;

/**
 * {@code @WebMvcTest} with a controller that calls a remote service: the container stands in for that service, and the controller finds its address in the
 * property of the library.
 */
@WebMvcTest(WebMvcSliceIntegrationTest.GreetingController.class)
@EnableWireMock
@WireMockStub(path = "/api/greeting", status = 202)
@Import(WebMvcSliceIntegrationTest.GreetingController.class)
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
   * Spring does not look for components inside a test class, so the test imports this controller. The one of an application is found without that.
   */
  @RestController
  static class GreetingController {
    private final String remoteService;

    GreetingController(@Value("${wiremock.server.base-url}") String remoteService) {
      this.remoteService = remoteService;
    }

    @GetMapping("/greeting")
    String greeting() {
      return "The remote service answered " + new TestHttpClient().getStatus(remoteService + "/api/greeting");
    }
  }
}
