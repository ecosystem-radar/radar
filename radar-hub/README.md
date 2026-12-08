# radar-hub

Static extension registry served by nginx.

## URLs

```text
http://localhost:8098/extensions/units/catalog.json
http://localhost:8098/extensions/units/docker/
http://localhost:8098/extensions/steps/catalog.json
```

## Unit extensions

Each ecosystem unit is packaged as a self-contained jar:

```text
extensions/units/docker/kafka-docker-v_3_9_0.jar
```

The jar contains the unit renderer classes, `description.yaml`, Dockerfile and
all required resources. `extensions/units/catalog.json` indexes them by ground,
unit name and version.

Build the unit jars and catalogs from the repository root:

```bash
./gradlew :ecosystem:packageUnitExtensions :radar:buildStepCatalog
```

The generated jars are mounted into the nginx container by Docker Compose.

The jars contain the unit implementation, `description.yaml`, Dockerfile and
resources. Shared radar unit APIs and the Spring/Jackson runtime are provided by
the runner that loads the jar.

Unit jars bundle their runtime libraries (Jackson and SnakeYAML) but exclude
Spring and the shared radar unit API, which the runner provides. Drivers that a
unit actually uses from Java should be added to the `unitRuntime` configuration
in `ecosystem/build.gradle.kts`; container drivers such as the Kafka client stay
inside the unit's Docker image.
