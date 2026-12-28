# Flows

How the library behaves over the life of a test, as diagrams. The class and method names are the real ones, so each step can be found in the code.

## A Spring test class

`@EnableTestContainers`, or a shortcut such as `@EnablePostgres`, on a class that runs with Spring: `@SpringBootTest`, a
slice such as `@DataJpaTest`, `@SpringJUnitConfig`, or an annotation that carries one of them.

```mermaid
flowchart TD
  A["Test class discovered"] --> B["ContainersTestExecutionListener.beforeTestClass()<br/>start the containers, register the WireMock stubs of the class"]
  B --> C["TestContainersContextCustomizer.customizeContext()<br/>add the properties of the containers to the context that is being built"]
  C --> D["Spring context is ready"]
  D --> E["ContainersTestExecutionListener.beforeTestMethod()<br/>add the WireMock stubs of the method"]
  E --> F["Run the test method"]
  F --> G["ContainersTestExecutionListener.afterTestMethod()<br/>remove the WireMock stubs of the method"]
  G -->|next test method| E
  G --> H["ContainersTestExecutionListener.afterTestClass()<br/>discard the Spring context, stop the containers, put the system properties back"]
```

The context is discarded because it holds the addresses of containers that stop. Every Spring test class that uses containers therefore builds its own
context. Annotations on single methods are not supported on a Spring test class.

For a `@Nested` class the listener runs as well. It starts only what the nested class adds, and `afterTestClass()` stops nothing: the containers stop, and
the contexts of the outer class and of its nested classes are discarded, when the outermost class with an enabling annotation ends.

## A plain JUnit class, annotation on the class

```mermaid
flowchart TD
  A["JupiterContainersExtension.beforeAll()<br/>reject a mix of class and method annotations"] --> B["DockerContainersManager.init()<br/>start the containers"]
  B --> C["WireMockStubManager.apply(class)<br/>register the stubs of the class"]
  C --> D["beforeEach()<br/>add the WireMock stubs of the method"]
  D --> E["Run the test method"]
  E --> F["afterEach()<br/>remove the WireMock stubs of the method"]
  F -->|next test method| D
  F --> G["afterAll()<br/>DockerContainersManager.endUse()"]
```

`beforeAll()` and `afterAll()` run for every `@Nested` class too. There `beforeAll()` starts only what the nested class adds, and `afterAll()` leaves the
cleanup to the outermost class with an enabling annotation.

## A plain JUnit class, annotation on methods

```mermaid
flowchart TD
  A["beforeEach()"] --> B{"Method carries an<br/>enabling annotation?"}
  B -->|yes| C["DockerContainersManager.init()<br/>start the containers of this method"]
  C --> D["WireMockStubManager.apply(method)"]
  D --> E["Run the test method"]
  E --> F["afterEach()<br/>DockerContainersManager.endUse()"]
  B -->|no| G["Run the test method without containers"]
```

The containers live for one method. A class may carry the annotations on the class or on its methods, not on both.

## From a started container to a property, and back

```mermaid
flowchart TD
  A["DockerContainersManager.init(types)"] --> B["One task per container type<br/>all AWS services share one task"]
  B --> C["ContainerStarts.run()<br/>each task on a thread of its own"]
  C --> D["Container starts and its wait strategy succeeds"]
  D --> L{"ServiceCheck: does the service<br/>answer at its address?"}
  L -- "no, another program does" --> M["Stop it and start it again,<br/>three times at most"]
  M --> D
  L -- yes --> N{"Did every container start?"}
  N -- no --> O["Stop the ones that did, and fail<br/>with the reason of each that did not"]
  N -- yes --> E["RunningContainers.register(type, container)"]
  E --> F["ContainerProperties.of(type)<br/>the property names and values"]
  F --> G["SystemPropertyRegistry.set()<br/>remember the old value, set the new one"]
  F --> H["TestContainersPropertyBuilder.buildProperties()<br/>the properties of the types a Spring context is built for"]
  G --> I["RunningContainers.stopAll()"]
  I --> J["Stop the containers"]
  J --> K["SystemPropertyRegistry.restore()<br/>old values back, new ones removed"]
```

If a start fails, the other starts still finish. Then `ContainerStarts` stops the containers that this call has started and throws an
`IllegalStateException` that names every container that did not start. No container was in use yet, so the next test class begins as if nothing had
happened. See [decision 35](adr/0035-all-containers-of-a-test-class-or-none.md).

