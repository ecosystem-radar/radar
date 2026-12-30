# Radar Feature Language (RFL)

Status: published standard, version 1.0.

This document defines **Radar Feature Language (RFL)**: the syntax and semantics of
`.rfl` files, how steps are imported and matched, and how a feature is executed.
RFL is the language used in `.rfl` files.
It is the reference for writing features, step definitions and tooling.

Radar Feature Language (RFL) is defined by this document. It uses familiar keywords, but
it has its own grammar, imports and versioning.

## 1. Scope

A feature file describes one feature: a named set of scenarios. A scenario is an
ordered list of steps. Each step is an English sentence produced from a versioned step
definition.

The language covers:

- comments, including the license header;
- versioned step imports;
- the feature declaration and description;
- aliases;
- background steps;
- scenarios;
- steps and step continuations;
- `On fail:` diagnostics;
- step matching and parameters.

Plans are a separate YAML format, defined in [radar_plan.md](radar_plan.md).
Ecosystems and resources are separate formats too.

## 2. Files and locations

Feature files live under a project's test tree:

```text
<project>/tests/features/**/*.rfl
```

Any folder and file name is allowed. Feature references are project-relative paths
starting with `/tests/features/` and are used by plans and the API (for example
`/tests/features/http.rfl`).

Step resources live under the project's resource root and are referenced as project-relative paths starting with `/tests/resources/`:

```text
<project>/tests/resources/**
```

A step parameter that names a file (for example `'/tests/resources/radar/http/get-user/parameters.json'`)
is a project-relative path, not a path relative to the feature file.

Step definitions are shipped by radar:

```text
radar-core-steps/src/scansteps/<family>/<step>/version_<x>/resources/definition.yaml
```

Feature files are UTF-8.

## 3. Source layout

A feature file has this shape:

```text
<license and comments>

import <package>@<version>
import <package>@<version>

Feature: <feature name>
  <feature description>

  Aliases:
    <alias>: '<value>'

  Before every feature:
    <background steps>

  Scenario: <scenario name>
    <steps>
    On fail:
      <Verify steps>
```

The order is significant:

1. comments/license;
2. imports;
3. exactly one `Feature:` declaration;
4. optional description;
5. optional `Aliases:` block;
6. optional background;
7. one or more scenarios, each with an optional `On fail:` block.

Imports must appear before `Feature:`. A file with an import after `Feature:` is
invalid.

## 4. Comments, blank lines and tags

- A line whose first non-space character is `#` is a comment and is ignored. This is
  how the Apache-2.0 license header is written.
- Blank lines are ignored between sections and between steps. A blank line also ends
  an `Aliases:` block.
- A line whose first non-space character is `@` is ignored. Tags are reserved; they do
  not currently change execution.
- Comments are not allowed inside an `Aliases:` block.

## 5. Imports

Every step a feature uses must be imported, by package and version, after the license
and before `Feature:`:

```text
import <package>@<version>
```

