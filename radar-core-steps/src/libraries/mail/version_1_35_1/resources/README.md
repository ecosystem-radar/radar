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

# mail

Shared helpers for the email capture steps. The steps talk to a Mailpit unit through
its HTTP API. Configure the mailbox in a test resource:

```yaml
url: http://mailpit:8025
```

Resource paths are relative to `tests/resources`, for example
`/tests/resources/billing/mailpit.yaml`.
