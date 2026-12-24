// What every project here has in common. The dependencies, which a project of your own copies, stand in the file of each project
subprojects {
  tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Gradle does not hand the -D of the command line to the tests by itself
    systemProperties(providers.systemPropertiesPrefixedBy("test-support-lib.").get())
    // What the run is meant to do. It comes in another way than the settings, so that settings which do not arrive fail the tests
    systemProperty("expect.kept", providers.gradleProperty("expectKept").getOrElse("false"))
    // The files of the project do not say whether the containers start, so the tests run every time
    outputs.upToDateWhen { false }
    testLogging { events("passed", "skipped", "failed") }
  }
}
