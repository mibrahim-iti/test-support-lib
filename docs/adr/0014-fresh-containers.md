# 14. A test class can ask for fresh containers

- **Status:** Accepted
- **Date:** 2026-12-22

## Context

With kept containers ([record 13](0013-kept-containers.md)) data stays between test classes, and the library resets only WireMock. Most tests can live
with that by cleaning up or by using their own names. Some cannot: a test of an import job that counts all rows, a test that expects an empty queue.
They need a way to start from nothing that does not depend on what other classes did.

## Decision

A class, or a method that enables its own containers, carries `@FreshContainers`. Before it runs, the kept container of every type it asks for is
stopped and a new one is started.

A Spring application context that was built with a replaced container holds an address that no longer exists. The library therefore remembers every
Spring test class whose context stayed in the cache, with the container types that ran for it, and discards the contexts of the classes that ran with
a replaced type. They close before the container stops.

A container that is in use at that moment, by the class around a `@Nested` class, is not replaced.

## Options considered

- Reset the data instead of the container: there is no reset for every type. Truncating tables under a cached context breaks services that migrate at
  start; whether the emulator can be reset was not looked into. A new container is the one reset that is the same for every type and cannot miss anything.
- An attribute on `@EnableTestContainers`: the shortcut annotations could not carry it.
- Discard every cached context when a container is replaced: simple, and it throws away the contexts of classes that never used that container.
- Stop the fresh containers again after the class: the next class would start new ones for no reason; a class that wants untouched containers says so
  itself.

## Consequences

- The cost is visible and local: one container start, and one context start for each configuration that used the replaced container.
- Fresh for one AWS service replaces the emulator for all of them, because one container serves them.
- The list of remembered test classes grows by one entry per Spring test class and is not cleared before the JVM exits.
- Without kept containers the annotation has no effect, so a service can add it before it switches the setting on.
