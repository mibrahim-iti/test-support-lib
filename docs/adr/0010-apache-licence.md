# 10. The licence stays Apache 2.0

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

The library must be free to use, commercially and not. It is published under Apache 2.0. MIT was considered as a simpler alternative.

## Decision

The library stays under Apache 2.0.

## Options considered

|                                 | Apache 2.0                                          | MIT                   |
|---------------------------------|-----------------------------------------------------|-----------------------|
| Commercial and private use      | Allowed                                             | Allowed               |
| Patent grant from contributors  | Explicit                                            | Not mentioned         |
| What a redistributor must do    | Keep the licence and notices, mark changed files    | Keep the licence text |

## Consequences

- Users get an explicit patent licence from every contributor, which makes adoption inside a company easier.
- It is the licence of the ecosystem the library sits in: Spring, WireMock and the AWS SDK.
- A redistributor has slightly more to do than under MIT.
- This is a record of a choice, not legal advice.
