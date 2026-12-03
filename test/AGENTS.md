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

# test — AGENTS.md

Curl-based smoke/integration scripts. These are not a unit test suite.

## Current scripts

```text
test/luncher/create_eco.bash   createGround; default ecosystem radar-selftesting
```

The legacy domain-specific launcher scripts and fixtures have been removed.

## Usage

```bash
./test/luncher/create_eco.bash
ECOSYSTEM=radar-selftesting ./test/luncher/create_eco.bash
```

Scripts print raw HTTP responses. Cached/schema warnings, if any, are only in
`docker logs radar_ecosystem`.

## Gotchas

- Targets assume the stack is running on the documented local ports.
