# radar-hub

Read-only extension registry served by one dependency-free Python service.

## URLs

```text
http://localhost:8098/extensions/units/catalog.json
http://localhost:8098/extensions/units/docker/
http://localhost:8098/extensions/steps/catalog.json
```

## Step extensions

Each scan step is packaged as a jar under `extensions/steps/<group>/`:

```text
extensions/steps/kafka/kafka-produce-v_1_0_0.jar
extensions/steps/redis/redis-set-v_1_0_0.jar
```

The jar contains the step classes, its `definition.yaml`, README and any other
step resources. Maven dependencies are declared in `definition.yaml`:

```yaml
dependencies:
  - "org.apache.kafka:kafka-clients:3.9.1"
  - "com.fasterxml.jackson.core:jackson-databind:2.19.0"
```

They are downloaded from Maven Central and unpacked into the step jar. The
shared step API and support classes stay in the runner. `extensions/steps/catalog.json`
indexes every jar and its declared dependencies.

## Catalogs

Each catalog entry contains a SHA-256 `hash` of its jar or feature source.
The runner uses it to refresh cached artefacts whose version did not change.

## Libraries

Facility libraries are versioned and published separately:

```text
extensions/libraries/catalog.json
extensions/libraries/kafka/kafka-v_3_9_1.jar
extensions/libraries/redis/redis-v_5_2_0.jar
```

Each jar contains the library classes and its declared Maven dependencies,
without Spring. Library metadata and dependencies live in
`radar-core-steps/src/libraries/<name>/version_<version>/resources/`.

## Step source API

The step catalog is served from `extensions/steps/catalog.json`. The step
source is read from the indexed jar on demand:

```text
GET /extensions/steps/{group}/{name}/source
```

## Unit source API

The unit source is read from the jar on demand; no resource tree is duplicated
in the hub:

```text
GET /extensions/units/{type}/{version}/source
```

The same Python service reads `catalog.json`, opens the indexed jar and
returns its `description.yaml` as JSON. Static catalogs and jars are served
directly from the same process.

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
./gradlew :ecosystem-core-units:packageUnitExtensions :radar-core-steps:buildStepCatalog :radar-core-steps:packageStepExtensions :radar-core-steps:packageLibraries :radar-core-steps:buildLibraryCatalog
```

The generated jars are baked into the hub image and served from the `radar_extensions` volume.

The jars contain the unit implementation, `description.yaml`, Dockerfile and
resources. Shared radar unit APIs and the Spring/Jackson runtime are provided by
the runner that loads the jar.