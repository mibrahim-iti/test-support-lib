// Google's copy of Maven Central comes first, because Maven Central refuses many requests at once from the machines of GitHub. A project of your own needs
// neither that copy nor mavenLocal(), only mavenCentral()

pluginManagement {
  repositories {
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    gradlePluginPortal()
  }
}

dependencyResolutionManagement {
  repositories {
    // The library that "mvn install" has just built
    mavenLocal {
      content { includeGroup("io.github.mibrahim-iti") }
    }
    maven("https://maven-central.storage-download.googleapis.com/maven2/")
    mavenCentral()
  }
}

rootProject.name = "gradle-consumers"

include("plain-junit", "plain-junit-5", "spring-boot-3.5", "spring-boot-3.5-platform", "spring-boot-4.2")
