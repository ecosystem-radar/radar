# reference-project

A small Java reference project that shows the complete Radar workflow for a
typical payment flow:

```text
Kafka payment event
        |
        v
billing-service ──HTTP──> notifications-service ──SMTP──> Mailpit
        |                         |
        v                         v
   PostgreSQL                   Redis
   (payments)              (email template)
```

The repository contains both services, the Radar ecosystem, an RFL feature and a
GitLab pipeline. The pipeline builds the two images and then calls the Radar CLI
to run the feature. The feature starts a fresh Docker ground and checks:

- a payment event was published to Kafka;
- billing saved the payment in PostgreSQL;
- notification generated and cached the email template in Redis;
- Mailpit received the rendered email.

The Java and RFL files contain comments at the points that matter. The goal is
to make the scenario readable first and to demonstrate which part of Radar
proves each step.

## Services

| Folder | What it does |
| --- | --- |
| [`billing-service/`](billing-service) | Consumes `payment-events` from Kafka, inserts a row into `payments`, then calls `notifications-service` over REST. |
| [`notification-service/`](notification-service) | Receives the purchase request, loads or generates the email template in Redis, maps `userId` to a recipient, renders `${name}` and `${amount}` and sends the email through SMTP. |

`notifications-service` is the service under test in this example.
`billing-service` is included only as a stable demo dependency: the pipelines
never build it, and Radar runs the scenario against `billing-service:prod-latest`.

The ecosystem definition uses run variables and defaults:

```text
billing-service:{{IMAGE_TAG_STABLE_ENV|prod-latest}}
notifications-service:{{IMAGE_TAG_RADAR_SNAPSHOT_ENV|prod-latest}}
```

In an MR pipeline Radar receives `IMAGE_TAG_STABLE_ENV=prod-latest` and
`IMAGE_TAG_RADAR_SNAPSHOT_ENV=radar-prod-snapshot-<commit-sha>`. On main,
notifications is tested as `prod-<commit-sha>`, promoted to `prod-latest` after
success, and the per-commit tag is removed. CI removes per-commit images after
use; `prod-latest` and the billing image remain. The fallback values keep local
runs usable without explicit variables when production images already exist.

## Radar project structure

The Java services and build files stay at the repository root. Radar files live
under the fixed `radar/` folder; Radar hides that folder from the UI and from
entity IDs, so the plan path is still `tests/plans/...` in Radar.

```text
radar/
  README.md                         # project description shown on the Radar project page
  ecosystems/
    definitions/payment-flow.json   # PostgreSQL, Kafka, Redis, Mailpit and both services
    resources/
      config/
        billing-service/application.yaml
        notifications-service/application.yaml
  tests/
    features/payments/payment-email.rfl
    plans/payments/payment-email.yaml
    resources/payments/
      billing-db.yaml               # JDBC connection used by the SQL assertion
      mailpit.yaml                  # Mailpit API used by the email assertions
      redis.yaml                    # Redis connection used by the cache assertion
      payment-event.json            # the Kafka message published by the feature
radar-config.yaml                   # project name, id, email and branch for GitLab import
billing-service/                    # Java service source and its Dockerfile
notification-service/               # Java service source and its Dockerfile
```

The ecosystem creates this ground:

- `billing-db` — PostgreSQL 17 database unit;
- `kafka` — Kafka broker unit;
- `redis` — Redis 7 unit;
- `mailpit` — Mailpit SMTP capture unit;
- `billing-service` — stable demo dependency, built once before the first pipeline;
- `notifications-service` — the image built by CI: `radar-prod-snapshot-<commit-sha>` for an MR or `prod-<commit-sha>` for main; CI removes the per-commit image after use and keeps `prod-latest` after a successful main run.

## Configuration override

The images are compiled with deliberately dev-suffixed defaults:

```text
billing-db.dev:5432, login/password billing-dev
kafka.dev:9092
notifications-service.dev:8080
redis.dev
mailpit.dev
```

