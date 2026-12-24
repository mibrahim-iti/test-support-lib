# 3. One container type per AWS service, one container for all of them

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

The applications use several AWS services. The emulator serves every service from one container on one port. The library had the types `DYNAMODB` and
`SQS`, each handled by name in the start code and in the property code.

## Decision

Every AWS service is a `ContainerType` of its own: `DYNAMODB`, `SQS`, `S3`, `SNS`, `SECRETS_MANAGER` and `PARAMETER_STORE`. All of them are served by the
same emulator container. A type knows whether it is an AWS service, and its name is the name Spring Cloud AWS uses in its properties, as in
`spring.cloud.aws.s3.endpoint`.

## Options considered

- One type `AWS` that enables everything: simpler, but a test no longer says which services it uses, and no property is left out.
- One type per service: a test enables what it uses, like every other container.
- Both: not needed so far.

## Consequences

- Enabling a second AWS service starts no second container.
- A further service needs an enum constant, a registry method, a shortcut annotation and documentation. The start code and the property code need no change.
- The types are a declaration, not a fence: the emulator answers for every service, also for one that the test did not enable. Only the properties are
  limited to the enabled services.
- STS, SES, Cognito and Lambda were not covered when this was decided and were added later in the same way. Spring Cloud AWS configures only
  the older client of SES, so an application builds the other clients itself from `<name>.endpoint`; see the guide.
