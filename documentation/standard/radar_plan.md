# Radar Plan Language

Status: published standard, version 1.0.

This document defines **Radar Plan Language**. Plan files use the `.yaml`
extension.

A plan file describes one plan: an ordered list of feature entries. Each entry
names a feature, an RFL `.rfl` file in the same project, and the ecosystem that
feature runs against.

A plan adds no steps, imports, aliases or resources of its own. It only composes
existing features and ecosystems. Steps and scenarios belong to
[Radar Feature Language (RFL)](radar_language.md).

## 1. Plan shape

A plan is a YAML mapping:

```yaml
name: Radar http test plan
description: Verifies the HTTP steps against the self-testing REST server.

playlist:
  - feature: /tests/features/http.rfl
    ecosystem: /ecosystems/definitions/radar-http.json
```

The top-level fields are described one by one below. YAML comments are allowed.

## 2. Name

The required plan name. It can be any free-form text, including spaces, and does not have to match the file name. It is used by the API and UI.

```yaml
name: Radar http test plan
```

## 3. Description

An optional short explanation of what the plan verifies. When omitted, it
defaults to an empty string.

```yaml
description: Verifies the HTTP steps against the self-testing REST server.
```

## 4. Playlist

The required ordered list of entries in the plan, called the playlist. Each entry is a YAML mapping:

```yaml
playlist:
  - feature: /tests/features/http.rfl
    ecosystem: /ecosystems/definitions/radar-http.json
```

The entry fields are described below.

## 5. Feature

The required project-relative path to an RFL feature file, for example
`/tests/features/http.rfl`.

## 6. Ecosystem

The required project-relative path to an ecosystem definition file, for example
`/ecosystems/definitions/radar-http.json`.

## 7. Files and locations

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

## 8. Ordering and results

- Entries run **sequentially**, in the order written.
- Each entry runs its feature against its declared ecosystem.
- A failing feature does not stop the plan: the remaining entries still run.
- Repeating a feature entry runs it again.
- A plan is `PASSED` only when every feature entry passed.
- A plan is `FAILED` if any feature entry failed or could not run.
- If the plan itself is invalid (for example, a missing feature path), the plan
  fails; see §9.

Feature results (`PASSED`, `FAILED`, `SKIPPED`) are defined by
[Radar Feature Language (RFL)](radar_language.md).

## 9. Validation

A plan is invalid when:

- the file is not a YAML mapping;
- `playlist` is missing or is not a list;
- a feature entry is not a mapping;
- a `feature` or `ecosystem` value is missing or blank;
- the plan path is not under `tests/plans`, does not end in `.yaml`, or does not
  exist.

A plan does not re-declare feature imports. Each feature file is parsed and
validated on its own, including its step imports.

## 10. Relationship to features

```text
plan
  └── feature: /tests/features/http.rfl   → feature language: imports, scenarios, steps
      ecosystem: /ecosystems/definitions/radar-http.json → environment used for that run
```

- A plan references feature files; it does not embed them.
- A plan references ecosystem definition files; it does not define them.
- The same feature may appear in several plans or several times in one plan.
- Changing a feature file changes every plan that references it.
- The plan format is not part of Radar Feature Language (RFL) and has no imports
  or versions of its own.

## 11. Complete example

```yaml
name: Hello world example plan
description: Starts the hello world ground with one REST server and verifies the hello world endpoint.

playlist:
  - feature: /tests/features/showcase/hello-world.rfl
    ecosystem: /ecosystems/definitions/hello-world-ecosystem.json
```

A feature referenced by this plan lives at `tests/features/showcase/hello-world.rfl`
and is written in Radar Feature Language (RFL), including its step imports.
