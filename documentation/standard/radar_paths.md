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

# Project paths

radar uses one path contract for every file-backed entity.

## Internal IDs

An entity ID is always the complete project-relative file path with a leading
slash and the project id:

```text
/<projectId>/<project-relative file path>
```

Examples:

```text
/00000000-0000-0000-0000-000000000001/tests/features/radar/mysql.rfl
/00000000-0000-0000-0000-000000000001/tests/plans/radar/radar-mysql-testing.yaml
/00000000-0000-0000-0000-000000000001/ecosystems/radar-mysql/radar-mysql.json
/00000000-0000-0000-0000-000000000001/tests/resources/radar/db/radar-db-connection.yaml
```

The physical file is under the configured projects root:

```text
<projectsRoot>/<projectId>/<project-relative file path>
```

No scopes, drafts, aliases or name-based lookups are part of the path.

## Document references

Inside project documents (`.rfl` features, plan `.yaml` files and test-step
resources), file references are also project-relative paths with a leading
slash, but without the project id:

```text
/<project-relative file path>
```

Examples:

```yaml
features:
  - feature: /tests/features/radar/redis.rfl
    ecosystem: /ecosystems/radar-redis/radar-redis.json
```

```text
Aliases:
  db: '/tests/resources/radar/db/radar-db-connection.yaml'
```

The document loader prepends the project id from the containing project. For
example, `/tests/features/radar/mysql.rfl` inside project
`00000000-0000-0000-0000-000000000001` becomes the internal ID
`/00000000-0000-0000-0000-000000000001/tests/features/radar/mysql.rfl`.

## Hierarchy

```text
project root:    /<projectId>
feature:         /<projectId>/tests/features/<path>.rfl
plan:            /<projectId>/tests/plans/<path>.yaml
ecosystem:       /<projectId>/ecosystems/<name>/<name>.json
test resource:   /<projectId>/tests/resources/<path>
ecosystem resource: /<projectId>/ecosystems/<name>/resources/<path>
```
