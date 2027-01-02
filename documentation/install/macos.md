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

# Install radar on macOS

Latest release: **0.3.0**. Docker Desktop is required. The macOS runner is
distributed as a self-contained archive with Temurin 21 JRE included; no Java
installation is required.

## 1. Install prerequisites

Install [Docker Desktop](https://www.docker.com/products/docker-desktop/) and
start it.

Install Homebrew if it is not installed:

```bash
/bin/bash -c "$(curl -fsSL https://raw.githubusercontent.com/Homebrew/install/HEAD/install.sh)"
```

## 2. Install the CLI

```bash
brew install pipx
pipx ensurepath
exec zsh
pipx install radar-cli
radar --version
```

## 3. Install runner and central

The short path is:

```bash
radar install runner central
```

The command downloads the self-contained runner archive for the Mac's
architecture (`arm64` or `x86_64`), extracts it, downloads the Compose file and
starts the stack.

When both components are requested, it then:

- registers `local-runner` and assigns it to the bundled `hello-world` and `radar-project` projects;
- installs a macOS LaunchAgent so the runner starts at login;
- starts the runner through launchd;
- waits until the runner is attached;
- prints the runner id and `Installation complete`.

The LaunchAgent is:

```text
~/Library/LaunchAgents/com.radar.runner.plist
```

It keeps the runner alive and starts it again when you log in. Startup output
goes to:

```text
~/.radar/runner/runner.log
```

If launchd is unavailable, the CLI falls back to a background process and logs
to `~/.radar/runner/install.log`.

The LaunchAgent is also enabled when you install only the runner. In that case
it starts without a runner id until you connect it to Radar.

If you prefer a manual install, use the steps below.

## 4. Where files are installed

`radar install` uses `~/radar` by default:

```text
~/radar/
├── central/
│   └── docker-compose.yml
└── runner/
    ├── jre/
    ├── radar-runner.jar
    ├── radar-runner
    └── radar-runner.env
```

So after the short install:

```text
~/radar/central/docker-compose.yml
~/radar/runner/radar-runner
```

Use `--dir` to choose another root:

```bash
radar install runner central --dir ~/apps/radar
```

Then the files are at:

```text
~/apps/radar/central/docker-compose.yml
~/apps/radar/runner/radar-runner
```

The runtime home stays at `~/.radar/runner` regardless of `--dir`.

The runner keeps its own runtime home separately from the installed archive:

| What | Path |
| --- | --- |
| runtime config | `~/.radar/runner/config.yaml` |
| extension cache | `~/.radar/runner/cache/` |
| temporary files | `~/.radar/runner/tmp/` |
| generated grounds (default) | `~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground/` |

The runner reads `~/.radar/runner/config.yaml` as its primary configuration.
The optional variables in `radar-runner.env` override matching values from that
file: `GROUND_DIRECTORY`, `RADAR_RUNNER_CACHE`, `RADAR_RUNNER_TEMP` and
`RADAR_PROJECTS_DIRECTORY`.

The archive is self-contained, so `jre/` and `radar-runner.jar` stay in the
installation directory; no system Java or Gradle is used.

Projects and the database are stored in Docker named volumes, not in these
directories:

```text
radar_projects
radar_dbdata
radar_extensions
```

If you install the runner archive manually, it is extracted into the downloaded
directory (`radar-runner-<version>-macos-<arch>/`), not into `radar/runner/`.
Manual installation does not configure the LaunchAgent.

Manage the LaunchAgent with the CLI:

```bash
radar runner autostart status
radar runner autostart disable
radar runner autostart enable
```

If the runner was installed with `--dir`, pass the same directory:

```bash
radar runner autostart enable --dir ~/apps/radar
```

## 5. Install central manually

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

## 6. Install the runner manually

Choose the archive for your Mac:

```bash
RADAR_VERSION=0.3.0
# Apple Silicon: arm64
# Intel:         x86_64
ARCH=arm64
curl -fLO "https://github.com/ecosystem-radar/radar/releases/download/v${RADAR_VERSION}/radar-runner-${RADAR_VERSION}-macos-${ARCH}.tar.gz"
tar -xzf "radar-runner-${RADAR_VERSION}-macos-${ARCH}.tar.gz"
cd "radar-runner-${RADAR_VERSION}-macos-${ARCH}"
```

The archive includes Java 21, so no `brew install openjdk` is needed. Start it
with a runner id from **Settings → Runners**:

```bash
RADAR_RUNNER_ID="<id>" ./radar-runner
```

Keep the runner running while you use the control room. Docker Desktop is
required for the grounds.

## Updating

Download the new Compose file and runner archive and update `RADAR_VERSION`.
Update the CLI with:

```bash
pipx upgrade radar-cli
```

The README and this page are updated for each tag.
