# 26. NullAway checks null at compile time

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

No method of the library returns `null`, every public method checks its input, and every package has `@NullMarked`. `CodeRulesTest` checks the shape of
that: the annotation is there and the checks exist. It cannot see a value that may be missing on its way through the code, such as the result of `Map.get`
that goes straight into another method.

## Decision

- NullAway runs when the library is compiled, and a finding fails the build. It is a plugin of Error Prone; no other check of Error Prone is switched on.
- It runs in its JSpecify mode, which also looks at generics and arrays, and it takes the `@Nullable` of other libraries into account.
- It runs on Java 22 and newer, because the JSpecify mode needs the compiler of such a JDK. On Java 17 the library compiles without the check. The jobs on
  Java 25 have it, so a pull request always passes it.
- It checks the library and not its tests, which pass `null` on purpose.
- IntelliJ does not get the options, because its own compiler cannot use them. Maven does the check, also when it is started from IntelliJ.
- The build puts a mistake into the code once and expects the check to find it.

## Options considered

- Only `CodeRulesTest`: it stays, because it checks what NullAway does not, such as the use of `Assert`.
- SpotBugs: it runs already and finds some cases, but it does not know the annotations of JSpecify well.
- The Checker Framework: more exact, but it asks for many more annotations.
- All checks of Error Prone: useful, but another decision, and part of it is what SpotBugs does.

## Consequences

- The licences are free: NullAway has the MIT licence, Error Prone the Apache License 2.0. Both are needed to compile only and do not reach a project that
  uses the library.
- A developer on Java 17 or 21 sees a finding only on GitHub.
- The JSpecify mode is still being developed. A new version of NullAway can report something new, so its updates wait for a person: its version starts
  with 0.
