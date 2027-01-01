# gitlab-java-example

A complete, single-service example of connecting a Java project to Radar with
GitLab CI. It is intentionally smaller than
[`../reference-project`](../reference-project): one service, one image and two
GitLab jobs.

```text
Kafka payment event
        |
        v
notifications-service ──SMTP──> Mailpit
```

The service consumes a payment event from Kafka and sends the purchase email
through SMTP. Radar creates a fresh Kafka and Mailpit ground for every run and
checks that the email arrived.

The example runs the same Radar plan in two GitLab jobs. The difference is the
image tag and what happens to the image after the test:

```text
MR pipeline:   build snapshot → Radar test → delete snapshot
main pipeline: build prod-<sha> → Radar test → promote prod-latest → delete prod-<sha>
```

Section 7 walks through both flows with a concrete commit SHA.

## 1. Put the project in GitLab

In your GitLab instance open a group (or your personal namespace) and create a
blank project named `gitlab-java-example`. Do **not** enable **Initialize
repository with a README**: the repository must be empty, otherwise the first
push will be rejected because remote `main` already has a commit.

Replace `<gitlab-host>` and `<group>` below with your GitLab host and namespace,
then push this checkout to it:

```bash
git init -b main
git add .
git commit -m "Initial commit"
git remote add origin https://<gitlab-host>/<group>/gitlab-java-example.git
git push -u origin main
```

The screenshots use a local GitLab at `localhost:8929` with the group `lab`;
substitute your own instance values when following them.

When GitLab runs in Docker and Radar runs outside that container, use
`host.docker.internal` instead of `localhost` in the URL passed to Radar. Plain
`git push` can use `localhost`.

The repository contains everything GitLab needs:

- `radar-config.yaml` — project name and Radar project ID;
- `radar/` — ecosystem, feature, plan and test resources;
- `.gitlab-ci.yml` — the two GitLab jobs.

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
URL, token and branch are entered in this dialog. The CI job passes the relative
path to `radar-config.yaml`; the CLI reads `project.id` from it. The example
ships with a project ID that Radar uses on import; change it if it is already
used or if you want a different ID.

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

The same **auto-merge MR** checkbox is available in the branch's context menu,
so the saved preference can be changed after the branch is created.

Make a change on the branch and use the branch's **merge** action. Radar commits
and pushes the branch, then creates the GitLab merge request. The MR pipeline
builds a temporary snapshot image, runs Radar against it, and deletes it
afterwards. The MR can merge only when the pipeline succeeds; with auto-merge
enabled, GitLab merges it as soon as the pipeline turns green.

Section 7 shows the exact image tags, the main-pipeline promotion step and what
remains on the Docker host.

![Merge request with a passed pipeline](docs/images/gitlab-merge-request.webp)

After merge, GitLab runs the main pipeline. The GitLab pipelines page shows the
MR pipeline and the main pipeline that follows it.

![GitLab pipelines](docs/images/gitlab-pipelines.webp)

## 7. Done — the main scenario is complete

The main scenario is complete. You can now create new branches, make and push
changes, and merge them from Radar. The MR pipeline and the main pipeline run
automatically, and Radar keeps their CI builds on the Pipelines page.

Open the **Pipelines** page in Radar to see the retained CI builds for the
project.

![Radar Pipelines page](docs/images/radar-pipelines.webp)

The rest of this document is a detailed technical explanation, from a DevOps
perspective, of how the CI setup is wired and why the images are handled this
way. It is not required to operate the example; use it when adapting the pattern
to your own services.

## How the two pipelines handle images

The jobs `radar-mr` and `radar-main` run the same plan:
`tests/plans/payments/payment-email.yaml`. Only the image tag and the action
after the test differ.

| | MR pipeline | Main pipeline (push after merge) |
| --- | --- | --- |
| Trigger | MR created or updated | commit pushed to `main` |
| Image built | `notifications-service:radar-prod-snapshot-<sha>` | `notifications-service:prod-<sha>` |
| Radar runs against | the snapshot image | the `prod-<sha>` image |
| After Radar passes | MR can merge; snapshot is deleted | tested image is tagged `prod-latest`; `prod-<sha>` is deleted |
| After Radar fails | snapshot is deleted; MR stays blocked | `prod-<sha>` is deleted; `prod-latest` stays on the previous image |

`<sha>` is the full `CI_COMMIT_SHA` of that pipeline. The MR pipeline and the
main pipeline can have different SHAs because they run on different commits.

