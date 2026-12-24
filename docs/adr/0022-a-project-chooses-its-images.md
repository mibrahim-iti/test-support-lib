# 22. A project can choose its image versions

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

[Record 6](0006-pinned-images-and-renovate.md) pins every image, and until now only the library could change one. Projects run different versions in
production: PostgreSQL 14, 15 and 17 are all common, while the library runs 18. A test against another major version than production can miss a problem or
report one that does not exist. Some companies also allow only images from a registry of their own.

## Decision

- A setting per image, `test-support-lib.images.<name>`, counts for the whole project. The value is the full image with its version.
- `@EnablePostgres(image = "...")` names an image for one test and wins over the setting. PostgreSQL is where versions differ most between projects; the other
  annotations can get the same element later without breaking anything.
- The images of the library stay the default, and they are the only ones the library is tested with.
- An image without a version and an unknown name under `test-support-lib.images` fail the test with a message.
- One kept container per type stays the rule of [record 13](0013-kept-containers.md). A class that asks for another version replaces the kept container, the
  way `@FreshContainers` does, together with the Spring contexts that were built with it.
- The image named on an annotation is part of the key of Spring's context cache.

The setting comes from a system property, from the file of an active profile, from `application.yaml` or from a file of the library. Unlike `test-support-lib.keep-containers`, which is needed
when a class ends, an image is needed before the application context exists, because the context is built with the address of the container. So the library
reads these files itself, only for this setting. It finds the profiles in `@ActiveProfiles`, which wins as it does in Spring, or in
`spring.profiles.active`, and adds included profiles and groups. It does not know imports and placeholders. Once Spring has read its configuration, the library compares: an
image that Spring sees and the container does not run fails the test.

## Options considered

- Only a file of the library: simpler, but a Spring project expects its settings in `application.yaml`. Record 13 refused to read that file because the
  library would disagree with Spring for profiles and imports. The comparison turns such a disagreement into a message instead of a wrong version.
- Starting the containers later, when Spring has read its configuration: `@DynamicPropertySource` methods need the containers, and could run before them.
- Letting Spring Boot read the files early: it would know everything, but also follow imports such as `aws-secretsmanager:`, which need the emulator that
  has not started yet.
- Only the version instead of the full image: shorter, but no other registry and no variant such as `alpine`.
- An `image` on `@EnableTestContainers`: it lists several types, so it would not say which of them the image is for.
- Keeping one container per version: no restart when versions alternate, but every place that finds a container by its type would need the version too. It
  can follow when projects need it.

## Consequences

- Renovate of the library does not see the versions a project chooses. The project keeps them up to date itself.
- The names in `ContainerImage` became part of what users rely on.
- The build proves the setting and the annotation with PostgreSQL 15 and 17. Other images go through the same code and are not run in other versions.
