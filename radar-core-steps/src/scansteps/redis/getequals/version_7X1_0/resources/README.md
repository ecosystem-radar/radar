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

# redis-get-equals

Assert that a Redis key equals a text value.

## When to use

Use this step to prepare or inspect Redis state in a ground.

## Step syntax

```text
Redis key '{key: String}' equals '{value: String}' in '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `key` | String | yes | Redis key |
| `value` | String | yes | Expected text value |
| `connection` | File | yes | Redis connection YAML under tests/resources |

## Feature example

```text
import radar.core.redis.get-equals@7X1.0

Feature: redis-get-equals example

  Aliases:
    connection: '/tests/resources/radar/redis/redis-connection.yaml'

  Scenario: Use redis-get-equals
    Then Redis key 'cache:customer:1' equals 'alice@example.test' in '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `connection` — `/tests/resources/radar/redis/redis-connection.yaml`

```yaml
host: redis
port: 6379
```

## Notes

- Replace the example unit names, file paths, table names and values with the ones from your project.
