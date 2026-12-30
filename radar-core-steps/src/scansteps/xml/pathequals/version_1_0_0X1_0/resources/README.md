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

# xml-path-equals

Assert that an XPath in the response body equals a string value.

## When to use

Use this assertion after a step that stores an XML response body, such as an HTTP request.

## Step syntax

```text
Response body XML has path '{path: String}' equal to '{value: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `path` | String | yes | XPath in the XML body |
| `value` | String | yes | Expected string value |

## Feature example

```text
import radar.core.xml.path-equals@1.0.0X1.0

Feature: xml-path-equals example

  Scenario: Use xml-path-equals
    Then Response body XML has path '/orders/order/@id' equal to 'ORD-1001'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Example response

This is the shape of the XML response body the assertion expects to receive:

```xml
<orders>
  <order id="ORD-1001">
    <customer>alice@example.test</customer>
    <status>open</status>
  </order>
</orders>
```
## Notes

- The step reads the XML response body produced by the previous request. XPath expressions are evaluated against that document.
- Replace the example unit names, file paths, table names and values with the ones from your project.