Those names do not exist in the ground. The ecosystem mounts the project's real
configuration into each service at `/app/config/application.yaml`:

- [`billing-service/application.yaml`](radar/ecosystems/resources/config/billing-service/application.yaml)
- [`notifications-service/application.yaml`](radar/ecosystems/resources/config/notifications-service/application.yaml)

Spring Boot loads that external file from `file:./config/` and it overrides the
application.yml packed inside the jar. The Radar unit names themselves stay
unchanged (`billing-db`, `billing`, `kafka`, `notifications-service`, `redis`,
`mailpit`). If a mount breaks, the compiled image tries the `.dev` names and the
feature fails, so the test verifies that configuration reaches the image without
a rebuild.

The feature uses only Radar's built-in steps from the Hub. The main flow is in
[`radar/tests/features/payments/payment-email.rfl`](radar/tests/features/payments/payment-email.rfl):

```text
Create Kafka topic 'payment-events' with '1' partitions
Publish message to Kafka topic 'payment-events' with key 'user-1' from resource '$event'
Wait for email to 'customer@example.test' with subject 'Payment received'
```

It checks the email recipient, subject, body and mailbox count. If the main flow fails, the
feature's `On fail:` block runs `Verify` checks against the same database and Redis in the same
ground. These diagnostics show which side of the broken link was reached and do not change the
failed scenario result.

## Prerequisites

- Docker on the machine that runs the GitLab runner.
- Radar central and runner installed and running.
- The `radar` CLI available on the GitLab runner host, for example:

  ```bash
  pipx install radar-cli
  ```

- A GitLab runner using the **shell** executor with access to the host Docker
  daemon. The CI stages share the local Docker images, so this example
  deliberately does not push them to a registry. The jobs are untagged: allow
  untagged jobs on the runner, or add `tags:` to both jobs that match your
  runner.
- This repository imported into Radar once.
- `billing-service:prod-latest` built once on the Docker host (see below).
- **Pipelines must succeed** enabled in GitLab project merge checks (or the
  equivalent merge check in your GitLab version). This is a project setting, not
  a `.gitlab-ci.yml` option.

The Radar account email is read from
[`radar-config.yaml`](radar-config.yaml). If Radar is running for a different
account, update that file before importing and running the pipeline.

## One-time Radar setup

1. Import this GitLab repository in Radar (Projects → Add GitLab project) using
   the repository HTTP URL and a GitLab access token. The token needs the
   `read_repository`, `write_repository` and `api` scopes; see
   [GitLab integration](../../documentation/operations/gitlab-integration.md).
   If GitLab itself runs in Docker, use `host.docker.internal` in the URL, for
   example `http://host.docker.internal:8929/lab/reference-project.git`.

   `radar-config.yaml` supplies the project name, branch and account email. The
   email must belong to an existing Radar account; the CLI signs in with that
   email and does not ask for a password.

2. Configure the GitLab webhook so a push refreshes Radar's checkout for the UI.
   The CI command also refreshes main branches itself before running a plan, so
   the webhook is not required for CI correctness. In Radar, open the project's
   **Settings → GitLab integration**, set a webhook secret and copy the webhook
   URL. In GitLab open **Settings → Webhooks**, add the URL, the same secret token
   and enable **Push events**.
   When GitLab runs in Docker and Radar runs on the host, use the
   `host.docker.internal` host in the URL (`http://host.docker.internal:8092/api/...`
   for the local frontend). If GitLab rejects that host name with
   `Invalid url given`, use the host gateway IP as seen from the GitLab
   container instead (`docker exec gitlab getent hosts host.docker.internal`).
   You can still use **Checkout now** in the same Radar settings page to refresh
   the checkout manually.

3. Check that the GitLab runner can execute the job:

   ```bash
   radar --version
   docker version
   ```

   The runner's Docker host must be the same host as Radar's runner, because
   the jobs build and use local Docker tags:
   `notifications-service:radar-prod-snapshot-<commit-sha>`,
   `notifications-service:prod-<commit-sha>`,
   `notifications-service:prod-latest` and `billing-service:prod-latest`.

