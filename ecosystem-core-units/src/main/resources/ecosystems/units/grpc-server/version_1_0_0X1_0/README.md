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

# grpc-server

gRPC server with the standard health service.

## When to use

Use this unit to provide a gRPC health endpoint for a ground and to exercise the grpc-health step.

## Parameters

| Parameter | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Unit name and hostname inside the ground. |
| `type` | yes | Unit type discriminator. |
| `version` | yes | Unit extension version. |
| `service` | no | Health service name exposed by this unit. |
| `port` | no | Optional published host port. Leave unset to avoid host port conflicts. |

## Ecosystem example

```json
{
  "name": "grpc",
  "type": "grpc-server",
  "version": "1.0.0X1.0",
  "service": "radar.grpc"
}
```

## Notes

- The server listens on port 50051 inside the ground. The unit name is the hostname and `service` is the health service name.
- The standard gRPC health service reports `SERVING` for both the server-wide service and the configured service name.
- Leave `port` unset to avoid publishing a host port. If set, it is the published host port for the gRPC endpoint.