Example (using radar's shipped step library):

```text
import radar.core.http.get@1.0.0X1.0
import radar.core.http.request-header@1.0.0X1.0
import radar.core.http.status@1.0.0X1.0
import radar.core.json.path-equals@1.0.0X1.0
```

Rules:

- **One import per line.** The keyword is `import`.
- **The version is mandatory.** `import example.component` is invalid.
- Package and version characters are `A-Z a-z 0-9 . _ -`. Radar's published
  extensions use `<product-version>X<adapter-version>`; see
  [extension_versioning.md](extension_versioning.md).
- A package + version pair may be imported **once per feature file**. A second
  import of the same pair is an error. Different target versions of the same package
  may coexist in one feature, for example PostgreSQL `12X1.0` and `17X1.0`.
- The package is an opaque identifier. The runner resolves the exact
  `package` + `version` declared in a step definition; it does **not** require a
  particular prefix or derive anything from the package text.
- Every import must resolve to a registered step definition. An unknown import fails
  the feature before it runs.
- The same step package may be imported with different versions in different
  files or in one file when the scenario explicitly targets multiple product
  versions.

### Package names

Package names are chosen by the step provider; this standard does not prescribe a
prefix or naming scheme. The examples in this document use radar's shipped step
library, whose own package names are documented with that library.

A project may define any package, for example:

```text
import example.component@1.0.0X1.0
```

as long as a step definition declares `package: "example.component"` and
`version: "1.0.0X1.0"`.

## 6. Feature declaration and description

```text
Feature: <name>
  <description line>
  <description line>
```

- `Feature:` is required and must be written exactly once with that spelling.
- The name is the text after the colon, trimmed.
- Following lines are the description until the first `Aliases:`, background,
  `Scenario:` or step line.
- Description lines are joined with a single space when exposed by the API/UI.
- Empty description is allowed.

## 7. Aliases

Aliases give short names to repeated URLs, resource paths or other text:

```text
Aliases:
  api: 'http://radar-http-server'
  parameters: '/tests/resources/radar/http/get-user/parameters.json'
```

- `Aliases:` is optional and normally follows the feature description.
- Each entry is `<name>: <value>`. Values may be quoted with `'...'` or `"..."`;
  quotes are removed.
- The block ends at a blank line or at the next section/keyword.
- Alias names are case-sensitive.
- `$name` is replaced everywhere in the body before parsing. Replacements are applied
  longest-name-first so `$http` does not corrupt `$http-server`.
- Use aliases in steps, for example `Send HTTP GET request to '$api/users'`.
- Alias values are plain text; aliases are not imports and are not versioned.

## 8. Background steps

A background is a set of steps that runs before every scenario:

```text
Before every feature:
  Given Set HTTP request header "X-Test" to "abc"
```

`Background:` is a synonym for `Before every feature:`.

- A background must be declared before the first `Scenario:`.
- Its steps are copied to the front of every scenario in the file.
- Background steps must be imported like any other step.
- A file may declare one background; keep it small and deterministic.

## 9. Scenarios

```text
Scenario: <name>
  <steps>
```

- A feature contains one or more scenarios.
- A scenario name is the text after the colon, trimmed; duplicate names are allowed.
- Scenario steps run in written order.
- A scenario may end with one optional `On fail:` block; see "On fail diagnostics"
  below. It is not part of the normal step sequence.
- Each scenario gets a fresh step context (request body, response body, headers,
  captured parameters); state does not leak between scenarios.
- `Scenario Outline`, `Examples`, `Rule`, data tables and doc strings are not part of
  Radar Feature Language (RFL).

## 10. Steps

A step is a keyword followed by whitespace and the step text:

```text
Given Send HTTP GET request to '$api/users'
When  Poll Kafka topic 'orders' for '20s' waiting for message
Then  HTTP response status equals '200'
And   Response body is JSON and has field 'name' equal to 'Jessica'
But   ...
```

Keywords are `Given`, `When`, `Then`, `And`, `But`; matching of the keyword is
case-insensitive. Use `Given` for setup, `When` for actions, `Then` for assertions,
`And`/`But` to continue the previous meaning. `Verify` is an additional keyword
allowed only inside an `On fail:` block.

Rules:

- A step must be inside a scenario or a background. A step outside both is an error.
- The step text is everything after the keyword, trimmed.
- A step may continue on following lines. A following line that is indented
  **deeper** than the step's own line and is not a `Feature:`, `Scenario:`,
  `Before every feature:`, `Background:` or `On fail:` declaration is appended to
  the previous step's text, joined with one space.
  - A continuation may itself start with `Given`/`When`/...; because continuation is
    checked before step parsing, it is still a continuation.
  - Blank lines are ignored; continuation is determined by indentation.
- Steps are matched against imported step definitions (see §11).
- A step that matches no imported definition stops the run **before** execution: the
  feature fails and no step is executed.

### On fail diagnostics

A scenario may end with one optional `On fail:` block. It contains diagnostic checks
that run only when a normal scenario step has failed:

```text
Scenario: Payment is stored and the buyer receives an email
  Then Wait for email ...
  Then Email body contains ...
  Then Find any sql row in database ...
  Then Redis key 'email-template:purchase' exists ...

  On fail:
    Verify Find any sql row in database ...
    Verify Redis key 'email-template:purchase' exists ...
```

Rules:

- Only `Verify` steps are allowed inside `On fail:`.
- If the scenario fails, all Verify steps run after the normal step sequence in the
  same ground and step context. A failed Verify does not stop the following Verify
  steps.
- The scenario outcome does not change: it remains FAILED because of its original
  failure. The original failed step and its error remain the primary result; Verify
  results are reported separately as diagnostics.
- The block does not run when the scenario passes. Keep success-path assertions in
  the normal steps and use On fail for additional failure diagnostics.
- On fail steps must be imported like any other step, and may continue on
  deeper-indented lines using the same rules as normal steps.

## 11. Step definitions and matching

Each step is implemented by a definition resource:

```yaml
name: "http-get"
type: "http"
group: "http"
description: "Send an HTTP GET request."
tags: ["http", "rest", "api", "request", "action"]
package: "radar.core.http.get"
version: "1.0.0X1.0"
stepDefinition:
  - "Send HTTP GET request to '{url: String}' with parameters '{parameters: File}'"
parameters:
  - name: "url"
    description: "Full target URL"
    required: true
    type: "String"
  - name: "parameters"
    description: "Query parameters JSON under tests/resources"
    required: true
    type: "File"
```

- `package` and `version` identify what a feature imports.
- `tags` is an optional list of lowercase labels used by Radar Hub for search,
  filters, cards and related items. Include the standard group/type name and useful
  synonyms such as `database`, `db` or `nosql`.
- `stepDefinition` is one or more English templates.
- A template is compiled to an anchored, case-insensitive regular expression:
  - `{name}` or `{name: Type}` inside `'...'` captures text up to the next single quote;
  - the same placeholder inside `"..."` captures text up to the next double quote;
  - an unquoted placeholder captures minimally.
- For example, `Send HTTP GET request to '{url: String}'` matches
  `Send HTTP GET request to 'http://radar-http-server/users'` and captures the URL.
- The type after the colon is documentation for the template. Feature files continue to
  supply only the value; they never write the type.
- Quotes are not escaped inside captures; prefer the quote style that does not appear
  in the value, or put values in a resource file.
- Placeholder names become step parameters and are passed to the step implementation.
- Each parameter declares `type`:
  - `String` — literal text, the default when `type` is omitted;
  - `File` — a `/tests/resources/...` path that must point to an existing regular file;
  - `Directory` — a `/tests/resources/...` path that must point to an existing directory.
- `File` and `Directory` values are validated before the step implementation runs.
- Step text is matched after alias expansion and continuation joining. Leading and
  trailing whitespace is ignored.
- The first matching imported definition is used. Keep templates unambiguous when two
  imported packages could match the same sentence.

## 12. Complete example

```text
# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.

import radar.core.http.delete@1.0.0X1.0
import radar.core.http.get@1.0.0X1.0
import radar.core.http.request-header@1.0.0X1.0
import radar.core.http.response-header@1.0.0X1.0
import radar.core.http.status@1.0.0X1.0
import radar.core.json.path-equals@1.0.0X1.0

Feature: HTTP REST server
  Verify HTTP methods against the self-testing REST server.

  Aliases:
    http: 'http://radar-http-server'

  Before every feature:
    Given Set HTTP request header "X-Test" to "abc"

  Scenario: GET with query parameters and headers
    Given Send HTTP GET request to '$http/users'
        with parameters '/tests/resources/radar/http/get-user/parameters.json'
    Then HTTP response status equals '200'
    Then Response body is JSON and has field 'name' equal to 'Jessica'
    Then HTTP response header "X-Answer" equals "ok"

  Scenario: DELETE with query parameters
    Given Send HTTP DELETE request to '$http/users/1'
          with parameters '/tests/resources/radar/http/delete-user/parameters.json'
    Then HTTP response status equals '204'
```

## 13. Style conventions

These are repository conventions, not parser requirements:

- Keep every physical line at 120 characters or less. Split long steps at natural
  clause boundaries onto deeper-indented continuation lines.
- Write steps as short, human-readable English clauses.
- Quote resource paths, connection paths and values.
- Prefer aliases for long or repeated values.
- Put the Apache-2.0 license header at the top, then imports.
- Keep features deterministic: no sleeps, no manual ordering, no shared mutable state
  between scenarios.
- Feature files and step definitions are English-only.

## 14. Explicitly unsupported

The following are not part of Radar Feature Language (RFL):

- `Scenario Outline` / `Examples`;
- data tables attached to steps;
- doc strings (`"""`);
- `Rule:`;
- tags with execution semantics (line-start `@` is ignored);
- imports after `Feature:`;
- multiple versions of one step package in one feature;
- sharing step context between scenarios;
- parallel execution of scenarios inside one feature.
