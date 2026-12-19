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

# ecosystem-core-units

Versioned unit implementations and their resources. The module depends on
`ecosystem`, which owns the unit contracts, render context and ground services.
Unit versions follow `documentation/standard/extension_versioning.md`, for
example `1.35.1X1.0` or `17X1.0`.

```text
src/main/java/com/ecosystems/units/unit/<unit>/version_<x>/
  model/
  service/
  ground/docker/
src/main/resources/ecosystems/units/<type>/version_<x>/
```

Package all units as radar-hub extension jars:

```bash
./gradlew :ecosystem-core-units:packageUnitExtensions
```

Each jar contains the unit classes, `description.yaml`, Dockerfile, resources
and `META-INF/unit.json`. The catalog and jars are generated under
`radar-hub/extensions/units` and must not be committed; the `radar-hub` image
builds them from this source.
