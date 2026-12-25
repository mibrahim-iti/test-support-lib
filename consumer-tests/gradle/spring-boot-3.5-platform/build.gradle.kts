import org.springframework.boot.gradle.plugin.SpringBootPlugin

// Spring Boot 3.5 with the platforms of Gradle. Gradle takes the highest version, so Testcontainers 2 and JUnit 6 of the library win by themselves
plugins {
  java
  id("org.springframework.boot") version "3.5.16"
}

dependencies {
  implementation(platform(SpringBootPlugin.BOM_COORDINATES))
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
