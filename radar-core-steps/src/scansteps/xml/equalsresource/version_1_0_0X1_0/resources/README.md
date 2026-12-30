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

# xml-equals-resource

Assert that the response body XML equals an XML resource.

## When to use

Use this assertion after a step that stores an XML response body, such as an HTTP request.

## Step syntax

```text
Response body XML equals resource '{resource: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `resource` | File | yes | XML resource under tests/resources |

## Feature example

```text
import radar.core.xml.equals-resource@1.0.0X1.0

Feature: xml-equals-resource example

  Aliases:
    resource: '/tests/resources/radar/xml/expected-order.xml'

  Scenario: Use xml-equals-resource
    Then Response body XML equals resource '$resource'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `resource` — `/tests/resources/radar/xml/expected-order.xml`

```xml
<orders>
  <order id="ORD-1001">
    <customer>alice@example.test</customer>
    <status>open</status>
  </order>
</orders>
```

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
