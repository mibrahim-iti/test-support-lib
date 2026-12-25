# 32. Kept containers keep the AWS credentials

- **Status:** Accepted
- **Date:** 2026-12-25

## Context

With [kept containers](0013-kept-containers.md) the application of an earlier test class keeps running, but the library put every system property back when the
class ended. Version 2 of the AWS SDK looks for its credentials with every request. A client that the application had built itself therefore failed between two
classes, and during a whole class without an AWS service: a listener stopped getting messages. On a machine with real credentials a new client would have
used those.

A test showed it before anything was changed: a client from before the end of the class failed with "Unable to load credentials", a new one with "Unable to load
region". Spring Cloud AWS is not affected, because its clients take the credentials from the application context.

## Decision

With kept containers, `aws.accessKeyId`, `aws.secretAccessKey`, `aws.secretKey` and `aws.region` stay when a class ends, and go when all containers stop. Every
other property is put back as before, above all the addresses. Without kept containers nothing changes.

## Options considered

- Keep every property: a class would see the addresses of containers it never asked for.
- Put them back only when the next class starts: a class without an AWS service would still break the application that runs next to it.
- Leave it and tell people to give their clients the credentials: the library promises that a client needs only the endpoint.

## Consequences

- A later class without an AWS service sees the credentials and the region of the tests. They are test values, so a client that talks to real AWS by mistake is
  refused.
- A test run that keeps containers and also calls real AWS on purpose has to give that client its credentials itself.
