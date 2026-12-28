package io.github.mibrahimiti.containers.internal.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrowsExactly;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.core.env.Profiles;

/**
 * The library reads the conditions of Spring itself, because a project without Spring has nothing that does. The answers of Spring are the expected ones.
 */
class ProfileExpressionTest {
  private static final List<Set<String>> ACTIVE = List.of(Set.of(), Set.of("a"), Set.of("b"), Set.of("c"), Set.of("a", "b"), Set.of("a", "c"), Set.of("b", "c"),
      Set.of("a", "b", "c"));

  @ParameterizedTest
  @ValueSource(strings = {"a", " a ", "!a", "!!a", "a & b", "a&b&c", "a | b", "a | b | c", "a & !b", "!a & !b", "!(a & b)", "!(a | b) & c", "(a & b) | c",
      "a & (b | c)", "(a | b) & !(b & c)", "((a))", "a-b", "a b"})
  void shouldAnswerLikeSpring(String expression) {
    for (Set<String> active : ACTIVE) {
      List<ProfileName> profiles = active.stream().map(ProfileName::new).toList();

      assertEquals(Profiles.of(expression).matches(active::contains), new ProfileExpression(expression).asPredicate().test(profiles),
          () -> "with %s".formatted(active));
    }
  }

  @ParameterizedTest
  @ValueSource(strings = {"", " ", "()", "a & b | c", "a | b & c", "&", "!", "& a", "a &", "(a", "a)", "a ! b", "a (b)"})
  void shouldRejectWhatIsNotACondition(String expression) {
    assertThrowsExactly(IllegalArgumentException.class, () -> new ProfileExpression(expression));
  }
}
