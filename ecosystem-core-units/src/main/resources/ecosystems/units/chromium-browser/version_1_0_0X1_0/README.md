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

# chromium-browser

Headless Chromium browser exposed through the Chrome DevTools Protocol.

## When to use

Use this unit when a scenario must render a real page in Chromium and assert its title, HTML or browser state. Pair it with the chromium-* steps.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `port` | no | Optional Chrome DevTools Protocol port. Defaults to 9222. Leave unset unless external access is explicitly required. |

## Ecosystem example

```json
{
  "name": "browser",
  "type": "chromium-browser",
  "version": "1.0.0X1.0"
}
```

## Notes

- The unit exposes the Chrome DevTools Protocol on port 9222 inside the ground. Use `http://browser:9222` as the `browser` parameter in Chromium steps when the unit is named `browser`.
- Open a page with `chromium-open` before using `chromium-title` or `chromium-contains-text`.
- Leave `port` unset unless you need a published host port; the port is internal to the ground by default.
