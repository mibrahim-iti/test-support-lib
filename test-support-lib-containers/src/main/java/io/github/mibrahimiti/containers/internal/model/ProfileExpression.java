package io.github.mibrahimiti.containers.internal.model;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.StringTokenizer;
import java.util.function.Predicate;

import io.github.mibrahimiti.containers.internal.support.Assert;

/**
 * A condition on profiles, as Spring writes it in {@code spring.config.activate.on-profile}: a name, or names with {@code &}, {@code |}, {@code !} and
 * parentheses, such as {@code prod & !cloud}.
 */
public record ProfileExpression(String value) {
  private static final String AND = "&";
  private static final String CLOSE = ")";
  private static final String NOT = "!";
  private static final String OPEN = "(";
  private static final String OR = "|";
  private static final String SYMBOLS = OPEN + CLOSE + AND + OR + NOT;

  /**
   * @throws IllegalArgumentException when the value is not a condition, or when it has {@code &} and {@code |} without parentheses that say which goes first
   */
  public ProfileExpression {
    Assert.hasText(value, "A condition on profiles must not be empty");
    parse(value);
  }

  private static Predicate<Collection<ProfileName>> parse(String value) {
    Parser parser = new Parser(value);
    Predicate<Collection<ProfileName>> condition = parser.condition();
    parser.requireTheEnd();
    return condition;
  }

  /**
   * Tells for the profiles that are active whether the condition holds.
   */
  public Predicate<Collection<ProfileName>> asPredicate() {
    return parse(value);
  }

  @Override
  public String toString() {
    return value;
  }

  private static final class Parser {
    private int position;
    private final List<String> tokens = new ArrayList<>();
    private final String value;

    private Parser(String value) {
      this.value = value;
      StringTokenizer tokenizer = new StringTokenizer(value, SYMBOLS, true);
      while (tokenizer.hasMoreTokens()) {
        String token = tokenizer.nextToken().trim();
        if (!token.isEmpty()) {
          tokens.add(token);
        }
      }
    }

    private Predicate<Collection<ProfileName>> condition() {
      Predicate<Collection<ProfileName>> condition = operand();
      String operator = nextIs(OR) ? OR : AND;
      while (nextIs(operator)) {
        position++;
        condition = AND.equals(operator) ? condition.and(operand()) : condition.or(operand());
      }
      return condition;
    }

    private IllegalArgumentException malformed() {
      return new IllegalArgumentException("\"%s\" is not a condition on profiles".formatted(value));
    }

    private boolean nextIs(String token) {
      return position < tokens.size() && tokens.get(position).equals(token);
    }

    private Predicate<Collection<ProfileName>> operand() {
      if (position == tokens.size()) {
        throw malformed();
      }
      String token = tokens.get(position++);
      return switch (token) {
        case NOT -> operand().negate();
        case OPEN -> {
          Predicate<Collection<ProfileName>> condition = condition();
          if (!nextIs(CLOSE)) {
            throw malformed();
          }
          position++;
          yield condition;
        }
        case AND, OR, CLOSE -> throw malformed();
        default -> {
          ProfileName profile = new ProfileName(token);
          yield profiles -> profiles.contains(profile);
        }
      };
    }

    private void requireTheEnd() {
      if (position < tokens.size()) {
        throw malformed();
      }
    }
  }
}
