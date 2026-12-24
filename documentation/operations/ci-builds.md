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
delete the commit branch. The branch selector keeps the short commit branch name
and shows the same status badge; editors show a visible `read-only (ci-build)`
note.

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

3. After a successful result the client deletes the commit branch. Deleting it
   also deletes its plan runs and worktree. Failed or stopped runs leave the
   branch in place so it stays visible under **ci-builds** for inspection. The
   branch API includes the latest run as `buildStatus`, and the branch selector
   shows it next to the commit branch. A later CI retry for the same commit
   reuses that branch; if it passes, the branch is deleted. If the client dies
   or loses the terminal result, the leftover branch is removed by the cleanup
   route.

## Cleanup route

`CICleanupRoute` is an Apache Camel route that runs on a cron schedule every
30 minutes. It removes leftover commit branches together with their worktrees
and plan runs. A branch whose latest run did not fail is removed after 6 hours;
a branch whose latest run is `FAILED` or `STOPPED` is kept for 2 days (48 hours)
before removal. It does not store cron state in the database. The defaults can
be overridden with `RADAR_CI_CLEANUP_SCHEDULE`,
`RADAR_CI_CLEANUP_SUCCESS_AGE_HOURS` and
`RADAR_CI_CLEANUP_FAILURE_AGE_HOURS`.

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project reference-project \
  --email user@gmail.com \
  --branch main
```

`radar ci run` uses `CI_COMMIT_SHA` and `CI_COMMIT_REF_NAME` when running in
GitLab CI; `--commit` and `--branch` override them. It exits non-zero when the
plan fails or polling times out.
