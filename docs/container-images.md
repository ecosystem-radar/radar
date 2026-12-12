# Container images

Version tags publish the application images used by the main Docker Compose
stack to GitHub Container Registry:

```text
ghcr.io/rikard-berg/ecosystem-radar/radar-central
ghcr.io/rikard-berg/ecosystem-radar/radar-execution-orchestrator
ghcr.io/rikard-berg/ecosystem-radar/radar-hub
ghcr.io/rikard-berg/ecosystem-radar/radar-hub-api
ghcr.io/rikard-berg/ecosystem-radar/radar-frontend-vue
ghcr.io/rikard-berg/ecosystem-radar/radar-ai
```

Images are built for `linux/amd64`. The database remains the official
`postgres:17` image and is not republished.

Images are built one at a time to avoid Maven Central rate limits; the
job itself still uses the standard free `ubuntu-latest` runner.

## Tags

Each release tag creates matching image tags:

```text
v0.1.0  -> ghcr.io/.../radar-central:v0.1.0
v0.1.0  -> ghcr.io/.../radar-central:0.1.0
v0.1.0  -> ghcr.io/.../radar-central:0.1
v0.1.0  -> ghcr.io/.../radar-central:latest
```

Pin an exact version in deployments. `latest` is for local experiments.

## Pull

For public repositories, public GHCR packages need no authentication:

```bash
docker pull ghcr.io/rikard-berg/ecosystem-radar/radar-central:0.1.0
```

If a package is private, authenticate first:

```bash
echo "$GITHUB_TOKEN" | docker login ghcr.io -u rikard-berg --password-stdin
```

## Publication workflow

`.github/workflows/images.yml` runs only after the **Release runner**
workflow completes successfully. It does not run for an ordinary commit or a
tag that did not produce a release. It uses the repository `GITHUB_TOKEN` with:

```yaml
permissions:
  contents: read
  packages: write
```

No separate registry password or repository secret is required for GHCR.

After the first publish, make each package public if anonymous pulls are
wanted:

```text
Repository → Packages → package → Package settings → Change visibility
```

## Local Compose

Local `docker compose` still builds `*:local` images from the checkout. The
published images are an additional distribution channel, not a replacement
for the local development flow.
