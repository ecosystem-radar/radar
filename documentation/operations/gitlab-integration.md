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

# GitLab integration

Radar imports a GitLab repository into a managed Git worktree. It uses the access
token for Git operations and for the GitLab merge-request API.

## Required token scopes

Create a personal access token, or a project/group access token, for a user that
has access to the repository. The token needs these scopes:

| Scope | Why Radar needs it |
| --- | --- |
| `read_repository` | Clone the repository and fetch it again, including checkout refresh and webhooks. |
| `write_repository` | Push branches created in Radar and delete remote branches. |
| `api` | Create GitLab merge requests when branches are merged in Radar. |

The token owner should have at least **Developer** access to the GitLab project.
If a branch is protected, the owner must also have permission to push to that
branch.

`sudo` is not needed. It lets an administrator act as another user through the
API, but it does not grant permission to clone the repository. A token with only
`sudo` fails the Radar checkout with:

```text
remote: You are not allowed to download code.
```

If you only need Radar to read the repository, `read_repository` is the minimum
scope. The normal GitLab integration also pushes branches and opens merge
requests, so it needs all three scopes above.

## Create the token in GitLab

Open **User settings → Access tokens** (or the project/group **Settings → Access
tokens** for a project token). Create a token named for Radar, choose the scopes
`read_repository`, `write_repository` and `api`, and copy the generated token.

Paste it into **Projects → Add GitLab project** or into the project's
**Settings → GitLab integration** page in Radar.

If GitLab runs in Docker and Radar runs in another container, use
`host.docker.internal` in the repository URL, for example:

```text
http://host.docker.internal:8929/your-group/reference-project.git
```

## CI builds

For a step-by-step single-service setup, see
[gitlab-java-example](../../examples/gitlab-java-example/README.md). For the CI
API, commit branches, and cleanup route see [CI builds](ci-builds.md).

## Checkout errors

- `401 Unauthorized` — the token is invalid, expired, or revoked.
- `403 You are not allowed to download code` — the token has no
  `read_repository` scope, or its owner cannot access the project.
- `403` with a merge-request API error — the token is missing the `api` scope.
- A push rejected by GitLab — the token has no `write_repository` scope, or its
  owner lacks permission on the branch.

Host rules and project access are checked by GitLab itself; the token scopes
above are the Radar-specific requirements.