4. Build the stable demo dependency once on the Docker host:

   ```bash
   bash scripts/build-billing-prod.sh
   ```

   This creates `billing-service:prod-latest` and does not run automatically in
   any pipeline.

## Merge request workflow

1. Create a branch in Radar.
2. Change code on that branch and create a merge request from Radar.
3. The MR pipeline builds unique `notifications-service:radar-prod-snapshot-<commit-sha>`,
   runs Radar with the stable `billing-service:prod-latest`, and removes the
   snapshot image after the test.
4. Merge is allowed only after the pipeline succeeds; enable **Auto-merge** on a
   branch in Radar to let GitLab merge the MR automatically when the pipeline is
   green.
5. Merging to main triggers the main pipeline: it builds unique
   `notifications-service:prod-<commit-sha>`, runs Radar with it, promotes it to
   `notifications-service:prod-latest` after the tests pass, and removes the
   per-commit tag.

Auto-merge is stored as a branch property. The create-branch dialog takes its
initial value from **Settings → General → Auto-merge merge requests** in Radar;
the branch value is used when Radar creates the GitLab merge request.

The pipeline is defined by [`.gitlab-ci.yml`](.gitlab-ci.yml):

| Pipeline | Job | Work |
| --- | --- | --- |
| MR | `build-notifications-snapshot` | Builds `notifications-service:radar-prod-snapshot-<commit-sha>`. |
| MR | `radar-e2e-mr` | Runs the payment plan with stable billing and the MR snapshot, then removes the snapshot image. |
| main | `build-notifications-prod` | Builds `notifications-service:prod-<commit-sha>`. |
| main | `radar-e2e-main` | Runs the payment plan, promotes the tested image to `prod-latest`, then removes the per-commit tag. |

The rule is:

```text
billing-service         prod-latest                         prod-latest
notifications-service   radar-prod-snapshot-<commit-sha>    prod-<commit-sha>
                        MR                                  main
```

`radar-e2e-mr` and `radar-e2e-main` share the `radar-reference-project`
resource group so two pipelines do not compete for the same runner ground.
`billing-service:prod-latest` is checked before each Radar test; if it is
missing, the job prints the command to build it.

## GitLab CI

[`.gitlab-ci.yml`](.gitlab-ci.yml) has two stages and runs for merge requests
and for the default branch; other branch pushes do not create duplicate
pipelines.

The test command performed by [`scripts/radar-test.sh`](scripts/radar-test.sh)
for an MR is equivalent to:

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project reference-project \
  --email user@gmail.com \
  --branch "$CI_MERGE_REQUEST_SOURCE_BRANCH_NAME" \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var IMAGE_TAG_RADAR_SNAPSHOT_ENV=radar-prod-snapshot-<commit-sha>
```

On main it uses `IMAGE_TAG_RADAR_SNAPSHOT_ENV=prod-<commit-sha>`, then promotes
the tested image to `prod-latest` and removes the per-commit tag. The script derives
the branch from `CI_MERGE_REQUEST_SOURCE_BRANCH_NAME`, `CI_COMMIT_BRANCH` or
`radar-config.yaml`; `RADAR_BRANCH` still overrides it.

`radar ci run` refreshes the main branches, creates or reuses a temporary
commit branch for `CI_COMMIT_SHA`, and runs the plan. Successful and failed
commit branches stay visible under **Pipelines** for 2 days; central cleanup
removes them afterwards. The commit is read from `CI_COMMIT_SHA` and
`radar ci run` exits non-zero when the plan fails. See
[CI builds](../../documentation/operations/ci-builds.md).

Useful CI/CD variables:

| Variable | Purpose |
| --- | --- |
| `IMAGE_TAG_STABLE_ENV` | Billing-service image tag, default `prod-latest`. |
| `IMAGE_TAG_RADAR_SNAPSHOT_ENV` | Notifications-service image tag; MR uses `radar-prod-snapshot-<commit-sha>`, main uses `prod-<commit-sha>`. |
| `RADAR_CLEANUP_TEST_IMAGE` | Set by CI jobs to `1`; removes the per-commit notifications image after the test. |
| `RADAR_PROMOTE_IMAGE_TAG` | Set by the main job to `prod-latest`; the image is promoted after the test succeeds. |
| `RADAR_CLI` | Path or name of the Radar CLI executable (default: `radar`). |
| `RADAR_PROJECT` | Override the project name from `radar-config.yaml`. |
| `RADAR_USER_EMAIL` | Override the Radar account email. |
| `RADAR_BRANCH` | Override the branch selected by the CI script. |
| `RADAR_CORE_URL` | Radar central URL (default: `http://localhost:8090`). |
| `RADAR_TESTS_URL` | Tests API URL (default: `http://localhost:8092/tests-api`). |
| `RADAR_ECOSYSTEM_URL` | Ecosystem API URL (default: `http://localhost:8092/launcher-api`). |

