# gitlab-java-example

A complete, single-service example of connecting a Java project to Radar with
GitLab CI. It is intentionally smaller than
[`../reference-project`](../reference-project): one service, one image and one
pipeline.

```text
Kafka payment event
        |
        v
notifications-service ──SMTP──> Mailpit
```

The service consumes a payment event from Kafka and sends the purchase email
through SMTP. Radar creates a fresh Kafka and Mailpit ground for every run and
checks that the email arrived.

The point of this example is the GitLab flow:

```text
main push:   build prod-<sha> → Radar test → promote prod-latest → delete prod-<sha>
MR pipeline: build radar-prod-snapshot-<sha> → Radar test → delete snapshot
```

## 1. Put the project in GitLab

Create a blank GitLab project named `gitlab-java-example` and push this
checkout to it.

```bash
git init -b main
git add .
git commit -m "Initial commit"
git remote add origin http://localhost:8929/lab/gitlab-java-example.git
git push -u origin main
```

When GitLab runs in Docker and Radar runs outside that container, use
`host.docker.internal` instead of `localhost` in the URL passed to Radar. Plain
`git push` can use `localhost`.

The repository contains everything GitLab needs:

- `radar-config.yaml` — project name and Radar project ID;
- `radar/` — ecosystem, feature, plan and test resources;
- `scripts/radar-test.sh` — the Radar CI command;
- `.gitlab-ci.yml` — the two GitLab jobs.

![GitLab project](docs/images/gitlab-project.webp)

## 2. Create a token for Radar

In GitLab open **User settings → Access tokens → Generate token → Legacy
token**. Give it a name such as `radar` and select:

- `read_repository`;
- `write_repository`;
- `api`.

Copy the token now; GitLab shows it only once. A project or group access token
with the same scopes also works.

![GitLab access token](docs/images/gitlab-access-token.webp)

## 3. Make sure a runner can run the jobs

Open **Settings → CI/CD → Runners** and check that a runner is online and
assigned to the project. The runner needs:

- a shell executor on the Docker host;
- access to the host Docker daemon;
- permission to run untagged jobs, or matching `tags:` on both jobs.

The example has no registry step: jobs build local tags on the runner host and
Radar reads those same images from Docker.

![GitLab runners](docs/images/gitlab-runners.webp)

## 4. Require a green pipeline before merging

Open **Settings → Merge requests → Merge checks** and enable **Pipelines must
succeed**. This is a GitLab project setting, not a `.gitlab-ci.yml` option. It
stops an MR from merging while its pipeline is running or failed.

![GitLab merge checks](docs/images/gitlab-merge-checks.webp)

## 5. Add the project to Radar

Install the Radar CLI on the runner host, then import the repository in Radar:

1. Open **Projects** and choose **Add GitLab project**.
2. Use the repository URL from the GitLab project.
3. Paste the token from step 2.
4. Choose the `main` branch.

Project name and Radar project ID come from `radar-config.yaml`; the repository
URL, token and branch are entered in this dialog. The CI script receives the
relative path to `radar-config.yaml` and the CLI reads `project.id` from it. The
example ships with a project ID that Radar uses on import; change it if it is
already used or if you want a different ID.

The token owner must have at least Developer access to the project.

![Add GitLab project in Radar](docs/images/radar-add-project.webp)

After import, Radar shows the project, its README and runs.

![Radar project](docs/images/radar-project.webp)

The optional webhook is configured in **Settings → GitLab integration**. A push
refreshes the Radar checkout for the UI; the CI command also refreshes the main
branches itself. Add a webhook secret in Radar and copy the generated URL to
GitLab **Settings → Webhooks** with **Push events** enabled.

![Radar GitLab integration](docs/images/radar-gitlab-settings.webp)

## 6. Create a branch and merge request

In Radar open the branch picker and choose **create new branch**. Start from
`main`, give the branch a name, and optionally enable **auto-merge MR when
pipeline succeeds**.

![Create a branch in Radar](docs/images/radar-create-branch.webp)

