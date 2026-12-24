// A project without Spring. The library brings JUnit 6
plugins { java }

dependencies {
  testImplementation("io.github.mibrahim-iti:test-support-lib-containers:${property("testSupportLibVersion")}")
  testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

sourceSets {
  test { java.srcDir("../plain/src/test/java") }
}

tasks.test { systemProperty("expect.junit", "6") }
