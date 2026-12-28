# Extension versioning and self-test contract

Status: published standard, version 1.0.

This contract applies to every extension shipped through Radar Hub:

- ecosystem units (`ecosystem-core-units`, `radar-hub/extensions/units`);
- facility libraries (`radar-core-steps/src/libraries`, `radar-hub/extensions/libraries`);
- scan steps (`radar-core-steps/src/scansteps`, `radar-hub/extensions/steps`);
- feature runtimes (`radar-core-runtimes`, `radar-hub/extensions/runtimes`).

It defines how versions are formed, how updates are made and which self-tests
must exist for every product.

## 1. Version format

Every extension version has two parts:

```text
<product-version>X<adapter-version>
```

Examples:

```text
1.35.1X1.0    Mailpit 1.35.1 with our adapter/library/step version 1.0
3.9.0X1.0     Kafka 3.9.0
7X1.0         Redis 7 or MongoDB 7
8.4X1.0       MySQL 8.4
17X1.0        PostgreSQL 17
1.0.0X1.0     a Radar-owned unit or a generic helper
3.12.16X1.0   the Python 3.12.16 runtime
```

Rules:

- The product version is the version of the upstream product or runtime the
  extension is compatible with. For Radar-owned units and generic protocol
  helpers there is no upstream product; the base is `1.0.0`.
- The adapter version is our implementation version. It starts at `1.0` and is
  increased when our code, API or compatibility changes without changing the
  target product.
- The separator is uppercase `X`. Do not use `+`; the RFL import grammar accepts
  `A-Z a-z 0-9 . _ -` only.
- Versions are exact strings, not SemVer ranges. Radar matches the full
  `package@version`, unit `type` + `version`, library `name` + `version`, runtime
  `name` + `version` strings. Lexical version sorting is not part of the contract.
- Never reuse or mutate a published version. A change creates a new version
  string.

Client and driver versions are not part of the extension version. They stay in
the library `dependencies` field. For example:

```text
library kafka 3.9.0X1.0
  dependencies: org.apache.kafka:kafka-clients:3.9.1
```

The library version says which Kafka product it targets; the dependency says
which client implementation is used.

## 2. Which product version is used

- Unit: the image/server version it runs. `mailpit` uses `1.35.1X1.0`,
  `kafka` uses `3.9.0X1.0`, `postgresql-database` uses `17X1.0`.
- Library: the product the library is compatible with. `kafka` uses
  `3.9.0X1.0` rather than the client version `3.9.1`; `redis` uses `7X1.0`
  rather than the Jedis version; `mongodb` uses `7X1.0` rather than the driver
  version.
- Step: the base of its primary library and product. Generic assertion steps use
  `1.0.0X1.0`. Kafka steps use `3.9.0X1.0`; mail steps use `1.35.1X1.0`;
  MySQL steps use `8.4X1.0`; PostgreSQL steps use the target major, `12X1.0` or
  `17X1.0`.
- Runtime: the runtime product version, `3.12.16X1.0` for the Python executor.
  The Docker image tag remains the upstream-compatible tag, for example
  `bare-python-runtime.radar.com:3.12.16`.
- Radar-owned units `chromium-browser`, `docker-service`, `grpc-server` and
  `http-rest-server` use `1.0.0X1.0`.

When one component supports multiple product generations, keep them as separate
versions side by side: PostgreSQL has `12X1.0` and `17X1.0`.

## 3. Updates

- Fixing our adapter, SQL helper, client code or API without changing the target
  product: increase the adapter part, for example `1.35.1X1.0` → `1.35.1X1.1`.
- Moving to a new target product version: change the product part, for example
  `1.35.1X1.0` → `1.36.0X1.0`.
- Do not create a duplicate implementation when the product-compatible part is
  unchanged; update the adapter version instead.
- When parallel product support is required, create separate version lines
  instead of silently replacing one target.

## 4. Directories, packages and imports

The version string uses dots in product and adapter versions. Directory names
and jar names replace dots with underscores and preserve `X`:

```text
version 1.35.1X1.0
radar-core-steps/src/scansteps/mail/clear/version_1_35_1X1_0/
ecosystem-core-units/src/main/java/.../version_1_35_1X1_0/
ecosystem-core-units/src/main/resources/.../version_1_35_1X1_0/
radar-hub/extensions/libraries/mail/mail-v_1_35_1X1_0.jar
radar-hub/extensions/steps/mail/mail-clear-v_1_35_1X1_0.jar
```

The built local Docker image tag lowercases the repository name because Docker
repository names must be lowercase, while the extension version keeps uppercase
`X`, for example `radar_unit_mailpit_version_1_35_1x1_0:local` for version
`1.35.1X1.0`.

A Java package that contains a version follows the same suffix; a step
`package` field and its import keep the original package name while the version
field changes:

```text
import radar.core.mail.clear@1.35.1X1.0
import radar.core.postgresql.read@17X1.0
import radar.core.postgresql.read@12X1.0
```

Every version in a feature import must resolve to an extension in the current
catalog. All catalogs, resource paths and `META-INF` entries use the same
composite version.

## 5. Current mapping

### Units

| Unit | Type | Version |
| --- | --- | --- |
| chromium-browser | chromium-browser | 1.0.0X1.0 |
| docker-service | docker-service | 1.0.0X1.0 |
| ftp-server | ftp-server | 1.0.54X1.0 |
| grpc-server | grpc-server | 1.0.0X1.0 |
| http-rest-server | http-rest-server | 1.0.0X1.0 |
| kafka | kafka | 3.9.0X1.0 |
| mailpit | mailpit | 1.35.1X1.0 |
| s3-server | s3-server | 4.59X1.0 |
| mongodb | mongodb | 7X1.0 |
| mysql | mysql-database | 8.4X1.0 |
| postgresql-database | postgresql-database | 17X1.0 |
| redis | redis | 7X1.0 |
| vault | vault | 1.21.4X1.0 |

