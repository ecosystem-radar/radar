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

# redis-wait-for-value

Poll a Redis key until it equals a value or the timeout expires.

## When to use

Use this step to prepare or inspect Redis state in a ground.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `key` | yes | Redis key |
| `value` | yes | Expected text value |
| `seconds` | yes | Timeout in seconds |
| `connection` | yes | Redis connection YAML under tests/resources |

## Feature example

```text
import radar.core.redis.wait-for-value@1.0.0

Feature: Example redis step

  Scenario: Use the step
    Then Wait up to 5 seconds for Redis key 'lab:key' to equal 'hello' in 'radar/redis/connection.yaml'
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `connection`

The connection YAML selects the `redis` unit started by the ecosystem:

```yaml
host: redis-txt
port: 6379
```
