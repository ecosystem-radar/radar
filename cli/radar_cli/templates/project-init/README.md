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

An empty Radar project scaffold. Radar files live under the fixed `radar/`
directory; application source code can live next to it at the repository root.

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
4. Commit and push the files, then import this repository in the Radar Projects page.

`radar-config.yaml` contains the project name and project ID used by the GitLab
integration. Once you have defined a plan, run it with:

```bash
radar plan run <plan> --project-config radar-config.yaml
```

After importing, the project appears in the Radar Projects page, together with its
Features, Plans and Ecosystems pages.
