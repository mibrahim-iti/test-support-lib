// What every project here has in common. The dependencies, which a project of your own copies, stand in the file of each project
subprojects {
  tasks.withType<Test>().configureEach {
    useJUnitPlatform()
    // Gradle does not hand the -D of the command line to the tests by itself. "expect." tells the tests what a run is meant to do
    systemProperties(providers.systemPropertiesPrefixedBy("test-support-lib.").get())
    systemProperties(providers.systemPropertiesPrefixedBy("expect.").get())
    // The files of the project do not say whether the containers start, so the tests run every time
    outputs.upToDateWhen { false }
    testLogging { events("passed", "skipped", "failed") }
  }
}
