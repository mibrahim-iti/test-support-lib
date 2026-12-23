package com.example.consumer.spring;

import org.junit.jupiter.api.TestInstance;

/**
 * One of the two classes that run {@link FreshContainersCheck} with one test instance for the whole class. Spring then builds the application context before
 * any listener has run, and the class still has to get a new container.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class FreshContainersPerClassSecondIntegrationTest extends FreshContainersCheck {
}
