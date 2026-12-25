// Spring Boot 3.5 with the plugin for dependency management, the way start.spring.io sets a project up
plugins {
  java
  id("org.springframework.boot") version "3.5.16"
  id("io.spring.dependency-management") version "1.1.7"
}

// Spring Boot 3.5 manages Testcontainers 1, and the library needs Testcontainers 2
extra["testcontainers.version"] = "2.0.3"

dependencies {
  implementation("org.springframework.boot:spring-boot-starter-jdbc")
  runtimeOnly("org.postgresql:postgresql")

  testImplementation("org.springframework.boot:spring-boot-starter-test")
  testImplementation("io.github.mibrahim-iti:test-support-lib-containers:${property("testSupportLibVersion")}")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

sourceSets {
  main { java.srcDir("../spring/src/main/java") }
  test { java.srcDir("../spring/src/test/java") }
}

tasks.test { systemProperty("expect.junit", "5") }
