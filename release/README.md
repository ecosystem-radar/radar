# Release builds

Build scripts for the standalone Radar runner installers. Both packages bundle
Java 21. Docker is still required on the target host to run grounds.

| Variant | OS | Output |
|---|---|---|
| `debian_12_amd64` | Debian 12.15 Bookworm | `release/artifacts/radar-runner-<version>_debian_12_amd64.deb` |
| `rocky_9_amd64` | Rocky Linux 9.9 / RHEL 9-compatible | `release/artifacts/radar-runner-<version>_rocky_9_amd64.rpm` |
| `macos` (arm64) | macOS Apple Silicon, JRE bundled | `release/artifacts/radar-runner-<version>-macos-arm64.tar.gz` |
| `macos` (x86_64) | macOS Intel, JRE bundled | `release/artifacts/radar-runner-<version>-macos-x86_64.tar.gz` |
| `docker/docker-compose.release.yml` | Published container images | `release/artifacts/docker-compose.release.yml` |

## Runtime volumes

Both the development and release stacks store runtime data in explicit named
volumes:

```text
radar_projects    -> /projects
radar_dbdata      -> /var/lib/postgresql/data
radar_extensions  -> /extensions
```

The projects volume is seeded with `radar-project` on first start and is then
used for Git-imported projects. The extensions volume holds the hub registry in
`builtin` and `custom` layers. Standard units, libraries, steps and runtimes are
refreshed from the `radar-hub` image when its content changes; custom files in
`custom` are preserved. Do not remove `radar_projects`, `radar_dbdata` or
`radar_extensions` unless you intend to delete the runtime data.

## Local build

From the repository root:

```bash
RADAR_VERSION=0.3.0 ./release/debian_12_amd64/build.sh
RADAR_VERSION=0.3.0 ./release/rocky_9_amd64/build.sh
RADAR_VERSION=0.3.0 ./release/macos/build.sh
```

`RADAR_VERSION` defaults to `0.0.1` if omitted. The Linux scripts build the
runner fat jar first, then run pinned Docker builders and write packages plus
timing reports to `release/artifacts/`. The macOS script uses that jar to build
the two JRE-bundled archives.

Both builds require Docker with Compose v2. The builders use pinned
`linux/amd64` images, so they also work on an Apple Silicon host.

The same version tag also publishes the application container images to GHCR. See `documentation/operations/container-images.md`.

## Automatic release from a tag

The workflow is `.github/workflows/release.yml`. It runs when a tag matching
`vMAJOR.MINOR.PATCH` is pushed. The tag is the source of truth for the version.
Releases are immutable, so the release stays a draft until all assets are
attached and is published by the **Release CLI** workflow.

1. Create an annotated tag:

```bash
git tag -a v0.3.0 -m "Radar Runner 0.3.0"
git push origin main
git push origin v0.3.0
```

2. Open **Actions -> Release runner** and wait for the job.
3. The Linux installers, macOS runner archives, `docker-compose.release.yml`
   and `SHA256SUMS` are attached to a draft release. The **Release CLI**
   workflow then attaches the Python packages, publishes the CLI to PyPI, and
   publishes the draft release.
4. Update the `RADAR_VERSION`, artifact names and release links in the
   **Install** section of `README.md`, `documentation/install/debian.md` and
   `documentation/install/macos.md` as soon as the new tag is published, then commit and
   push the documentation update. Users must see the latest installation
   commands there. The release workflow validates these version strings and
   fails before publishing when they are stale.

The version is derived automatically:

```text
tag v0.3.0 -> package version 0.3.0
artifact version 0_3_0
```

Only `vX.Y.Z` tags are accepted. A tag such as `v0.3.0-rc1` will fail the
version validation.

## What is configured

- `GITHUB_TOKEN` is supplied by GitHub Actions automatically.
- `permissions: contents: write` lets the workflow create the release.
- No personal access token or repository secret is required.
- The workflow uses standard GitHub-hosted `ubuntu-latest` runners, which are
  free for public repositories.
- The release workflow publishes the `.deb`, `.rpm`, macOS archives, the release
  Compose file and `SHA256SUMS`; it does not commit build outputs to Git.

## Manual fallback

If Actions is unavailable:

```bash
RADAR_VERSION=0.3.0 ./release/debian_12_amd64/build.sh
RADAR_VERSION=0.3.0 ./release/rocky_9_amd64/build.sh
cd release/artifacts
sha256sum radar-runner-*.deb radar-runner-*.rpm > SHA256SUMS
gh release create v0.3.0 \
  --title "Radar Runner 0.3.0" \
  --generate-notes \
  radar-runner-0_3_0_debian_12_amd64.deb \
  radar-runner-0_3_0_rocky_9_amd64.rpm \
  SHA256SUMS
```

## Download links

After publishing, assets are available at:

```text
https://github.com/ecosystem-radar/radar/releases/download/v0.3.0/radar-runner-0_3_0_debian_12_amd64.deb
https://github.com/ecosystem-radar/radar/releases/download/v0.3.0/radar-runner-0_3_0_rocky_9_amd64.rpm
https://github.com/ecosystem-radar/radar/releases/download/v0.3.0/SHA256SUMS
```

`/releases/latest/download/<file>` also works for the newest release. Pin an
exact version for reproducible installs.

## Pinned builder inputs

### Debian 12

```text
Debian image: debian@sha256:e67eeead736ff7bbe258ef088bff683635c561b1fcfefad0806c1df4ab49ce0e
Java:         21.0.13.1+2
JRE:          Eclipse Temurin 21.0.13.1+2
JRE SHA-256:  18f44fab9065217f3ba61d0eef8a7b5f3c3713aa7293001b0d4ac10ede3850f0
dpkg-dev:     1.21.23
fakeroot:     1.31-1.2
```

### Rocky Linux 9

```text
Rocky image: rockylinux@sha256:03303863808e9cd79f0c58c833db3e5f9cde9f2abe16804a267b05dc54af86e4
Rocky:       9.9
Java:        java-21-openjdk-headless 21.0.13.1.2-1.2.el9
rpm-build:   4.16.1.3-45.el9_9
```

## Verify packages

```bash
sha256sum -c SHA256SUMS
dpkg-deb --info radar-runner-0_3_0_debian_12_amd64.deb
rpm -qip radar-runner-0_3_0_rocky_9_amd64.rpm
```

`release/artifacts/` is ignored by Git and is never committed.
