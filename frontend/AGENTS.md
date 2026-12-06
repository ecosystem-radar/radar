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

# frontend — AGENTS.md

Static control-room UI served by nginx.

## Build

There is no build step. Files are mounted from `frontend/` into the nginx
container; reload the browser after changes. Nginx config is
`docker/frontend-nginx.conf`.
Static assets are local only — no CDN links.

```text
frontend/icons/    two SVG masks served as /icons/...
frontend/fonts/    Inter + JetBrains Mono woff2, fonts.css
frontend/vendor/   CodeMirror 5.65.16 (editor pages)
```

The scenario caret uses `/icons/caret-right.svg`; feature cards use
`/icons/clipboard2-check-fill.svg`. Other UI icons are inline SVG symbols
(`#i-*`) declared in each page.

## Project drafts

Drafts are server-side physical copies of a project folder, stored by
`radar-central` in `project_drafts`. `project.html?project=<name>&draft=<id>`
switches the workspace to the draft folder, so the existing feature, ecosystem
and plan editors save into the draft. Applying a draft reconciles its files back
into the project folder and deletes the draft. The project view marks
modified/added/deleted features, ecosystems and plans; the apply dialog lists
every changed file, including resources. Without a selected draft, editors
open read-only and Save is disabled with an “open a draft first” tooltip; plan
Run buttons work from the project page. Editor back buttons return to the
project workspace. Drafts have names and are visible
to every user; there is no per-user ownership yet. An active plan on the project workspace expands automatically and exposes
feature, scenario and step progress; finished plans are not retained.

## Pages

```text
ground.html             Control panel: expandable grounds, plans, features, scenarios and steps with live statuses/errors (also / and /scenarios.html alias)
features.html           feature catalog and editor entry points
feature-edit.html       Scenario source editor with save
ecosystem-edit.html     ecosystem JSON editor with save
scan-plans.html         plan selector, live plan progress and per-feature results
ecosystems.html         ecosystem inventory
scan-steps.html         Steps library
step-view.html          read-only definition.yaml preview
plan-edit.html          scan plan YAML editor with save
chat-console.html       AI console
faq.html                docs tree: concept, step-by-step guide, feature language, CLI, projects, MCP, endpoints, AI, tokens, config
projects.html           project inventory
project.html            project workspace: draft, features, ecosystems, plans
project-create.html     attach instructions (CLI mount, symlink, backend)
settings.html           General, Account and Tokens tabs
```

Shared JS: `control.js` (ground/test), `ecosystems.js`, `scan-steps.js`,
`chat-console.js`, `resource-panel.js`, `project.js`, `control-panel.js`,
`faq.js` (documentation tree/router).

`resource-panel.js` (+) `resource-panel.css` render the resources panel at the
bottom of `feature-edit.html` and `ecosystem-edit.html`: a tree of the scoped
resources (tests/resources for features, the ecosystem `resources/` folder for
ecosystems) with a text editor and Save. Plans do not show resources. Images, audio,
other binaries and files over 1 MB are listed as locked and show
"File is too large to open in the browser" instead of the content.

## API routing

```text
/api/           -> radar_central:8080
/launcher-api/  -> radar_ecosystem:8080
/orchestrator-api/ -> radar-execution-orchestrator:8080
/tests-api/     -> radar_tests:8080
```

Frontend uses:

```text
ECO_API     = /launcher-api/api/ecosystems
ORCHESTRATOR_API = /orchestrator-api/api/grounds
RUNNER      = /tests-api/api/feature
```

The step library page uses `/tests-api/api/scansteps/steps`.

## Current defaults

- Default ecosystem: `radar-selftesting`.
- Ground Start/Stop and status/logs use the execution orchestrator.
- The Features page lists the feature catalog, paths and scenarios. Feature
  cards link to the source editor; the UI no longer exposes a run button.
- Feature scenario rows are expandable: clicking a scenario name toggles its
  full step flow.
- `feature-edit.html` loads source through `GET /tests-api/api/feature/source`
  and saves through `PUT /tests-api/api/feature/source`. CodeMirror provides
  Scenario highlighting, automatic step completion with `{placeholders}`, and
  quoted resource-path completion from `GET /tests-api/api/feature/resources`,
  and alias completion after `$`.
- `ecosystem-edit.html` loads/saves raw ecosystem JSON through
  `GET/PUT /launcher-api/api/ecosystems/{name}/source` and autocompletes JSON
  keys and unit types.
  `Tab` opens completion in a step, `Tab+Tab` opens it anywhere, `Ctrl+Space` opens the full list. Use the Save feature button to persist changes.
- Step keywords (`Before every feature`, `Given`, `When`, `Then`, `And`, `But`)
  use the warm orange accent in both the catalog and result views.