Before the first task runs, `init()` decides which image each container gets, and refuses what cannot work:

```mermaid
flowchart TD
  A["DockerContainersManager.init(types)"] --> B{"Two types with the same properties,<br/>or no JDBC driver for the database?"}
  B -- yes --> C["IllegalStateException, nothing has started"]
  B -- no --> D{"Does the annotation name an image?"}
  D -- yes --> E["That image"]
  D -- no --> F["The first that has test-support-lib.images.name:<br/>system property, file of the active profile,<br/>application.yaml, test-support-lib.yml"]
  F -- found --> E
  F -- none --> G["The image of the library, ContainerImage"]
  E --> H{"Does a kept container run another image?"}
  G --> H
  H -- yes --> I["Replace it and discard its Spring contexts"]
  H -- no --> J["Use it, or start a new one"]
```

The library reads these files itself, because the containers start before Spring does. When Spring has read its configuration,
`DockerContainersManager.rejectOtherImagesOf()` compares, and a test whose configuration names another image than the container runs fails.

With `test-support-lib.keep-containers=true` the last two steps change: `DockerContainersManager.endUse()` does not stop the containers.
`LibrarySettings` finds the setting in a system property, in the `Environment` of a Spring test class or in a file of the library. It empties the
WireMock container, marks every container as not in use and puts the system properties back, except the AWS credentials and region, see
[decision 32](adr/0032-kept-containers-keep-the-aws-credentials.md). `init()` of the next test class finds a kept container through
`RunningContainers.findRunning()` and sets its properties again. The Spring listener then does not discard the application context; it
remembers the test class in `KeptApplicationContexts`.

For a class with `@FreshContainers`, `init()` first replaces the kept containers of the types the class asks for: `KeptApplicationContexts.discard()`
closes the contexts that were built with them, `RunningContainers.stop()` stops them, and the normal start follows.

If a container cannot be stopped, the cleanup still stops the others, forgets all of them and puts the system properties back. Then it throws an
`IllegalStateException` with the first failure as its cause and the further ones as suppressed exceptions.

## WireMock stubs

```mermaid
flowchart TD
  A{"WireMock enabled on?"} -->|class| B["Stubs of the class are registered once, before the first test"]
  A -->|method| C["Stubs of the method are registered with the container of that method"]
  A -->|nowhere| D["@WireMockStub fails with IllegalStateException"]
  B --> E{"Method has its own<br/>@WireMockStub?"}
  E -->|yes| F["Add the stubs of the method<br/>for the same path the method wins"]
  F --> G["Run the test method"]
  G --> H["Remove exactly the stubs the method added"]
  E -->|no| I["Run the test method with the stubs of the class"]
```

Stubs that a test adds itself through `WireMock.stubFor(...)` are not removed by the library.

## The build

Every pull request and every push to `main` runs five jobs.

```mermaid
flowchart LR
  P["Pull request or push to main"] --> V["verify<br/>amd64"]
  P --> A["verify-arm64"]
  P --> J["verify-java-17"]
  P --> C1["consumer-boot-3.5"]
  P --> C2["consumer-boot-4.2"]
  P --> C3["consumer-gradle"]
  V --> G["Compile with failOnWarning<br/>tests with real containers<br/>95 percent line coverage<br/>SpotBugs"]
  A --> G
  J --> G
  C1 --> I["Install the library<br/>build consumer-tests against it"]
  C2 --> I
  C3 --> I
```

| Job                 | What it proves                                                                                                              |
|---------------------|-----------------------------------------------------------------------------------------------------------------------------|
| `verify`            | The library compiles without warnings, its tests pass, coverage and SpotBugs are clean. Required                            |
| `verify-arm64`      | The same on arm64, so every image starts on Apple Silicon as well                                                           |
| `verify-java-17`    | The same on Java 17 with JUnit 5.12, the lowest versions the library supports                                               |
| `consumer-boot-3.5` | Spring Boot 3.5 services with and without the Boot parent, and a plain project, can use the library. On Java 17 and JUnit 5 |
| `consumer-boot-4.2` | A Spring Boot 4.2 service and a plain project can use the library. On Java 25 and JUnit 6                                   |
| `consumer-gradle`   | Projects that Gradle builds can use the library, also with the lowest version of Gradle that the guide names                |