### Image cleanup

The script removes the per-commit notifications image in an exit trap when
`RADAR_CLEANUP_TEST_IMAGE=1` is set by a CI job:

- an MR removes `notifications-service:radar-prod-snapshot-<commit-sha>` after
  its test;
- main promotes the tested `prod-<commit-sha>` to `prod-latest` after a
  successful test, then removes the per-commit tag.

Manual runs keep the image by default. After a successful pipeline, CI has
removed the per-commit image and leaves `notifications-service:prod-latest` and
`billing-service:prod-latest`; older tags created outside CI are not touched. If
a job is interrupted before it can clean up, remove the leftover per-commit tag
manually.

For manual local testing, build `notifications-service:radar-prod-snapshot-local` and
pass the same variables to `radar plan run`:

```bash
bash scripts/build-billing-prod.sh
docker build -t notifications-service:radar-prod-snapshot-local notification-service

radar plan run tests/plans/payments/payment-email.yaml \
  --project reference-project \
  --email user@gmail.com \
  --branch test \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var IMAGE_TAG_RADAR_SNAPSHOT_ENV=radar-prod-snapshot-local
```

## Run the Radar test without GitLab CI

Build the stable billing dependency once, build the notifications image and run
the plan with the same variables as CI:

```bash
bash scripts/build-billing-prod.sh
docker build -t notifications-service:radar-prod-snapshot-local notification-service

radar plan run tests/plans/payments/payment-email.yaml \
  --project reference-project \
  --email user@gmail.com \
  --branch test \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var IMAGE_TAG_RADAR_SNAPSHOT_ENV=radar-prod-snapshot-local
```

The project must already be imported into Radar and its checkout must be current.
Without `--var`, the ecosystem defaults resolve both images to `prod-latest`.

## How the scenario works in the Java code

`billing-service`:

1. `PaymentConsumer` reads a JSON event from Kafka and converts it to
   `PaymentEvent(userId, productId, price)`.
2. `BillingService` inserts it into PostgreSQL (`payments`).
3. `NotificationClient` calls `POST /api/notifications` on the notification
   service. Radar starts the whole ground before the feature runs.

`notification-service`:

1. `NotificationController` receives the purchase details.
2. `NotificationService` looks up the recipient in `notification.users`.
3. `EmailTemplateCache` checks Redis key `email-template:purchase`. If it is
   missing, it reads the two files under `email-templates/`, stores their JSON
   form in Redis and returns it. If the key exists, it uses the cached value.
4. The service replaces `${name}` and `${amount}` and sends a `SimpleMailMessage`
   through SMTP. In the Radar ground SMTP points to Mailpit.

The compiled defaults are in
[billing `application.yml`](billing-service/src/main/resources/application.yml) and
[notification `application.yml`](notification-service/src/main/resources/application.yml).
They intentionally use dev-suffixed names; the ground overrides them with the
project resource files above. All key values can also be overridden with
environment variables, so the same images can be used outside Radar.

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
