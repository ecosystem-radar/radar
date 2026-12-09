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

# graphql-query-poll

Poll a GraphQL query every 5 seconds for up to 60 seconds until its data is non-empty.

## When to use

Use this step in a radar scenario when its operation is needed.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `graphql-query-filename` | yes | GraphQL query document under tests/resources |
| `graphql-parameters-filename` | yes | Variables/parameters file under tests/resources |

## Feature example

```text
import radar.core.graphql.query-poll@1.0.0

Feature: Example query step

  Scenario: Use the step
    Given Poll graphql query with parameters 'sample-graphql-parameters-filename' and query 'sample-graphql-query-filename' until result is not empty
```

Replace the example values with aliases or literals from your own project.

## Resource files

Resource paths are relative to `tests/resources` and are usually passed through feature aliases.

### `graphql-query-filename`

A JSON or XML resource:

```json
{"name": "Jessica"}
```

### `graphql-parameters-filename`

A JSON or XML resource:

```json
{"name": "Jessica"}
```

