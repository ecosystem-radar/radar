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

# CI builds

For complete working examples, see the
[GitLab Java CI example](../../examples/gitlab-java-example/README.md) and the
[reference project](../../examples/reference-project/README.md).

Radar can run a plan against one Git commit without changing a main branch.
It creates a read-only **commit branch**: a local branch pinned to the commit,
based on the branch named by the caller. Commit branches are not pushed to GitLab.

## Branch kinds

- `main` — read-only for GitLab projects; local projects can edit it directly.
- `normal` — a normal writable branch, pushed to GitLab for GitLab projects.
- `commit` — a temporary read-only branch with `commitId`, `sourceBranch`, and
  an optional `mergeRequest` path. It is shown under **ci-builds** in the branch
  selector.

The project has a separate **Pipelines** page under **CI/CD**. It lists retained
CI builds for all branches, with commit, merge request, status, last run time,
branch age and actions to open the branch, open GitLab pipelines to rerun, or
delete the commit branch. Commit branches are opened from Pipelines; the normal
branch selector only lists main and normal branches. When a commit branch is
open, the branch trigger shows its short name and status badge, and editors show
a visible `read-only (ci-build)` note.

## CI flow

The CLI implements this sequence in `radar ci run`:

1. Refresh all main branches in the GitLab checkout:

```http
POST /api/ci/refresh-main-branches
{ "planId": "/<projectId>/tests/plans/...yaml" }
```

2. Create or reuse the commit branch and start the plan:

```http
POST /api/ci/commit-branches
{
  "planId": "/<projectId>/tests/plans/...yaml",
  "commitId": "<sha>",
  "sourceBranch": "main",
  "mergeRequest": "/group/project/-/merge_requests/4"
}
```

`mergeRequest` is optional. When it is omitted, Radar resolves the merge request
associated with the commit through the GitLab API using the token stored at
import. The branch remembers the relative path; Radar joins it with the saved
GitLab base URL for the UI link.

The endpoint returns the branch and the queued plan run immediately. The client
polls `/api/feature/plan/history/{runId}` itself until `PASSED`, `FAILED`, or
`STOPPED`. Polling timeout defaults to 10 minutes and can be set in
`~/.radar/runner/config.yaml`:

```yaml
ci:
  pollTimeoutSeconds: 600
```

3. The client does not delete the commit branch after the result. Successful and
   failed/stopped runs stay visible under **Pipelines** for 2 days for
   inspection. The branch API includes the latest run as `buildStatus`, and the
   branch selector shows it next to the commit branch. A later CI retry for the
   same commit reuses that branch. Central cleanup removes the branch and its
   plan runs after 2 days.

## Merge request and main pipelines

A GitLab project can run two related pipelines:

- a merge request pipeline builds a candidate image and runs Radar against that
  candidate plus stable dependencies;
- a main pipeline runs after merge, builds the production tag and runs Radar
  again against production images.

This is a GitLab workflow, not a Radar-only switch. In GitLab:

- enable merge request pipelines for the project;
- enable the **Pipelines must succeed** merge check so an MR cannot merge while
  its pipeline is red;
- define the image-tag contract in the project's `.gitlab-ci.yml` and pass the
  tags to `radar ci run` with `--var` as shown below;
- give each merge request a unique image tag (for example, derived from
  `CI_COMMIT_SHA`) so parallel MR pipelines cannot overwrite each other's images;
- promote a main-branch image to a mutable deployment tag such as `prod-latest`
  only after its tests pass, then remove the per-commit image tag;
- remove merge-request per-commit images after their tests so they do not
  accumulate on the Docker host.

A branch can carry an auto-merge flag. When Radar creates a GitLab merge request
for such a branch, it enables GitLab auto-merge, so the MR merges once its
pipeline succeeds. The create-branch dialog takes its default from the user
setting **Settings → General → Auto-merge merge requests**. The checkbox in a
normal branch's context menu changes the saved flag for that branch.

See the reference project's
[CI workflow](../../examples/reference-project/README.md#ci-workflow)
for a complete two-service example with stable and candidate image tags. For a
step-by-step single-service setup, see
[gitlab-java-example](../../examples/gitlab-java-example/README.md).

## Run variables

A CLI run command accepts repeatable `--var NAME=VALUE` options. Values are
strings and stay attached to the plan run; the runner receives them when it
starts a ground.

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project <project-id> \
  --branch <branch> \
  --commit <commit-sha> \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var RADAR_IMAGE_TAG=radar-prod-snapshot-<commit-sha>
```

The same option works for `radar plan run`, `radar plan start` and
`radar feature run`. Values supplied on the command line take precedence over
defaults. In a GitLab MR pipeline, `--branch` should identify the MR source
branch. Pass the current commit with `--commit` as well; the example jobs pass
both values explicitly. They also pass `--project-config radar-config.yaml`; the
CLI reads `project.id` from that file, so CI does not need to resolve a project
by name.

Ecosystem definitions can use placeholders in their string values:

```json
{
  "docker-services": [
    { "name": "billing-service", "image": "billing-service:{{IMAGE_TAG_STABLE_ENV|prod-latest}}" },
    { "name": "notifications-service", "image": "notifications-service:{{RADAR_IMAGE_TAG|prod-latest}}" }
  ]
}
```

- `{{NAME}}` is replaced with the matching run variable.
- `{{NAME|default}}` uses the default when `NAME` is not supplied.
- Placeholders are expanded in every ecosystem definition, before the ground is
  rendered.
- A placeholder without a value or default fails the ground start with the
  missing variable name.
- Placeholders in mounted ecosystem resource files are not expanded by this
  feature.

The variables are stored in the plan run state so a run shows which image tags
it used.

## Cleanup route

`CICleanupRoute` is an Apache Camel route that runs on a cron schedule every
30 minutes. It removes commit branches together with their worktrees and plan
runs after 2 days (48 hours). Successful and failed/stopped branches have the
same default retention. It does not store cron state in the database. The
defaults can be overridden with `RADAR_CI_CLEANUP_SCHEDULE`,
`RADAR_CI_CLEANUP_SUCCESS_AGE_HOURS` and
`RADAR_CI_CLEANUP_FAILURE_AGE_HOURS` (both default to 48).

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project <project-id> \
  --branch main \
  --commit <commit-sha>
```

The example CI jobs pass `--project-config`, `--commit` and `--branch`
explicitly. When they are omitted, `radar ci run` can fall back to
`CI_COMMIT_SHA` and `CI_COMMIT_REF_NAME` in GitLab CI; explicit options override
those fallbacks. It exits non-zero when the plan fails or polling times out.
