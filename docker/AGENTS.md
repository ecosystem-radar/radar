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

# docker — AGENTS.md

Compose runtime for the radar stack. Run all compose commands from this directory.

## Topology

Compose project: `radar`; default network: `radar_default`.

| Service | Build | Host port |
| --- | --- | --- |
| `radar_db` | postgres:17 | 5434 |
| `radar_mcp_server` | `../ai` | 8097 (MCP over HTTP) |
| `radar_central` | `..` (`radar-central/Dockerfile`) | 8090 |
| `radar_hub` | `..` (`radar-hub/Dockerfile`) | 8098 |
| `radar_frontend_vue` | `../frontend-vue` | 8092 |

`radar_frontend_vue` depends on `radar_central`, which depends on `radar_db`.
Starting the frontend therefore starts those dependencies.

## Volumes and mounts

```text
radar_dbdata             -> Postgres data (named volume)
radar_projects           -> project working copies (named volume)
radar_extensions         -> hub builtin/custom extension registry (named volume)
```

The local runner runs on the host and uses the host Docker socket; generated grounds
live under the runner ground directory, `~/.radar/runner/ground/<projectId>/<branchId>/radar/rendered_ground/` by default. Unit, step and library changes
are published by rebuilding the radar-hub image, which generates the extension jars
and catalogs and refreshes the `builtin` layer in the `radar_extensions` volume.

## Commands

```bash
cd docker
docker compose up -d --build
docker compose ps
docker compose logs -f radar_central

docker compose up -d --build --force-recreate radar_central

docker compose down
```

`--build` rebuilds services with build sections using cache. Use `--force-recreate`
to guarantee container recreation. `--pull` updates base images.

## Gotchas

- YAML indentation is load-bearing; validate with `docker compose config -q`.
- the local runner runs against the host daemon through the mounted socket.
- Nginx resolves upstream service names dynamically through Docker DNS, so
  normal container recreation does not require a frontend restart.
-
- Do not commit generated ground or data directories.

## Project and database volumes

All persistent runtime data is stored in named Docker volumes:

```text
radar_projects    -> /projects
radar_dbdata      -> /var/lib/postgresql/data
radar_extensions  -> /extensions
```

Docker seeds an empty named volume from the image on first mount. The projects
volume receives the managed `radar-project`. Projects are then imported from Git;
no project folder is mounted from the host.

The `radar-hub` image builds the standard extension catalogs and jars and keeps a
pristine copy at `/builtin-extensions`. On startup its entrypoint seeds
`/extensions/builtin` in the `radar_extensions` volume and refreshes it when the
image's extension content changes. `/extensions/custom` is user-managed and is
never replaced; the hub merges both catalogs. Do not mount generated files from the
repository into these paths.
