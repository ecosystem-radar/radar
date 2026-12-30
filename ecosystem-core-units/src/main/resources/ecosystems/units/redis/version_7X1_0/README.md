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

# redis

Redis unit with optional prefill from a txt command file or a json key/value map.

## When to use

Use this unit when a scenario needs a Redis cache or key/value store, optionally prefilled before the feature starts.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `port` | no | Optional Redis port. Defaults to 6379. Internal to the ground. |
| `prefill` | no | Optional resource file under the ecosystem resources directory (.txt commands or .json map). |

## Ecosystem example

```json
{
  "name": "redis",
  "type": "redis",
  "version": "7X1.0",
  "prefill": "/ecosystems/resources/redis/seed.json"
}
```

## Resource files

### Prefill file — `/ecosystems/resources/redis/seed.json`

A JSON prefill is a map of keys to string values:

```json
{
  "cache:customer:1": "alice@example.test",
  "cache:order:1": "open"
}
```

A `.txt` prefill can contain `redis-cli` commands instead, one per line.

## Notes

- Redis listens on port 6379 inside the ground. The unit name is the hostname.
- `prefill` accepts either `.json` (key/value map) or `.txt` (commands) under the ecosystem resources directory.
- The prefill runs before the unit becomes healthy, so features can start from a known state.