Make a change on the branch and use the branch's **merge** action. Radar commits
and pushes the branch, then creates the GitLab merge request. The MR pipeline:

1. builds `notifications-service:radar-prod-snapshot-<commit-sha>`;
2. runs Radar against that image;
3. removes the per-commit image.

The script passes the relative path to `radar-config.yaml` and the current
commit and branch explicitly:

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project-config radar-config.yaml \
  --commit "$commit" --branch "$branch" ...
```

The CLI reads `project.id` from the config. `commit` comes from `CI_COMMIT_SHA`
and `branch` from `CI_MERGE_REQUEST_SOURCE_BRANCH_NAME` (or `CI_COMMIT_BRANCH`
on main), with `git rev-parse HEAD` as the local commit fallback. `RADAR_COMMIT`
and `RADAR_BRANCH` override the resolved values. The CI log prints the commit
and branch before the run.

The MR can merge only after the pipeline succeeds. With the auto-merge checkbox
enabled, GitLab merges it as soon as the pipeline turns green.

![Merge request with a passed pipeline](docs/images/gitlab-merge-request.webp)

After merge, GitLab runs the main pipeline. The pipelines page shows the MR
pipeline and the main pipeline that follows it.

![GitLab pipelines](docs/images/gitlab-pipelines.webp)

## 7. What the main pipeline releases

The main job runs the same Radar test against
`notifications-service:prod-<commit-sha>`. When the test passes it:

1. tags that tested image as `notifications-service:prod-latest`;
2. removes the per-commit `prod-<commit-sha>` tag.

Only `notifications-service:prod-latest` remains after a successful main
pipeline. MR snapshot images are removed after their own tests, so multiple MRs
can run safely without overwriting one shared `radar-prod-snapshot` tag.

Radar receives the image tag through the run variable:

```text
notifications-service:{{RADAR_IMAGE_TAG|prod-latest}}
```

The default is used by manual Radar runs. CI sets the variable in the job:

- MR job — `RADAR_IMAGE_TAG=radar-prod-snapshot-<commit-sha>`;
- main job — `RADAR_IMAGE_TAG=prod-<commit-sha>`.

You do not need to create GitLab CI/CD variables for this. The values are
computed inside `.gitlab-ci.yml`. The cleanup is in the `EXIT` trap in
`scripts/radar-test.sh`; it runs only when the CI job sets
`RADAR_CLEANUP_TEST_IMAGE=1`.

## 8. Use the same pattern in your project

Copy these pieces into your repository:

```text
radar-config.yaml
radar/
scripts/radar-test.sh
.gitlab-ci.yml
```

Then:

1. Replace the image build command with your own service build.
2. Keep the image tag in `RADAR_IMAGE_TAG`.
3. Pass it to Radar with `--var RADAR_IMAGE_TAG=...`.
4. Build and clean per-commit images in the job that runs Radar.
5. Set the runner, GitLab token and **Pipelines must succeed** in GitLab.
6. Add the repository to Radar once, then work through Radar branches and MRs.

For a two-service flow with a stable dependency image and the same CI rules, see
[`../reference-project`](../reference-project). For the CI command and run
variables, see [`../../documentation/operations/ci-builds.md`](../../documentation/operations/ci-builds.md).

## Run locally

Build the notification image and run the plan from the Radar CLI:

```bash
docker build -t notifications-service:prod-latest notification-service

radar plan run tests/plans/payments/payment-email.yaml \
  --project 3a61e2eb-35bc-4d07-bc74-b8535535c12d \
  --branch main
```

The project must already be imported into Radar. The plan uses the same `main`
checkout and the `prod-latest` image, exactly as a manual Radar run does.

## Project layout

```text
radar-config.yaml
notification-service/              # Java service and Dockerfile
radar/
  ecosystems/
    definitions/payment-email.json
    resources/config/notifications-service/application.yaml
  tests/
    features/payments/payment-email.rfl
    plans/payments/payment-email.yaml
    resources/payments/
      mailpit.yaml
      payment-event.json
scripts/radar-test.sh
.gitlab-ci.yml
```

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
