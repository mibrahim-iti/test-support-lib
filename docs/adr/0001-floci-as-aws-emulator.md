# 1. Floci is the AWS emulator

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

The library started DynamoDB and SQS on LocalStack. LocalStack images newer than 4.14.0 do not start without an auth token, so the library was frozen on
that version, and its free edition has no Cognito and no SES. The library must use free licences only.

## Decision

The AWS services are served by [Floci](https://github.com/floci-io/floci), pinned to a fixed version in `ContainerImage`.

## Options considered

| Option            | Licence and cost                         | Result of the comparison                                        |
|-------------------|------------------------------------------|-----------------------------------------------------------------|
| LocalStack 4.14.0 | Free, but frozen at this version         | 75 of 80; no Cognito, no SES v2, S3 multipart and streams fail  |
| Floci             | MIT, no account                          | 79 of 80; lightest and fastest to start                         |
| MiniStack         | MIT, no account                          | 79 of 80; accepts a DynamoDB expression that AWS rejects        |
| AWS Emulator      | Free, no published image                 | 79 of 80; enforces IAM, heaviest, the image must be built       |

## Consequences

- Floci does not enforce IAM. A missing queue policy or a wrong trust policy passes in these tests and fails on AWS.
- Floci is a young project that changes fast, so Renovate proposes its updates and never merges them by itself (see ADR 6).
- AWS Emulator stays an option for a later opt-in, for services that want permission checks.
- Replacing LocalStack changed the type that `ContainerRegistry.getDynamoDb()` and `getSqs()` return (see ADR 2).

## Evidence

The comparison ran the same 80 operations against all four emulators on 22 December 2026. It covers S3, SQS, SNS, DynamoDB, Secrets Manager, Parameter
Store, STS, SES v2, Cognito and Lambda. It lives on the branch `aws-backend-comparison`, which is kept for later comparisons and is not merged.

| Emulator          | Passed | Memory after start | Image size |
|-------------------|--------|--------------------|------------|
| Floci             | 79     | 28 MiB             | 101 MB     |
| MiniStack         | 79     | 38 MiB             | 75 MB      |
| AWS Emulator      | 79     | 234 MiB            | 487 MB     |
| LocalStack 4.14.0 | 75     | 96 MiB             | 457 MB     |

Limits: one run, Floci and MiniStack on their `latest` tag, one or two operations each for STS, SES, Cognito and Lambda. Running a Lambda function was
not tested.
