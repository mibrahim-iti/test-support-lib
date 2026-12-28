package io.github.mibrahimiti.containers.internal.services;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.net.URL;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

import io.github.mibrahimiti.containers.internal.model.ProfileExpression;
import io.github.mibrahimiti.containers.internal.model.ProfileName;
import io.github.mibrahimiti.containers.internal.support.Assert;
import io.github.mibrahimiti.containers.internal.support.Classpath;

/**
 * Reads {@code application.yaml} and the files of the active profiles, such as {@code application-test.yaml}, from the root of the test classpath, for a
 * setting that is needed before Spring does so. It follows the order of Spring Boot, but it knows no imports or placeholders. That is Spring's
 * work, and {@link DockerContainersManager#rejectOtherImagesOf} compares the two once Spring has read everything.
 */
final class ApplicationFiles {
  private static final String ACTIVE_PROFILES = "spring.profiles.active";
  private static final String ACTIVE_PROFILES_VARIABLE = "SPRING_PROFILES_ACTIVE";
  private static final String CONDITION = "spring.config.activate.";
  private static final String CONDITION_ON_PROFILE = CONDITION + "on-profile";
  private static final String DEFAULT_PROFILES = "spring.profiles.default";
  // When more than one file exists, a later one wins for a setting that both have
  private static final String[] EXTENSIONS = {".yaml", ".yml", ".properties"};
  private static final String INCLUDED_PROFILES = "spring.profiles.include";
  private static final String INCLUDED_PROFILES_VARIABLE = "SPRING_PROFILES_INCLUDE";
  private static final String PROFILE_GROUP = "spring.profiles.group.";
  private static final boolean SPRING_TEST_IS_PRESENT =
      Classpath.has("org.springframework.test.context.ActiveProfiles", ApplicationFiles.class.getClassLoader());
  private static final Map<List<List<ProfileName>>, Properties> settingsByProfiles = new ConcurrentHashMap<>();

  private ApplicationFiles() {
    throw new IllegalStateException("You must not instantiate that class");
  }

  /**
   * What the files of the test classpath say.
   *
   * @param profilesOfTest the profiles that the test names itself. They win over {@code spring.profiles.active}, as in Spring
   */
  static Properties ofTheTestClasspath(List<ProfileName> profilesOfTest) {
    Assert.notNull(profilesOfTest, "profilesOfTest must not be null");

    List<ProfileName> active = profilesOfTest.isEmpty() ? fromSystem(ACTIVE_PROFILES, ACTIVE_PROFILES_VARIABLE) : List.copyOf(profilesOfTest);
    List<ProfileName> included = fromSystem(INCLUDED_PROFILES, INCLUDED_PROFILES_VARIABLE);
    return settingsByProfiles.computeIfAbsent(List.of(active, included), requested -> read(ApplicationFiles.class.getClassLoader(), active, included));
  }

  /**
   * The profiles that a test class, or the class of a test method, names with {@code @ActiveProfiles}.
   */
  static List<ProfileName> profilesOf(AnnotatedElement testClassOrMethod) {
    Assert.notNull(testClassOrMethod, "testClassOrMethod must not be null");

    if (!SPRING_TEST_IS_PRESENT) {
      return List.of();
    }
    return ActiveProfilesAnnotations.of(testClassOrMethod instanceof Method method ? method.getDeclaringClass() : (Class<?>) testClassOrMethod);
  }

  /**
   * Reads the files. Without an active profile, the ones that {@code application.yaml} activates count. The files can include more profiles, and a profile can
   * stand for a group of them.
   */
  static Properties read(ClassLoader classpath, List<ProfileName> activeProfiles, List<ProfileName> includedProfiles) {
    Assert.notNull(classpath, "classpath must not be null");
    Assert.notNull(activeProfiles, "activeProfiles must not be null");
    Assert.notNull(includedProfiles, "includedProfiles must not be null");

    Properties ofEveryProfile = readAll(classpath, "application", List.of());
    List<ProfileName> profiles = profiles(ofEveryProfile, activeProfiles, includedProfiles);

    Properties settings = readAll(classpath, "application", profiles);
    for (ProfileName profile : profiles) {
      settings.putAll(readAll(classpath, "application-%s".formatted(profile), profiles));
    }
    return settings;
  }

  private static void addWithGroup(ProfileName profile, Properties settings, Set<ProfileName> profiles) {
    if (profiles.add(profile)) {
      profilesIn(settings.getProperty(PROFILE_GROUP + profile, "")).forEach(member -> addWithGroup(member, settings, profiles));
    }
  }

  /**
   * Whether Spring Boot takes a document of a file. Any other condition than the one on profiles, such as a cloud platform, does not hold for a test.
   */
  private static boolean counts(Properties document, List<ProfileName> profiles) {
    if (document.stringPropertyNames().stream().anyMatch(name -> name.startsWith(CONDITION) && !name.equals(CONDITION_ON_PROFILE))) {
      return false;
    }
    List<ProfileExpression> conditions = split(document.getProperty(CONDITION_ON_PROFILE, "")).map(ProfileExpression::new).toList();
    // An empty condition holds, as in Spring Boot
    return conditions.isEmpty() || conditions.stream().anyMatch(condition -> condition.asPredicate().test(profiles));
  }

  private static List<ProfileName> fromSystem(String property, String environmentVariable) {
    return profilesIn(System.getProperty(property, System.getenv().getOrDefault(environmentVariable, "")));
  }

  /**
   * The profiles in the order of Spring Boot, where a later one wins: first the included ones, then the active ones, each followed by its group.
   */
  private static List<ProfileName> profiles(Properties settings, List<ProfileName> activeProfiles, List<ProfileName> includedProfiles) {
    List<ProfileName> named = new ArrayList<>(includedProfiles);
    named.addAll(profilesIn(settings.getProperty(INCLUDED_PROFILES, "")));
    named.addAll(activeProfiles.isEmpty() ? profilesIn(settings.getProperty(ACTIVE_PROFILES, "")) : activeProfiles);

    Set<ProfileName> profiles = new LinkedHashSet<>();
    named.forEach(profile -> addWithGroup(profile, settings, profiles));
    return profiles.isEmpty() ? profilesIn(settings.getProperty(DEFAULT_PROFILES, "default")) : List.copyOf(profiles);
  }

  private static List<ProfileName> profilesIn(String commaSeparated) {
    return split(commaSeparated).map(ProfileName::new).toList();
  }

  private static Properties readAll(ClassLoader classpath, String name, List<ProfileName> profiles) {
    Properties settings = new Properties();
    for (String extension : EXTENSIONS) {
      URL location = classpath.getResource(name + extension);
      if (location != null) {
        settings.putAll(readOrEmpty(location, profiles));
      }
    }
    return settings;
  }

  /**
   * A file that cannot be read is left out: it belongs to the application, and a test without Spring may never have needed it.
   */
  private static Properties readOrEmpty(URL location, List<ProfileName> profiles) {
    try {
      if (!location.getPath().endsWith(".properties")) {
        return YamlSettings.read(location, document -> counts(document, profiles));
      }
      Properties settings = LibrarySettings.readProperties(location);
      return counts(settings, profiles) ? settings : new Properties();
    } catch (RuntimeException unreadable) {
      return new Properties();
    }
  }

  private static Stream<String> split(String commaSeparated) {
    return Arrays.stream(commaSeparated.split(",")).map(String::trim).filter(part -> !part.isEmpty());
  }
}
