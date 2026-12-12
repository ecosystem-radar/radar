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

Latest release: **0.0.6**. Docker Desktop is required. The macOS runner runs
from the release source because a packaged macOS runner is not available yet.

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

The short path in the next CLI release is:

```bash
brew install openjdk@21
radar install runner central
```

The command downloads the release source, checks Java 21, starts the Compose
stack and prints the runner start command.

`radar install` is not part of the published `0.0.6` CLI yet. For `0.0.6`, use
the manual steps below.

## 4. Install central manually

The release contains a ready-to-run Compose file for the published images. No
source checkout or local image build is required:

```bash
RADAR_VERSION=0.0.6
curl -fL "https://github.com/rikard-berg/ecosystem-radar/releases/download/v${RADAR_VERSION}/docker-compose.release.yml" \
  -o docker-compose.yml
docker compose -f docker-compose.yml up -d
```

Open **http://localhost:8092**.

## 5. Start the source runner manually

Download the source only for the macOS runner:

```bash
RADAR_VERSION=0.0.6
mkdir -p radar-runner-source
curl -fL "https://github.com/rikard-berg/ecosystem-radar/archive/refs/tags/v${RADAR_VERSION}.tar.gz" \
  | tar -xz -C radar-runner-source --strip-components=1
```

Then install Java 21 and start it:

```bash
brew install openjdk@21
export JAVA_HOME="$(brew --prefix openjdk@21)"
cd radar-runner-source
./start-runner.sh --runner-id="<id>" --central-url="http://localhost:8090" \
  --runner-name="my-mac" --runner-type="docker-mac"
```

Get the runner id from **Projects → radar-project → CI/CD**. Keep the runner
running while you use the control room.

The macOS runner needs Docker Desktop and Java 21.

## Updating

Download the new Compose file and runner source and update `RADAR_VERSION`.
Update the CLI with:

```bash
pipx upgrade radar-cli
```

The README and this page are updated for each tag.
