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

Latest release: **0.3.0**. The packaged runner supports Debian 12 and Ubuntu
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

The short path is:

```bash
radar install runner central
```

The command detects the distribution, downloads the matching `.deb`, installs
it with `sudo`, downloads `docker-compose.release.yml` and starts the Compose
stack.

When both components are requested, it then:

- registers `local-runner` and assigns it to the bundled `hello-world` and `radar-project` projects;
- starts the runner in the background;
- waits until the runner is attached;
- prints the runner id and `Installation complete`.

Runner startup output goes to `~/.radar/runner/install.log`.

If you prefer a manual install, use the steps below.

## 4. Where files are installed

The Debian package installs the runner system-wide:

| What | Path |
| --- | --- |
| launcher | `/usr/bin/radar-runner` |
| runner jar | `/opt/radar-runner/radar-runner.jar` |
| bundled Java 21 | `/opt/radar-runner/jre/` |
| environment file | `/etc/radar-runner/radar-runner.env` |
| generated grounds (default) | `~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground/` |

The Rocky/RHEL RPM uses the same launcher, `/opt`, `/etc` and `/var/lib` paths.

The runner also creates its runtime home for the user that starts it:

| What | Path |
| --- | --- |
| runtime config | `~/.radar/runner/config.yaml` |
| extension cache | `~/.radar/runner/cache/` |
| temporary files | `~/.radar/runner/tmp/` |

`radar install` writes the central Compose file under `~/radar` by default:

```text
~/radar/central/docker-compose.yml
```

Use `--dir` to choose a different install root, for example:

```bash
radar install central --dir ~/.radar
```

Then the Compose file is at `~/.radar/central/docker-compose.yml`.

The Debian runner package itself always installs into the system paths above.

The runner reads `~/.radar/runner/config.yaml` as its primary configuration.
Generated grounds default to `~/.radar/runner/ground/`; any custom location can
be set through `grounds` in `config.yaml` or `GROUND_DIRECTORY` in
`/etc/radar-runner/radar-runner.env`. The same order applies to
`cache`/`RADAR_RUNNER_CACHE`, `temp`/`RADAR_RUNNER_TEMP` and
`projects`/`RADAR_PROJECTS_DIRECTORY`.

Projects and the database are stored in Docker named volumes, not in these
directories:

```text
radar_projects
radar_dbdata
radar_extensions
```

## 5. Install the runner manually

```bash
RADAR_VERSION=0.3.0
RADAR_ARTIFACT_VERSION=0_3_0
curl -fLO "https://github.com/ecosystem-radar/radar/releases/download/v${RADAR_VERSION}/radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
sudo apt-get install -y "./radar-runner-${RADAR_ARTIFACT_VERSION}_debian_12_amd64.deb"
```

The runner bundles Java 21. Docker is still required.

## 6. Install central manually

The release contains a ready-to-run Compose file for the published images. No
source checkout or local image build is required:

```bash
RADAR_VERSION=0.3.0
curl -fL "https://github.com/ecosystem-radar/radar/releases/download/v${RADAR_VERSION}/docker-compose.release.yml" \
  -o docker-compose.yml
docker compose -f docker-compose.yml up -d
```

Open **http://localhost:8092** and run the bundled **hello-world** project first. It has one simple plan and can be deleted from **Projects** when you no longer need it.

Projects and the database are stored in named Docker volumes:

```text
radar_projects
radar_dbdata
radar_extensions
```

Do not use `docker compose down -v` unless you intend to remove all projects,
database data and the extension registry. Back up the volumes before upgrading.
The `radar_extensions` volume holds standard extensions in `builtin`, refreshed
from the `radar-hub` image when it changes, and user extensions in `custom`, which
are preserved.

## 7. Start the runner

In the UI open **Settings → Runners**, add a runner and copy its id. Configure:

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