### Libraries

| Library | Version |
| --- | --- |
| chromium | 1.0.0X1.0 |
| ftp | 1.0.54X1.0 |
| grpc | 1.0.0X1.0 |
| http | 1.0.0X1.0 |
| json | 1.0.0X1.0 |
| kafka | 3.9.0X1.0 |
| mail | 1.35.1X1.0 |
| mongodb | 7X1.0 |
| mysql | 8.4X1.0 |
| postgresql | 12X1.0, 17X1.0 |
| redis | 7X1.0 |
| s3 | 4.59X1.0 |
| vault | 1.21.4X1.0 |
| xml | 1.0.0X1.0 |

### Step families

| Family | Versions |
| --- | --- |
| body, chromium, grpc, http, json, xml | 1.0.0X1.0 |
| ftp | 1.0.54X1.0 |
| kafka | 3.9.0X1.0 |
| mail | 1.35.1X1.0 |
| mongodb | 7X1.0 |
| mysql | 8.4X1.0 |
| postgresql | 12X1.0, 17X1.0 |
| redis | 7X1.0 |
| runtime | 3.12.16X1.0 |
| s3 | 4.59X1.0 |
| vault | 1.21.4X1.0 |

### Runtimes

| Runtime | Version |
| --- | --- |
| python-executor | 3.12.16X1.0 |

## 6. Self-test contract

The built-in radar-project at
`projects/00000000-0000-0000-0000-000000000001/` is the release self-test fixture.
Its branch `00000000-0000-0000-0000-000000000011` holds the features, ecosystems,
plans and resources.

The following are mandatory:

- Every unit type published in `radar-hub/extensions/units/catalog.json` has a
  dedicated self-test ecosystem and a feature that exercises it.
- Every runtime published in `radar-hub/extensions/runtimes/catalog.json` has a
  self-test feature and appears in the full regression plan.
- Every feature under `tests/features/` is listed in
  `tests/plans/prod/radar-full-regression.yaml`.
- A new unit, library, step family or runtime is not complete until its
  self-test feature, ecosystem, resources and full-plan entry are present and
  the full regression plan passes.

Current coverage:

| Product | Self-test feature | Ecosystem |
| --- | --- | --- |
| chromium-browser | `tests/features/chromium.rfl` | `radar-chromium.json` |
| docker-service | `tests/features/docker-service.rfl` | `radar-docker-service.json` |
| ftp-server | `tests/features/ftp.rfl` | `radar-ftp.json` |
| grpc-server | `tests/features/grpc.rfl` | `radar-grpc.json` |
| http-rest-server | `tests/features/http.rfl` | `radar-http.json` |
| kafka | `tests/features/kafka.rfl` | `radar-kafka.json` |
| mailpit | `tests/features/mailpit.rfl` | `radar-mailpit.json` |
| mongodb | `tests/features/mongodb.rfl` | `radar-mongodb.json` |
| mysql-database | `tests/features/mysql.rfl` | `radar-mysql.json` |
| postgresql-database | `tests/features/database.rfl` | `radar-database.json` |
| redis | `tests/features/redis.rfl` | `radar-redis.json` |
| s3-server | `tests/features/s3.rfl` | `radar-s3.json` |
| vault | `tests/features/vault.rfl` | `radar-vault.json` |
| python-executor runtime | `tests/features/runtime-python.rfl` | `radar-database.json` |

Additional PostgreSQL coverage is provided by `database-12.rfl`,
`database-17.rfl` and `database-mixed.rfl`; generic assertion coverage is
provided by `assertions.rfl`. `radar-selftesting.json` is the combined
all-in-one ground and does not replace the per-product ecosystems.

`radar-full-regression.yaml` must contain every feature in the list above plus
`assertions.rfl` and `vault-service.rfl`, which exercises a Docker service that
reads and writes Vault settings. It runs 19 features and starts the minimum
ground for each entry.

## 7. Repository asset policy

Only source code, text configuration, tests, documentation and deliberately
approved image assets belong in Git.

Never commit:

- generated extension artifacts: `radar-hub/extensions/**` (jars and catalogs);
- generated jars, class files, build directories, archives or dependency bundles;
- binaries, database dumps, local caches, virtual environments or `node_modules`;
- files produced by a local build that happen to be small.

The only tracked JARs are the Gradle wrapper JARs, which are required to run the
build. The `radar-hub` image generates extension jars and catalogs in its Gradle
builder stage; they are not committed. The local
`./radar-hub/scripts/build.sh` and Gradle packaging tasks are only for local
inspection and are git-ignored.

Images and other binary assets:

- an image (screenshot, icon, diagram, etc.) is allowed only after an explicit
  question to the user and an affirmative answer in the conversation;
- any other binary or file larger than 1 MiB also requires explicit confirmation
  before `git add`;
- "explicit confirmation" means the user approved that exact file being added to
  Git. Do not add it merely because it appeared in the working tree;
- existing tracked images and fonts are already approved historical assets; do
  not remove them unless the user asks.

When in doubt, leave the file untracked and ask first.

## 8. New extension checklist

1. Pick the target product and its version; choose `1.0.0` for Radar-owned
   components.
2. Create the version directory and definition with
   `<product-version>X1.0`.
3. Update library step coordinates and Java package versions to the same target.
4. Add the self-test ecosystem and feature; add the feature to
   `radar-full-regression.yaml`.
5. Build the `radar-hub` image (it generates jars and catalogs from source); do
   not commit extension artifacts.
6. Run the full regression plan before treating the change as complete.
