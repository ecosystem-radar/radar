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

# vault-read-secret-version

Read a specific Vault KV v2 secret version into the response body.

## When to use

Use this step to store or verify secrets and settings in Vault KV v2.

## Step syntax

```text
Read Vault secret '{path: String}' version '{version: String}' using '{connection: File}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `path` | String | yes | Secret path below the KV v2 mount |
| `version` | String | yes | Positive KV v2 version number |
| `connection` | File | yes | Vault connection YAML under tests/resources |

## Feature example

```text
import radar.core.vault.read-secret-version@1.21.4X1.0

Feature: vault-read-secret-version example

  Aliases:
    connection: '/tests/resources/radar/vault/vault-connection.yaml'

  Scenario: Use vault-read-secret-version
    Given Read Vault secret 'app/users/alice' version '1' using '$connection'
```

## Resource files

Resource paths are relative to the project root and are passed through feature aliases.

### `connection` — `/tests/resources/radar/vault/vault-connection.yaml`

```yaml
address: http://vault:8200
token: radar-root
mount: secret
timeoutSeconds: 30
```

## Notes

- Vault steps use a connection YAML under `/tests/resources`. The token must match the Vault unit `rootToken` (the self-testing unit defaults to `radar-root`). KV v2 stores secrets below the configured mount.
- Replace the example unit names, file paths, table names and values with the ones from your project.
