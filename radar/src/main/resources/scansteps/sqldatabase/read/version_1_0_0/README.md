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

# sql-database-read

Read a row from a PostgreSQL table and assert a field value.

## When to use

Use this step in a radar scenario when its operation is needed.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `database` | yes | Path to a database connection YAML under tests/resources |
| `table` | yes | Source table name |
| `field` | yes | Column to compare |
| `value` | yes | Expected column value |

## Feature example

```text
import radar.core.sqldatabase.read@1.0.0

Feature: Example sql step

  Scenario: Use the step
    Given Find any sql row in database 'sample-database' table 'sample-table' with field 'name' equals 'hello'
```

Replace the example values with aliases or literals from your own project.

## Resource files

This step takes its values directly from the feature; it does not need a resource file. Long values can still live in `tests/resources` when the parameter accepts a path.
