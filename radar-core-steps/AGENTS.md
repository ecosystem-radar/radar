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
src/main/java/com/ecosystems/radar/scansteps/scanstep/<family>/<step>/
src/libraries/<library>/version_<version>/java/com/ecosystems/radar/library/<family>/
src/main/resources/scansteps/<family>/<step>/version_<x>/
src/libraries/<library>/version_<x>/resources/
```

```bash
./gradlew :radar-core-steps:buildStepCatalog
./gradlew :radar-core-steps:packageStepExtensions
```

Each step jar includes the library classes for its family. Library dependencies are read from `src/libraries/<name>/version_<version>/resources/definition.yaml`;
them from Maven Central, including transitives, into the step jar.