- `scan-plans.html` has a searchable plans table. Selecting a plan opens a
  `Scan plan` detail tab with its description, feature/ecosystem breakdown,
  launch button, and live `/runs/{id}` progress. Plans are launched through
  `/tests-api/api/feature/plan/start`; no stat-card row is used.

## Gotchas

- `radar_frontend` has a Compose `depends_on: radar_central`; the AI console needs it.
- The frontend is mounted read-only; edit host files, not container files.
- No frontend build/test suite.

## F.A.Q.

The F.A.Q. nav item opens `faq.html`: a documentation shell with a collapsible
tree on the left and one page per topic: concept first (ecosystem, isolated
ground, features/plans, first project), a five-part step-by-step guide
(ecosystem anatomy, REST server, feature, plan, units/resources), the Radar
feature language, CLI, local projects, MCP, API endpoints, AI console,
settings/tokens and configuration. Pages are switched
client-side by hash (`/faq.html#mcp`) by `faq.js`; `/help.html` redirects there in nginx.
The Concept entry also has section links (`Ecosystem`, `Ground`, `Feature & plan`,
`First project`) that deep-link into the page (`/faq.html#concept-ground`).

The FAQ page hides the workspace sidebar (`body[data-page="faq"] .main` loses its
left margin) so the documentation tree and articles use the full width; the
topbar keeps a `Back to workspace` link. The page uses a softer blue-dark palette
scoped to `body[data-page="faq"]` (lighter than the control-room theme, muted
text, blue-tinted panels); the illustrations in `frontend/faq-images/` use the
same palette. Keep it in sync with `cli/README.md` and `ai/AGENTS.md`.

## Plan editor

`plan-edit.html` loads and saves plan YAML through
`GET/PUT /tests-api/api/feature/plan/source`. The plan detail view links to both
the plan editor and the Features editor.

## Create dialogs

The Features, Scan plans and Ecosystems lists expose New feature / New plan /
New ecosystem dialogs with Path and Name fields. Creation posts to the matching
source endpoint and then opens the new editor.

## Remove buttons

Feature, plan and ecosystem editors have a Remove button with a confirmation
dialog. Removal calls the matching DELETE source endpoint and returns to the
corresponding library. List rows do not expose removal.

## Auth and projects

`auth.js` injects the topbar Login control and registration/login dialog on every
page. First registration creates the organization and user together; the
HttpOnly `radar_user` cookie keeps the user signed in.

`projects.html` lists local projects with integration type and ecosystem/plan/feature
counts. `project-create.html` selects a desktop folder through the radar-central
folder browser and creates a `local_simlink` project.

Settings live at `/settings.html` with General, Account and Tokens tabs. The authenticated
profile name in the topbar links to Account settings.

The Add project page no longer offers a browser folder picker; it documents the
CLI `radar project attach` / `radar project detach` commands.

Feature, plan and ecosystem pages expose a project filter and project badge.
Project data comes from `GET /api/projects`; built-in projects cannot be removed.

The topbar shows the user's default project and links to Account settings. The
project filters preselect that default; `radar-project` is only visible when the
user selects it explicitly.

Eco units library lives at `/eco-units.html`; `/eco-unit-view.html?unit=<directory>`
shows the unit `description.yaml`. The catalogue API is under ecosystem
`/api/units` and `/api/units/{directory}/source`.

AI console settings live in the right panel: a project selector (default
project, falling back to `radar-project`) and New chat. Every message opens a
live SSE session against `/agent-api/` and displays comments from the Creator,
Verifier and Engineer as they work; the console is ecosystem-only. Sessions are
stored per user in radar-central (`chat_sessions` + `chat_messages`): the console
registers the agent session and appends its events through
`POST /api/chat/message`. The console restores the latest transcript on load and
shows the session name in the page footer. New chat deletes the stored session.
The ecosystem being worked on is kept from the `done` report, saved on the chat
session (`POST /api/chat/session?sessionId=...&ecosystem=...`) and sent back as
`ecosystem` so follow-up messages edit that ecosystem instead of creating one.

When a live session finishes, the Engineer report shows the ecosystem name as a
link to `/ecosystem-edit.html?ecosystem=<name>`, the project id, the ecosystem
file path under `projects/<project>/ecosystems/...`, the ground and check
results, and ends with "Work is done.". The same text is stored in the
transcript.

The AI console needs the user's provider settings: it loads
`GET /api/openapi-token` on start and shows a modal dialog asking for the
provider URL, model, temperature and token when they are missing (or the backend
answers 409). The same values are edited in Settings → Tokens and sent to the
agent server as a `provider` dict.
