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

# redis-get-equals-from-file

Assert that a Redis key equals the content of a resource file.

## When to use

Use this step to prepare or inspect Redis state in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | Redis key |
| `file` | yes | Resource file under tests/resources |
| `connection` | yes | Redis connection YAML under tests/resources |

## Feature example

```text
import radar.core.redis.get-equals-from-file@1.0.0

Feature: Example redis step

  Scenario: Use the step
    Then Redis key 'lab:key' equals file 'radar/redis/user.txt' in 'radar/redis/connection.yaml'
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `file`

A connection YAML, text command file or JSON value file:

```yaml
host: redis-txt
port: 6379
```
```text
SET user:1 Jessica
```

### `connection`

The connection YAML selects the `redis` unit started by the ecosystem:

```yaml
host: redis-txt
port: 6379
```
