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

radar uses one path contract for every file-backed entity. The file identity is
independent of the branch; the branch is an explicit resolution context.

## Internal IDs

An entity ID is always the complete project-relative file path with a leading
slash and the project id, exactly as before:

```text
/<projectId>/<project-relative file path>
```

Examples:

```text
/00000000-0000-0000-0000-000000000001/tests/features/mysql.rfl
/00000000-0000-0000-0000-000000000001/tests/plans/dev/radar-mysql-testing.yaml
/00000000-0000-0000-0000-000000000001/ecosystems/definitions/radar-mysql.json
/00000000-0000-0000-0000-000000000001/tests/resources/radar/db/radar-db-connection.yaml
```

The same ID resolves to the same file path in every branch. Branch id is never
embedded in an entity ID.

## Branch context

Every file operation also receives a `branchId` (the string ID from
`project_branches`). The physical file is:

```text
<projectsRoot>/<projectId>/<branchId>/radar/<project-relative file path>
```

The fixed `radar/` folder inside the branch is the content root for Radar-owned
files. It never appears in entity IDs, UI paths, document references or branch
context; application source code can live outside it at the branch root. There is
no configurable project folder. The branch folder is the branch ID string, never
the human branch name. Human names (`main`, `feature/login`) are labels stored in
`project_branches.name` and shown only in the UI.

A branch has a `kind`: `main`, `normal` or `commit`. Local projects have a single
writable main branch: local edits go directly to it and local projects do not
create branches. GitLab projects may have several main branches, and each GitLab
main branch is immutable: its files cannot be changed directly; changes reach it
through a normal branch and a GitLab merge request. The oldest main branch is the
repository base.

A `commit` branch is a local read-only snapshot pinned to one commit of a source
branch. It stores the commit id, the source branch name and an optional relative
GitLab merge request path. It is never pushed to GitLab. Deleting a commit branch
also deletes its plan runs.
Files inside any branch always reference files in that same branch through
project-relative document references.

## Document references

Inside project documents (`.rfl` features, plan `.yaml` files, ecosystem JSON
and resources), file references are project-relative paths with a leading slash,
without the project id and without the branch id:

```text
/<project-relative file path>
```

Examples:

```yaml
features:
  - feature: /tests/features/redis.rfl
    ecosystem: /ecosystems/definitions/radar-redis.json
```

```text
Aliases:
  db: '/tests/resources/radar/db/radar-db-connection.yaml'
```

Ecosystem JSON uses the same form for its resources, for example
`/ecosystems/resources/http/get-user.json`. The loader prepends the project id
and resolves the file in the branch whose plan/feature/ecosystem is being used.
Resource APIs address a file by its full `resourceId` plus `branchId`; an API
list of project resources takes the folder resourceId (`/<projectId>/tests/resources`
or `/<projectId>/ecosystems/resources`). A document in one branch cannot reference files
in another branch.

## Branch worktrees

Each project is a Git repository:

```text
<projectsRoot>/<projectId>/<baseBranchId>/.git
<projectsRoot>/<projectId>/<branchId>/.../.git   # worktree
```

The oldest main branch is the normal checkout. Local projects use only this main
checkout and do not create additional branches. For GitLab projects, every additional
branch, including other main branches and temporary commit branches, is a Git
worktree in its own branch-ID-named directory; merging a normal branch creates a
GitLab merge request. Branch names cannot be renamed.

## Hierarchy

```text
project root:        /<projectId> (contains branch worktrees)
branch root:         /<projectId>/<branchId>
radar content root:  /<projectId>/<branchId>/radar
public feature id:   /<projectId>/tests/features/<path>.rfl
public plan id:      /<projectId>/tests/plans/<path>.yaml
public ecosystem id: /<projectId>/ecosystems/definitions/<name>.json
test resource id:    /<projectId>/tests/resources/<path>
ecosystem resource:  /<projectId>/ecosystems/resources/<path>
```

The runner mirrors this as:

```text
work/projects/<projectId>/<branchId>/radar/<project-relative path>
```

Grounds and their Docker components include the branch id in their names so
equal ecosystems in different branches cannot collide.
