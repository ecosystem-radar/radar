# radar plan

Status: published standard, version 1.0.

This document defines the **radar plan**: a YAML document that selects feature files and
the ecosystem each one runs against. It defines the plan format and its meaning; it
does not define steps or scenarios. Those belong to
[Radar Feature Language (RFL)](radar_language.md).

## 1. Scope

A plan is an ordered list of feature entries. Each entry names:

- a **feature**: an RFL `.rfl` file in the same project;
- an **ecosystem**: the environment that feature runs against.

A plan adds no steps, imports, aliases or resources of its own. It only composes
existing features and ecosystems.

## 2. Files and locations

Plan files live under a project's test tree:

```text
<project>/tests/plans/**/*.yaml
```

- Any folder and any file name are allowed.
- The extension must be `.yaml`.
- Plan paths are relative to `tests/plans` and are used by the API and UI, for
  example `prod/radar-full-regression.yaml`.
- Files are UTF-8 YAML.

A plan belongs to a project; feature paths inside the plan are relative to that
project's `tests/features` directory.

## 3. Document shape

A plan is a YAML mapping:

```yaml
name: radar-http-testing
displayName: Radar HTTP self-testing
description: Verifies the HTTP steps against the self-testing REST server.

features:
  - feature: /tests/features/http.rfl
    ecosystem: /ecosystems/definitions/radar-http.json
```

Top-level fields:

| Field | Required | Meaning |
| --- | --- | --- |
| `name` | yes | Stable plan name, used by the API and UI. |
| `displayName` | no | Human-readable title. Defaults to `name`. |
| `description` | no | Short explanation of what the plan verifies. Defaults to empty. |
| `features` | yes | Ordered list of feature entries. |

Feature entry fields:

| Field | Required | Meaning |
| --- | --- | --- |
| `feature` | yes | Project-relative feature path, for example `/tests/features/http.rfl`. |
| `ecosystem` | yes | Project-relative ecosystem file path, for example `/ecosystems/definitions/radar-http.json`. |

YAML comments are allowed.

## 4. Ordering and results

- Entries run **sequentially**, in the order written.
- Each entry runs its feature against its declared ecosystem.
- A failing feature does not stop the plan: the remaining entries still run.
- Repeating a feature entry runs it again.
- A plan is `PASSED` only when every feature entry passed.
- A plan is `FAILED` if any feature entry failed or could not run.
- If the plan itself is invalid (for example, a missing feature path), the plan fails;
  see §5.

Feature results (`PASSED`, `FAILED`, `SKIPPED`) are defined by
[Radar Feature Language (RFL)](radar_language.md).

## 5. Validation

A plan is invalid when:

- the file is not a YAML mapping;
- `features` is missing or is not a list;
- a feature entry is not a mapping;
- a `feature` or `ecosystem` value is missing or blank;
- the plan path is not under `tests/plans`, does not end in `.yaml`, or does not
  exist.

A plan does not re-declare feature imports. Each feature file is parsed and validated
on its own, including its step imports.

## 6. Relationship to features

```text
plan
  └── feature: /tests/features/http.rfl   → feature language: imports, scenarios, steps
      ecosystem: /ecosystems/definitions/radar-http.json → environment used for that run
```

- A plan references feature files; it does not embed them.
- A plan references ecosystem definition files; it does not define them.
- The same feature may appear in several plans or several times in one plan.
- Changing a feature file changes every plan that references it.
- The plan format is not part of Radar Feature Language (RFL) and has no imports or
  versions of its own.

## 7. Complete example

```yaml
name: show-case-plan
displayName: Hello world example plan
description: Starts the hello world ground with one REST server and verifies the hello world endpoint.

features:
  - feature: /tests/features/showcase/hello-world.rfl
    ecosystem: /ecosystems/definitions/hello-world-ecosystem.json
```

A feature referenced by this plan lives at `tests/features/showcase/hello-world.rfl` and
is written in Radar Feature Language (RFL), including its step imports.
