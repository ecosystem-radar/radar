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

# __PROJECT_NAME__

An empty local Radar project. Radar files live under the fixed `radar/` directory;
application source code can live in the same branch outside it.

## Structure

```text
radar/
  ecosystems/
    definitions/     # ecosystem definitions (*.json)
    resources/       # resources shared by ecosystem units
  tests/
    features/        # Radar feature files (*.rfl)
    plans/           # feature plans (*.yaml)
    resources/       # files used by features and plans
```

The required folders are present but empty until you add your first ecosystem,
feature and plan. Radar IDs and UI paths omit the `radar/` prefix, for example
`/tests/features/payments/checkout.rfl`.

## Next steps

1. Add an ecosystem definition under `radar/ecosystems/definitions/`.
2. Add a feature under `radar/tests/features/` and any resources it needs under
   `radar/tests/resources/`.
3. Add a plan under `radar/tests/plans/` that connects the feature to its ecosystem.
4. Run it from the Radar UI or from the CLI.

Local projects are selected by their project id:

```bash
radar project ls
radar plan ls --project <project-id>
radar plan run <plan> --project <project-id>
```

The project is available in the Radar UI, together with its features, plans and ecosystems.
