<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# radar-core-steps

Versioned scan step implementations and their resources. The module compiles
against the `radar` contracts and is included by the radar runtime; each step is
also packaged as a jar for radar-hub.

```text
src/scansteps/<group>/<step>/version_<version>/java/
src/scansteps/<group>/<step>/version_<version>/resources/
src/libraries/<library>/version_<version>/java/com/ecosystems/radar/library/<family>/
src/libraries/<library>/version_<version>/resources/
```

```bash
./gradlew :radar-core-steps:buildStepCatalog
./gradlew :radar-core-steps:packageStepExtensions
```

Step jars contain only step classes and resources. Libraries are compiled
first, then each step is compiled against the libraries listed in its
`definition.yaml`. The runner loads each step jar with its libraries in an
isolated classloader.

Step jars and catalogs under `radar-hub/extensions` are generated build outputs
and must not be committed; the `radar-hub` image builds them from this source.

Extension versions follow `documentation/standard/extension_versioning.md`:
`<product-version>X<adapter-version>` (for example `3.9.0X1.0`). Version
directories replace dots with underscores and keep `X`, for example
`version_3_9_0X1_0`; the version in `definition.yaml` is the version a feature
imports.
