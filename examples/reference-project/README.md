# reference-project

A small Java reference project that shows a typical Radar payment flow:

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
GitLab pipeline. `notifications-service` is the service under test.
`billing-service` is only a stable demo dependency.

The pipeline builds notifications-service, starts a fresh Radar ground and verifies
the payment flow end to end:

- a payment event is published to Kafka;
- billing-service consumes it, saves the payment and calls notification-service;
- notification-service renders the email and sends it through SMTP;
- Mailpit receives the rendered email.

The main scenario asserts the resulting email and mailbox state. If a step fails,
the feature's `On fail` block queries PostgreSQL for the payment row and Redis for
the cached email template, so the failure report shows how far the flow got. Those
queries are diagnostics on failure, not assertions on a passing run.

## Services

| Folder | What it does |
| --- | --- |
| [`billing-service/`](billing-service) | Consumes `payment-events` from Kafka, inserts a row into `payments`, then calls `notifications-service` over REST. |
| [`notification-service/`](notification-service) | Receives the purchase request, loads or generates the email template in Redis, maps `userId` to a recipient, renders `${name}` and `${amount}` and sends the email through SMTP. |

## CI workflow

The ecosystem uses run variables with defaults:

```text
billing-service:{{IMAGE_TAG_STABLE_ENV|prod-latest}}
notifications-service:{{RADAR_IMAGE_TAG|prod-latest}}
```

[`.gitlab-ci.yml`](.gitlab-ci.yml) has two self-contained jobs:

| Pipeline | What it does |
| --- | --- |
| MR | Builds `notifications-service:radar-prod-snapshot-<commit-sha>`, runs Radar with billing `prod-latest`, then removes the snapshot image. |
| main | Builds `notifications-service:prod-<commit-sha>`, runs Radar, tags the tested image as `prod-latest`, then removes the per-commit tag. |

`billing-service:prod-latest` is built once and never rebuilt by CI. The job
checks that it exists before starting Radar. Per-commit images are removed in
`after_script`; `notifications-service:prod-latest` and
`billing-service:prod-latest` remain.

GitLab must have **Pipelines must succeed** enabled so an MR cannot merge while
its pipeline is red. A branch created in Radar can enable auto-merge; when Radar
creates the merge request, GitLab merges it after a successful pipeline.

The CI job passes the relative path to `radar-config.yaml`, the commit and the
branch directly:

```bash
radar ci run tests/plans/payments/payment-email.yaml \
  --project-config radar-config.yaml \
  --commit "$CI_COMMIT_SHA" \
  --branch "$CI_MERGE_REQUEST_SOURCE_BRANCH_NAME"
```

The CLI reads `project.id` from the config. The MR job uses the MR source
branch; the main job uses `CI_COMMIT_BRANCH`.

The full run-variable and CI explanation is in
[CI builds](../../documentation/operations/ci-builds.md).

## One-time setup

1. Import this GitLab repository in Radar. The token needs `read_repository`,
   `write_repository` and `api` scopes; see
   [GitLab integration](../../documentation/operations/gitlab-integration.md).
   `radar-config.yaml` supplies the project name and Radar project ID. The CI
   job passes that file to the CLI instead of parsing it itself.

2. Build the stable demo dependency once on the Docker host:

   ```bash
   bash scripts/build-billing-prod.sh
   ```

   This creates `billing-service:prod-latest`.

3. Install the Radar CLI on the GitLab runner host and make sure the runner uses
   the **shell** executor with access to the host Docker daemon:

   ```bash
   pipx install radar-cli
   radar --version
   docker version
   ```

   The jobs are untagged; allow untagged jobs on the runner, or add matching
   `tags:` to both jobs.

4. Enable **Pipelines must succeed** in the GitLab project's merge checks.

5. Optionally configure the webhook from Radar's **Settings → GitLab integration**
   so pushes refresh the checkout. The CI command also refreshes main branches
   itself.

## Radar project structure

The Java services stay at the repository root. Radar files live under `radar/`;
Radar hides that folder from the UI and entity IDs, so the plan path is still
`tests/plans/...` in Radar.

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
      billing-db.yaml
      mailpit.yaml
      redis.yaml
      payment-event.json
radar-config.yaml                   # project name, Radar project ID and integration
billing-service/                    # Java service source and its Dockerfile
notification-service/               # Java service source and its Dockerfile
```

The ecosystem creates PostgreSQL, Kafka, Redis, Mailpit, the stable billing
service and the notifications service.

## Configuration override

The images are compiled with dev-suffixed defaults. The ecosystem mounts the
project's real configuration into each service at `/app/config/application.yaml`:

- [`billing-service/application.yaml`](radar/ecosystems/resources/config/billing-service/application.yaml)
- [`notifications-service/application.yaml`](radar/ecosystems/resources/config/notifications-service/application.yaml)

Spring Boot loads that external file from `file:./config/` and overrides the
application.yml inside the jar. If a mount breaks, the compiled image tries the
`.dev` names and the feature fails, so the test verifies that configuration
reaches the image without a rebuild.

## Run locally

Build the stable billing dependency once, build a local notifications image and
run the plan:

```bash
bash scripts/build-billing-prod.sh
docker build -t notifications-service:radar-prod-snapshot-local notification-service

radar plan run tests/plans/payments/payment-email.yaml \
  --project-config radar-config.yaml \
  --branch main \
  --var IMAGE_TAG_STABLE_ENV=prod-latest \
  --var RADAR_IMAGE_TAG=radar-prod-snapshot-local
```

The project must already be imported into Radar and its checkout must be current.
Without `--var`, the ecosystem defaults resolve both images to `prod-latest`.

## How the scenario works

The feature uses only Radar's built-in Hub steps. The main flow is in
[`radar/tests/features/payments/payment-email.rfl`](radar/tests/features/payments/payment-email.rfl):

```text
Create Kafka topic 'payment-events' with '1' partitions
Publish message to Kafka topic 'payment-events' with key 'user-1' from resource '$event'
Wait for email to 'customer@example.test' with subject 'Payment received'
```

In `billing-service`, `PaymentConsumer` reads the Kafka event, `BillingService`
inserts the payment and `NotificationClient` calls the notification service.
In `notification-service`, the controller receives the request,
`EmailTemplateCache` checks Redis key `email-template:purchase`, and the service
renders and sends the email through SMTP. In a Radar ground, SMTP points to
Mailpit.

The compiled defaults are in
[billing `application.yml`](billing-service/src/main/resources/application.yml) and
[notification `application.yml`](notification-service/src/main/resources/application.yml).
They intentionally use dev-suffixed names; the ground overrides them with the
project resource files above. All key values can also be overridden with
environment variables.

## License

Apache License 2.0. See [`LICENSE`](LICENSE).
