# Changelog

## [0.3.0]

### Added

- Vault support: a Vault 1.21.4 dev unit with a healthchecked KV v2 mount, nine Vault steps covering health, secret write/read/update, versioned reads, listing, existence, deletion and waiting, plus self-test ecosystems, features, plans and resources for storing user credentials and application settings. A second integration feature starts a Python service that reads and writes Vault-backed settings. Generic docker services can now set environment variables, a command, explicit unit dependencies and a Docker healthcheck, so they can wait for Vault and receive its connection settings.
- New single-service GitLab Java example with a screenshot-driven tutorial covering the repository, token, runner, merge checks, Radar import, and step-by-step MR and main-pipeline image-tag flows.
- Plan and CI runs can receive string variables with `--var`; ecosystem definitions expand `{{NAME}}` placeholders, including optional `{{NAME|default}}` fallbacks, before a ground is rendered.
- Branches can store an auto-merge preference for GitLab merge requests. The create-branch dialog inherits a global user setting, the branch context menu has an auto-merge checkbox for changing the saved preference, and merge requests created from Radar are set to auto-merge when their pipeline succeeds.

### Changed

- Units, steps, libraries and runtimes now share one Radar Hub catalog in the control room. It supports search across names, descriptions, templates and parameters, filtering by kind, source and tags, custom-extension highlighting and example previews. Cards open dedicated extension detail pages with usage snippets, full descriptions, parameters, dependencies and definitions, shown with the same read-only code highlighting as the editor; while browsing the library the sidebar is hidden and the top bar exposes Projects and Settings. Every unit and every step now ships a usage-focused README with concrete resource paths, complete file examples, parameter tables and neutral sample data; unit definitions no longer duplicate `example` JSON, and the detail page renders README.md below the definition with Markdown tables, links and code blocks. The old Units, Steps and Runtimes library routes redirect into Radar Hub, while custom runtime management remains available from the Runtimes view.
- The extension registry now serves `/extensions` from the `radar_extensions` Docker volume instead of only the container image. Standard units, libraries, steps and runtimes live in a `builtin` layer and are refreshed when the image changes; user extensions live in a `custom` layer, are preserved across updates, and are merged into the same catalogs and URLs. Custom entries replace built-in entries with the same identity. The hub exposes CRUD endpoints under `/extensions/custom` for adding, updating and deleting custom units, steps, libraries and runtimes.
- Runners are now workspace-level: one runner can serve many projects, while each project references at most one runner. Settings has a Runners tab with connected runner status, last-seen time, start commands, deletion and a single default runner that is assigned to new projects. Project CI/CD pages show the current runner, let you choose from all registered runners, and send new-runner setup to Settings → Runners.
- AI navigation now has an expandable AI group with an MCP Radar page that provides harness-specific setup for Claude Code, Cursor, Codex, VS Code, Claude Desktop, DeepSeek Harness and other MCP clients. The page uses a VS Code-inspired landing layout with official harness logos and copyable configurations. The MCP server is now a deterministic local tool bridge with typed operations for projects, ecosystems, features, plans, resources, catalogs, plan runs and project READMEs; MCP project creation and listing no longer use user sessions or provider tokens. It also exposes workflow instructions and a `build_tested_microservice` prompt. The MCP page's short first prompt asks for a Python/PostgreSQL microservice; the detailed image-build, single-tag, test and README workflow comes from the MCP instructions. When a local project has no organization supplied, it is created for the first registered user's organization.
- CLI project context now uses a project ID; `--project-config radar-config.yaml` lets the CLI read `project.id` from the repository config. GitLab imports use that ID as the Radar project ID, and CLI commands no longer ask for an account email.
- Example CI jobs now build, run Radar and clean up the per-commit image directly in `.gitlab-ci.yml`; the separate test scripts are gone. They pass `--project-config radar-config.yaml`, the commit and the branch explicitly, and the notification image variable is now `RADAR_IMAGE_TAG`.
- Pipelines now shows branch, commit, commit message, status, merge request, last run, age and execution time. Rows open on click, deletion is separate, and the compact layout keeps all remaining columns aligned while dropping the merge request column.
- Project overview now puts the GitLab connection, current branch state and project facts up front, with a clearer README empty state. Project overview and editor pages share the same compact IDE-style Run toolbar, with an original code-file marker and matching Save control. Feature editor toolbars show one temporary-plan selector instead of separate feature and ecosystem inputs.
- Branch rows now open a submenu with select, merge request, pull, push and delete actions, each with its own icon. Pull and push are available directly from the branch picker.
- The reference GitLab project now demonstrates a two-job MR/main CI workflow with a stable `billing-service:prod-latest` dependency, per-commit `notifications-service` image tags, promotion of the tested main image to `prod-latest`, and removal of per-commit notification images after use.

### Fixed

- The Run toolbar keeps the same height when unpinned; the floating state no longer adds extra bottom padding around the controls.

### Removed

- Removed the old in-app AI console, the LangGraph agent server and the provider-token settings. MCP is now the only AI-facing surface.
