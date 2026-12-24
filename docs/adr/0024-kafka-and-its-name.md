# 24. Kafka runs from the native image, and its annotation has a longer name

- **Status:** Accepted
- **Date:** 2026-12-24

## Context

Projects start Kafka by hand, in the way this library exists to replace. Spring for Apache Kafka has two annotations that matter here. `@EnableKafka` switches
on `@KafkaListener` and can stand on any class. `@EmbeddedKafka` runs a broker inside the test.

## Decision

- The type is `KAFKA`, the registry has `getKafka()`, and the shortcut is `@EnableKafkaContainer`.
- An annotation is named after its technology. It ends in `Container` only when Spring has an annotation with the same name. Today that is Kafka alone.
- The image is `apache/kafka-native`. It is about a quarter of the size of `apache/kafka` and starts faster. Its makers call it experimental and meant for
  development and tests, which is what it does here. A project can choose `apache/kafka` through `test-support-lib.images.kafka`.
- The library sets `spring.kafka.bootstrap-servers` and nothing else.
- The client of Kafka is not a dependency of the library. The container does not need it, and an application brings its own.

## Options considered

- `@EnableKafka`: like all others, but an IDE offers Spring's annotation next to it. With the wrong import the test compiles, no container starts, and the
  application connects to `localhost:9092`, which can be the Kafka of a developer.
- `Container` at the end of every annotation: consistent, but wrong for AWS, where fourteen services share one container, and longer for no benefit.
- No annotation, because `@EmbeddedKafka` exists: it needs Spring in practice, and it runs the version on the test classpath instead of the one in production.
- Setting `auto-offset-reset` to `earliest`: a test would wait less often, but a system property wins over the configuration of the application, so the test
  would no longer show what the application does.
- The image of Confluent: it starts in another way and needs another class of Testcontainers.

## Consequences

- One annotation has a longer name than the others.
- Projects that run the image of Confluent in production test against Apache Kafka of the same version.
