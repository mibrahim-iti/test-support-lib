# 2. The emulator container is named after its role

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

`ContainerRegistry.getDynamoDb()` and `getSqs()` returned `LocalStackContainer`. Replacing LocalStack therefore broke every caller, although callers only
need an endpoint, a region and credentials.

## Decision

The class is `AwsEmulatorContainer`. It names no product. It offers `getEndpoint()`, `getRegion()`, `getAccessKey()` and `getSecretKey()`, the same method
names `LocalStackContainer` had.

## Options considered

- `FlociContainer` or `FlociAwsEmulatorContainer`: says what runs, but the next change of emulator would break callers again.
- `AwsEmulatorContainer`: callers depend on what the container provides.

## Consequences

- A later change of emulator changes `ContainerImage` and the inside of this class, and nothing for the services that use the library.
- The class still holds two details that Floci, MiniStack and LocalStack share: port 4566 and the health path `/_localstack/health`. AWS Emulator differs
  in both, so a move to it needs changes inside the class.
- If the library ever offers two emulators side by side, this type becomes the common type and the products become implementations behind it.
