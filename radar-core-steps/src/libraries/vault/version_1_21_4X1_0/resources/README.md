# vault

Shared HTTP client support for the `vault-*` steps. It talks to Vault's HTTP
API and uses KV v2 data/metadata endpoints.

## Connection file

Vault steps read a connection YAML under `/tests/resources`:

```yaml
address: http://vault:8200
token: radar-root
mount: secret
timeoutSeconds: 30
```

Fields:

| Field | Required | Meaning |
| --- | --- | --- |
| `address` | yes | Vault address inside the ground, including `http://` or `https://` |
| `token` | yes | Vault token used for the requests |
| `mount` | no | KV v2 mount path, defaults to `secret` |
| `timeoutSeconds` | no | HTTP timeout, defaults to 30 |

The Vault unit runs in dev mode and auto-mounts KV v2 at `secret/`. The
connection token must match the unit's `rootToken`.
