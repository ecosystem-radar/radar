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

# grpc-health

Check the standard gRPC health service on a target.

## When to use

Use this step to check the standard gRPC health service exposed by a grpc-server unit.

## Step syntax

```text
Check gRPC health for service '{service: String}' on '{target: String}' equals '{status: String}'
```

## Parameters

| Parameter | Type | Required | Meaning |
| --- | --- | --- | --- |
| `target` | String | yes | gRPC host:port |
| `service` | String | no | Health service name; empty means the server-wide health |
| `status` | String | no | Expected health status, normally SERVING |

## Feature example

```text
import radar.core.grpc.health@1.0.0X1.0

Feature: grpc-health example

  Scenario: Use grpc-health
    Then Check gRPC health for service 'radar.grpc' on 'grpc-server:50051' equals 'SERVING'
```

## Resource files

This step takes its values directly from the feature and does not need a resource file. Long values can live in `tests/resources` when the parameter accepts a path.

## Notes

- The target is `host:port`; use the gRPC unit hostname and port exposed in your ground. An empty service name checks the server-wide health service.
- Replace the example unit names, file paths, table names and values with the ones from your project.