### Example: MR pipeline

Suppose the MR source commit is `a1b2c3d4e5f6`:

1. `radar-mr` builds `notifications-service:radar-prod-snapshot-a1b2c3d4e5f6`.
2. It runs Radar with
   `--var "RADAR_IMAGE_TAG=radar-prod-snapshot-a1b2c3d4e5f6"`.
3. Radar starts a fresh ground and tests that exact image. If the plan passes,
   GitLab allows the MR to merge.
4. The job's `after_script` deletes the snapshot image. It does this whether
   Radar passed or failed.
5. `notifications-service:prod-latest` is not changed.

### Example: main pipeline

After the MR is merged, suppose the new commit on `main` is `b2c3d4e5f6a7`:

1. `radar-main` builds `notifications-service:prod-b2c3d4e5f6a7`.
2. It runs Radar with `--var "RADAR_IMAGE_TAG=prod-b2c3d4e5f6a7"`.
3. If Radar passes, the job tags that tested image:
   `notifications-service:prod-b2c3d4e5f6a7` → `notifications-service:prod-latest`.
4. `after_script` deletes the per-commit tag. `prod-latest` remains.
5. If Radar fails, step 3 does not run. `after_script` still deletes the
   per-commit image, and `prod-latest` remains on the previous tested image.

### What remains on the Docker host

| Point | `prod-latest` | Temporary per-commit tag |
| --- | --- | --- |
| Before the MR | previous tested image | none for this MR |
| After the MR pipeline | unchanged | snapshot deleted |
| After a successful main pipeline | new tested image | `prod-<sha>` deleted |
| After a failed main pipeline | unchanged | `prod-<sha>` deleted |

Why it is done this way:

- every MR and main pipeline builds its own commit tag, so parallel pipelines do
  not overwrite each other;
- `prod-latest` is promoted only after the main test passes;
- promotion reuses the exact image that passed the test; it is not rebuilt;
- temporary tags are deleted so unused images do not accumulate;
- a manual Radar run without a variable uses `prod-latest`.

Radar gets the image from the ecosystem definition:

```text
notifications-service:{{RADAR_IMAGE_TAG|prod-latest}}
```

The CI jobs set the variable from the commit:

- MR job — `RADAR_IMAGE_TAG=radar-prod-snapshot-${CI_COMMIT_SHA}`;
- main job — `RADAR_IMAGE_TAG=prod-${CI_COMMIT_SHA}`.

You do not need to create GitLab CI/CD variables. The values are computed inside
`.gitlab-ci.yml`. The CI job passes the relative path to `radar-config.yaml`, the
commit and the branch directly:

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project-config radar-config.yaml \
  --commit "$CI_COMMIT_SHA" \
  --branch "$CI_MERGE_REQUEST_SOURCE_BRANCH_NAME" \
  --var "RADAR_IMAGE_TAG=${RADAR_IMAGE_TAG}"
```

The main job uses `CI_COMMIT_BRANCH` instead of
`CI_MERGE_REQUEST_SOURCE_BRANCH_NAME`.

## Reference

### 1. Use the same pattern in your project

Copy these pieces into your repository:

```text
radar-config.yaml
radar/
.gitlab-ci.yml
```

Then:

1. Replace the image build command with your own service build.
2. Keep the per-commit image tag in `RADAR_IMAGE_TAG`.
3. Pass it to Radar with `--var RADAR_IMAGE_TAG=...`.
4. On main, tag the tested image as `prod-latest` only after Radar succeeds.
5. Remove per-commit images in `after_script`.
6. Set the runner, GitLab token and **Pipelines must succeed** in GitLab.
7. Add the repository to Radar once, then work through Radar branches and MRs.

For a two-service flow with a stable dependency image and the same CI rules, see
[`../reference-project`](../reference-project). For the CI command and run
variables, see [`../../documentation/operations/ci-builds.md`](../../documentation/operations/ci-builds.md).

### 2. Run locally

Build the notification image and run the plan from the Radar CLI:

```bash
docker build -t notifications-service:prod-latest notification-service

radar plan run tests/plans/payments/payment-email.yaml \
  --project-config radar-config.yaml \
  --branch main
```

The project must already be imported into Radar. The plan uses the same `main`
checkout and the `prod-latest` image, exactly as a manual Radar run does.

### 3. Project layout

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
.gitlab-ci.yml
```

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
