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

# docker-service

Generic Docker service unit with mounts, environment variables, command, dependencies and healthchecks.

## When to use

Use this unit to run an image that does not have a dedicated unit type. It is the generic escape hatch for additional services in an ecosystem.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `image` | yes | Docker image reference for the service. |
| `port` | no | Optional container port. Defaults to 8080. Leave unset unless external access requires it. |
| `mounts` | no | Resource files mounted into the service. Each item has resource and target. |
| `environment` | no | Optional environment variables as a KEY/value object (or KEY=value array). |
| `command` | no | Optional container command arguments. |
| `dependsOn` | no | Optional unit names this service must start after. Healthchecked dependencies use service_healthy. |
| `healthcheck` | no | Optional Docker healthcheck object with test, interval, timeout, retries and start_period. |

## Ecosystem example

```json
{
  "name": "orders-service",
  "type": "docker-service",
  "version": "1.0.0X1.0",
  "image": "example/orders-service:1.0",
  "port": 8080,
  "mounts": [
    {
      "resource": "/ecosystems/resources/orders/server.py",
      "target": "/app/server.py"
    }
  ],
  "environment": {
    "ORDERS_API_URL": "http://orders"
  },
  "command": ["python", "/app/server.py"],
  "dependsOn": ["vault"],
  "healthcheck": {
    "test": ["CMD", "python", "-c", "import urllib.request; urllib.request.urlopen('http://127.0.0.1:8080/health', timeout=2)"],
    "interval": "2s",
    "timeout": "3s",
    "retries": 20,
    "start_period": "1s"
  }
}
```

## Resource files

### Mounted resource — `/ecosystems/resources/orders/server.py`

`mounts` entries copy an ecosystem resource into the container. A minimal service file can look like this:

```python
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
import json

class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        payload = json.dumps({"status": "ok"}).encode()
        self.send_response(200)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

ThreadingHTTPServer(("0.0.0.0", 8080), Handler).serve_forever()
```

## Notes

- `environment` accepts a JSON object or an array of `KEY=value` strings.
- `command` replaces the image CMD and is passed as an argument array; use `sh -c` only when your command really needs a shell.
- `dependsOn` adds Compose dependencies on other unit names. Healthchecked units use `service_healthy`; other units use `service_started`.
- `healthcheck` is passed to Docker Compose. It is optional, but useful when another service depends on this one.
- `port` defaults to 8080 for the unit endpoint; it does not publish a host port by itself.
