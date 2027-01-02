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

# hello-world

The quickest way to try Radar after installation. This is a regular local
project with one REST server, one feature and one plan.

1. Select **Hello world example plan** in the Plan selector.
2. Press **Run** and follow the result in the Runs panel.
3. Delete this project from **Projects** whenever you no longer need it.

The ground exposes:

```text
GET /hello -> {"message":"hello world"}
```

The feature verifies both the HTTP status and the response body. Add your own
ecosystem, feature and plan under `radar/` to turn this into a real project.
