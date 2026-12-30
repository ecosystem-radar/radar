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

# vault

HashiCorp Vault in-memory dev server for KV v2 secrets and settings.

## When to use

Use this unit when a scenario needs an in-memory Vault server for secrets, settings and versioned KV data.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `port` | no | Optional Vault API port. Defaults to 8200. Internal to the ground. |
| `rootToken` | no | Optional dev root token. Defaults to radar-root. |

## Ecosystem example

```json
{
  "name": "vault",
  "type": "vault",
  "version": "1.21.4X1.0",
  "port": 8200,
  "rootToken": "radar-root"
}
```

## Resource files

### Test connection — `/tests/resources/radar/vault/vault-connection.yaml`

Vault steps use a connection YAML under `tests/resources`:

```yaml
address: http://vault:8200
token: radar-root
mount: secret
timeoutSeconds: 30
```

## Notes

- Vault listens on port 8200 inside the ground and auto-mounts KV v2 at `secret/`.
- `rootToken` defaults to `radar-root`. The token in the test connection must match it.
- This is a dev-mode, in-memory Vault server for tests. Data is discarded when the ground stops.
