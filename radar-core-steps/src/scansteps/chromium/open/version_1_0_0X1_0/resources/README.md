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

# chromium-open

Open and render an HTML page in headless Chromium.

## When to use

Use these steps to drive a real Chromium page in the ground and assert its rendered title or HTML. Open the page with chromium-open before using title or contains-text.

## Step syntax

```text
Open page '{url: String}' in Chromium browser '{browser: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `url` | String | yes | Page URL reachable from the Chromium container |
| `browser` | String | yes | Chromium CDP base URL |

## Feature example

```text
import radar.core.chromium.open@1.0.0X1.0

Feature: chromium-open example

  Scenario: Use chromium-open
    Given Open page 'http://orders:8080/orders' in Chromium browser 'http://browser:9222'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- The browser parameter is the Chromium CDP base URL, for example `http://browser:9222`; it is not a file path. The page target must be reachable from the Chromium container.
- Replace the example unit names, file paths, table names and values with the ones from your project.
