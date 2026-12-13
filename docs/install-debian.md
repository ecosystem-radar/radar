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

# Install radar on Debian / Ubuntu

Latest release: **0.0.7**. The packaged runner supports Debian 12 and Ubuntu
24.04+ on `x86_64`. Docker Engine with Compose v2 is required for central and
the grounds.

## 1. Install Docker

Follow the official guide for your distribution:

- [Docker Engine for Ubuntu](https://docs.docker.com/engine/install/ubuntu/)
- [Docker Engine for Debian](https://docs.docker.com/engine/install/debian/)

Verify:

```bash
docker compose version
```

## 2. Install the CLI

```bash
sudo apt-get update
sudo apt-get install -y pipx
pipx ensurepath
exec "$SHELL"
pipx install radar-cli
radar --version
```

## 3. Install runner and central

The short path in the next CLI release is:

```bash
radar install runner central
```

The command detects the distribution, downloads the matching `.deb`, installs
it with `sudo`, downloads the release source and starts the Compose stack.

If you prefer a manual install, use the steps below.

## 4. Install the runner manually

```bash
RADAR_VERSION=0.0.7
RADAR_ARTIFACT_VERSION=0_0_7
curl -fLO "https://github.com/rikard-berg/ecosystem-radar/releases/download/v${RADAR_VERSION}/radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
sudo apt-get install -y "./radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
```

The runner bundles Java 21. Docker is still required.

## 5. Install central manually

The release contains a ready-to-run Compose file for the published images. No
source checkout or local image build is required:

```bash
RADAR_VERSION=0.0.7
curl -fL "https://github.com/rikard-berg/ecosystem-radar/releases/download/v${RADAR_VERSION}/docker-compose.release.yml" \
  -o docker-compose.yml
docker compose -f docker-compose.yml up -d
```

Open **http://localhost:8092**.

Projects, extensions and the database are stored in named Docker volumes:

```text
radar_projects
radar_extensions
radar_dbdata
```

Do not use `docker compose down -v` unless you intend to remove all projects,
extensions and database data. Back up the volumes before upgrading.

## 6. Start the runner

In the UI open **Projects → radar-project → CI/CD**, add a runner and copy its
id. Configure:

```bash
sudo nano /etc/radar-runner/radar-runner.env
# Set RADAR_RUNNER_ID. RADAR_CENTRAL_URL defaults to http://localhost:8090.
radar-runner
```

Keep the runner process running while you use the control room.

## Updating

Download the new CLI and runner versions, then replace `RADAR_VERSION` and
`RADAR_ARTIFACT_VERSION` with the new release values. The README and this page
are updated for each tag.
