// Spring Boot 4 manages Testcontainers 2 and JUnit 6 itself
plugins {
  java
  id("org.springframework.boot") version "4.2.1"
  id("io.spring.dependency-management") version "1.1.7"
}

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

tasks.test { systemProperty("expect.junit", "6") }
