# radar-hub

Extension registry and custom-extension API served by one dependency-free Python service.

## URLs

```text
http://localhost:8098/extensions/units/catalog.json
http://localhost:8098/extensions/units/docker/
http://localhost:8098/extensions/steps/catalog.json
```

## Step extensions

Each scan step is packaged as a jar under `extensions/steps/<group>/`:

```text
extensions/steps/kafka/kafka-produce-v_3_9_0X1_0.jar
extensions/steps/redis/redis-set-v_7X1_0.jar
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
extensions/libraries/kafka/kafka-v_3_9_0X1_0.jar
extensions/libraries/redis/redis-v_7X1_0.jar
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

## Custom extension API

Built-in extensions are immutable. The `custom` layer can be managed through
`http://localhost:8098/extensions/custom`:

| Method | Path | Purpose |
| --- | --- | --- |
| `GET` | `/extensions/custom` | all custom entries grouped by kind |
| `POST` | `/extensions/custom/{kind}` | create a custom extension |
| `PUT` | `/extensions/custom/{kind}/{identity}` | add or update a custom extension |
| `DELETE` | `/extensions/custom/{kind}/{identity}` | delete a custom extension |

Kinds are `units`, `steps`, `libraries` and `runtimes`. Identity segments are
`{type}/{version}` for units, `{group}/{name}/{version}` for steps and
`{name}/{version}` for libraries and runtimes.

`POST` and `PUT` accept JSON:

```json
{
  "entry": {
    "group": "custom",
    "name": "my-step",
    "version": "1.0.0X1.0",
    "package": "example.custom.mystep",
    "source": "scansteps/custom/mystep/version_1_0_0X1_0"
  },
  "jarBase64": "UEsDBBQACAgI..."
}
```

`entry` follows the normal extension catalog format. The hub derives `file`
from the identity, calculates `hash` from the uploaded jar, and validates that
the jar is a zip and contains the declared source (and, for units, the service
class). For steps/libraries, `jarBase64` is required when creating and optional
when updating metadata; omitting it keeps the current jar. Runtimes do not use
jars and only need `entry`. Custom entries replace built-in entries with the
same identity in the merged catalog.

Required entry fields:

- units: `name`, `type`, `version`, `service`, `source`; optional `groundType` (default `docker`);
- steps: `group`, `name`, `version`, `package`, `source`;
- libraries: `name`, `version`;
- runtimes: `name`, `version`, `image`.

All kinds accept an optional `tags` list of lowercase labels. When it is absent,
Radar Hub falls back to the standard type/group/name tag so custom extensions
remain searchable. Steps also default `type` to `custom`, `description` to an
empty string, and `stepDefinition`, `parameters`, `dependencies`, `libraries` to
empty lists.
Libraries default `description` to an empty string and `dependencies` to an
empty list. Runtimes default `port` to `8000`, `healthPath` to `/health`,
`executePath` to `/execute` and `description` to an empty string.

`DELETE` removes the custom catalog entry and its jar when no other custom entry
uses that file. Built-in entries cannot be deleted or changed through the API;
create a custom entry with the same identity to override one.

Example:

```bash
curl -X POST http://localhost:8098/extensions/custom/runtimes \
  -H 'Content-Type: application/json' \
  -d '{"entry":{"name":"my-runtime","version":"1.0.0X1.0","image":"ghcr.io/example/my-runtime:1.0"}}'
```

## Unit images

A unit's `description.yaml` declares its own Radar image, the images it builds
from, and any software installed by the unit:

```yaml
radarImage:
  image: radar_unit_mailpit_version_1_35_1x1_0:local
  source: https://github.com/ecosystem-radar/radar/blob/main/ecosystem-core-units/src/main/resources/ecosystems/units/mailpit/version_1_35_1X1_0/Dockerfile
imageDependencies:
  - image: axllent/mailpit:v1.35.1@sha256:1f1a10999bb1ff72519f4d2693b1e08d878dd90f3beeb6abb5ecf1889f960721
    licenses: ["MIT"]
    source: https://hub.docker.com/r/axllent/mailpit
softwareDependencies:
  - name: nginx
    licenses: ["BSD-2-Clause"]
    source: https://github.com/nginx/nginx
```

`imageDependencies` lists the original images pulled or built from, pinned by
SHA-256 digest, with each image's license and a link to where it is published. `softwareDependencies`
lists software installed on a Radar-built image, with its license and upstream
repository. `radarImage` is the unit's own image; it is shown without a license
in Details. The generic `docker-service` unit takes its image from the
ecosystem definition's `image` parameter.

Radar Hub shows these fields in the unit Details panel. Image dependency digests
are shown separately from the image name as a click-to-expand hash. Source links are
rendered with `rel="nofollow noopener noreferrer"`. A single `license` string is
accepted as an alias for `licenses`; source links must use `http://` or
`https://`.

## Unit extensions

Each ecosystem unit is packaged as a self-contained jar:

```text
extensions/units/docker/kafka-docker-v_3_9_0X1_0.jar
```

The jar contains the unit renderer classes, `description.yaml`, Dockerfile and
all required resources. `extensions/units/catalog.json` indexes them by ground,
unit name and version.

The jars and catalogs are **generated**, not committed. The radar-hub Docker image
builds them from source in a Gradle builder stage and keeps the standard set at
`/builtin-extensions`. At startup the entrypoint serves `/extensions` from the
`radar_extensions` named volume with two layers:

```text
/extensions/builtin   standard extensions, refreshed from the image
/extensions/custom    user-managed extensions, preserved
```

The server merges both catalogs and serves them through the same `/extensions/...`
URLs. A custom entry replaces a built-in entry with the same extension identity.
Custom extensions use the same catalog layout as their built-in counterparts; for
example, a custom step catalog lives at `custom/steps/catalog.json` and its jars
under `custom/steps/<group>/`.

To regenerate them locally for inspection (the generated directory is git-ignored):

```bash
./radar-hub/scripts/build.sh
```

The jars contain the unit implementation, `description.yaml`, Dockerfile and
resources. Shared radar unit APIs and the Spring/Jackson runtime are provided by
the runner that loads the jar.
