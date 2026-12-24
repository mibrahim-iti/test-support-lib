package io.github.mibrahimiti.containers.internal.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.test.context.ActiveProfiles;

import io.github.mibrahimiti.containers.internal.model.ProfileName;

/**
 * The library reads the files of the application before Spring does, in the order of Spring Boot.
 */
class ApplicationFilesTest {
  private static final String POSTGRES = "test-support-lib.images.postgres";

  @TempDir
  private Path resources;

  private static List<ProfileName> names(String... profiles) {
    return Stream.of(profiles).map(ProfileName::new).toList();
  }

  private @Nullable String postgresOf(String... profiles) throws IOException {
    try (URLClassLoader classpath = new URLClassLoader(new URL[] {resources.toUri().toURL()}, null)) {
      return ApplicationFiles.read(classpath, names(profiles), List.of()).getProperty(POSTGRES);
    }
  }

  private void write(String file, String... lines) throws IOException {
    Files.write(resources.resolve(file), List.of(lines));
  }

  @Test
  void shouldFindTheProfilesOfATest() throws NoSuchMethodException {
    assertEquals(names("test"), ApplicationFiles.profilesOf(Base.class));
    assertEquals(names("test", "old"), ApplicationFiles.profilesOf(AddsAProfile.class));
    assertEquals(names("test"), ApplicationFiles.profilesOf(HasTheAnnotationOfTheTeam.class));
    assertEquals(names("new"), ApplicationFiles.profilesOf(ReplacesTheProfiles.class));
    assertEquals(names("test"), ApplicationFiles.profilesOf(Base.class.getDeclaredMethod("test")));
    assertEquals(names(), ApplicationFiles.profilesOf(ApplicationFilesTest.class));
  }

  @Test
  void shouldLeaveOutAFileItCannotRead() throws IOException {
    write("application.yaml", "version: @project.version@", POSTGRES + ": postgres:17.5-alpine");

    assertNull(postgresOf());
  }

  @Test
  void shouldLetTheFileOfAProfileWin() throws IOException {
    write("application.properties", POSTGRES + "=postgres:17.5-alpine");
    write("application-test.yaml", POSTGRES + ": postgres:16.9-alpine");
    write("application-old.yml", POSTGRES + ": postgres:15.10-alpine");

    assertEquals("postgres:17.5-alpine", postgresOf());
    assertEquals("postgres:17.5-alpine", postgresOf("other"));
    assertEquals("postgres:16.9-alpine", postgresOf("test"));
    assertEquals("postgres:15.10-alpine", postgresOf("test", "old"));
  }

  @Test
  void shouldLetThePropertiesFileWin() throws IOException {
    write("application.yml", POSTGRES + ": postgres:15.10-alpine");
    write("application.properties", POSTGRES + "=postgres:17.5-alpine");

    assertEquals("postgres:17.5-alpine", postgresOf());
  }

  @Test
  void shouldReadNothingWithoutAFile() throws IOException {
    assertNull(postgresOf("test"));
    assertTrue(ApplicationFiles.ofTheTestClasspath(names("test")).isEmpty());
  }

  @Test
  void shouldTakeADocumentWithAnEmptyCondition() throws IOException {
    write("application.yaml", "spring.config.activate.on-profile:", POSTGRES + ": postgres:17.5-alpine");

    assertEquals("postgres:17.5-alpine", postgresOf());
  }

  @Test
  void shouldTakeADocumentOnlyWhenItsConditionHolds() throws IOException {
    write("application.yaml", POSTGRES + ": postgres:17.5-alpine", "---",
        "spring.config.activate.on-profile: old & !new", POSTGRES + ": postgres:15.10-alpine", "---",
        "spring.config.activate.on-cloud-platform: kubernetes", POSTGRES + ": postgres:16.9-alpine");

    assertEquals("postgres:17.5-alpine", postgresOf());
    assertEquals("postgres:15.10-alpine", postgresOf("old"));
    assertEquals("postgres:17.5-alpine", postgresOf("old", "new"));
  }

  @Test
  void shouldTakeTheMembersOfAProfileGroup() throws IOException {
    write("application.yaml", "spring.profiles.group.test: [database, messaging]");
    write("application-test.yaml", POSTGRES + ": postgres:17.5-alpine");
    write("application-database.yaml", POSTGRES + ": postgres:16.9-alpine");

    assertEquals("postgres:16.9-alpine", postgresOf("test"));
    assertNull(postgresOf());
  }

  @Test
  void shouldTakeTheProfileThatTheApplicationHasByDefault() throws IOException {
    write("application.yaml", "spring.profiles.default: test");
    write("application-test.yaml", POSTGRES + ": postgres:16.9-alpine");

    assertEquals("postgres:16.9-alpine", postgresOf());
    assertNull(postgresOf("other"));
  }

  @Test
  void shouldTakeTheProfileThatTheApplicationIncludes() throws IOException {
    write("application.properties", "spring.profiles.include=test");
    write("application-test.yaml", POSTGRES + ": postgres:16.9-alpine");
    write("application-old.yaml", POSTGRES + ": postgres:15.10-alpine");

    assertEquals("postgres:16.9-alpine", postgresOf());
    // An active profile wins over an included one
    assertEquals("postgres:15.10-alpine", postgresOf("old"));
  }

  @Test
  void shouldTakeTheProfileThatTheApplicationActivates() throws IOException {
    write("application.yaml", "spring.profiles.active: test");
    write("application-test.yaml", POSTGRES + ": postgres:16.9-alpine");

    assertEquals("postgres:16.9-alpine", postgresOf());
    assertNull(postgresOf("other"));
  }

  @ActiveProfiles("test")
  static class Base {
    void test() {
    }
  }

  @ActiveProfiles("old")
  static class AddsAProfile extends Base {
  }

  @ActiveProfiles("test")
  @Retention(RetentionPolicy.RUNTIME)
  @interface IntegrationTestOfTheTeam {
  }

  @IntegrationTestOfTheTeam
  static class HasTheAnnotationOfTheTeam {
  }

  @ActiveProfiles(profiles = "new", inheritProfiles = false)
  static class ReplacesTheProfiles extends Base {
  }
}
