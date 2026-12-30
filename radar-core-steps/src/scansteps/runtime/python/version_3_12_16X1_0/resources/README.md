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

# runtime-python

Execute a Python script directory in the feature runtime.

## When to use

Use this step to run a Python script directory inside the feature runtime image. The script stdout becomes the scenario response body.

## Step syntax

```text
Run Python script '{entrypoint: String}' from '{scripts: Directory}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `scripts` | Directory | yes | Directory under tests/resources containing the script files |
| `entrypoint` | String | yes | Entry file inside the scripts directory |

## Feature example

```text
import radar.core.runtime.python@3.12.16X1.0

Feature: runtime-python example

  Aliases:
    scripts: '/tests/resources/radar/runtime/scripts'

  Scenario: Use runtime-python
    Given Run Python script 'main.py' from '$scripts'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `scripts` — `/tests/resources/radar/runtime/scripts`

The directory contains the entrypoint and any helper modules. For example, `main.py` can print JSON to stdout:

```python
import json
print(json.dumps({"status": "ok", "records": 2}))
```

## Notes

- The script directory is zipped and sent to the feature runtime. The runtime runs the entrypoint with a 60 second default timeout; stdout becomes the response body and a non-zero exit code fails the step.
- Replace the example unit names, file paths, table names and values with the ones from your project.
