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
| `radar_agent_server` | `../ai` | internal 8096 |
| `radar_mcp_server` | `../ai` | 8097 (MCP over HTTP) |
| `radar_central` | `../radar-central` | 8090 |
| `radar_frontend_vue` | `../frontend-vue` | 8092 |
| `radar_execution_orchestrator` | `../execution-orchestrator` | 8095 |

`radar_frontend_vue` depends on `radar_central`, which depends on `radar_db`.
Starting the frontend therefore starts those dependencies.

## Volumes and mounts

```text
radar_dbdata             -> Postgres data (named volume)
radar_projects           -> project working copies (named volume)
radar_extensions         -> packaged extension catalogs and jars (named volume)
./ground                 -> generated grounds, compose and logs
/var/run/docker.sock     -> local runner Docker Compose lifecycle
```

at `/units`; unit changes do not require an ecosystem image rebuild.
`radar_tests` mounts tests and ground; feature/connection changes do not require
a radar rebuild.

## Commands

```bash
cd docker
docker compose up -d --build
docker compose ps
docker compose logs -f radar_execution_orchestrator radar_tests

docker compose up -d --build --force-recreate radar_tests

docker compose down
```

`--build` rebuilds services with build sections using cache. Use `--force-recreate`
to guarantee container recreation. `--pull` updates base images.

## Ground flow

```bash
curl -X POST http://localhost:8090/api/ecosystems/radar-selftesting/createGround
curl -X POST 'http://localhost:8095/api/grounds/radar-selftesting/start?async=true'
curl http://localhost:8095/api/grounds/radar-selftesting/status
curl -X POST http://localhost:8095/api/grounds/radar-selftesting/stop
```

`docker/ground` is disposable and gitignored. `docker/dbdata` is a real data
directory; deleting it is destructive.

## Gotchas

- YAML indentation is load-bearing; validate with `docker compose config -q`.
- the local runner runs against the host daemon through the mounted socket;
  the execution orchestrator has no Docker access.
- Nginx resolves upstream service names dynamically through Docker DNS, so
  normal container recreation does not require a frontend restart.
- `radar_tests` reaches the launcher through the hyphenated aliases
  `radar-execution-orchestrator` because Java `HttpClient` does
  not accept underscore hosts.
- Do not commit generated ground or data directories.

## Project, extension and database volumes

All runtime data is stored in named Docker volumes:

```text
radar_projects    -> /projects
radar_extensions  -> /usr/share/nginx/html/extensions
radar_dbdata      -> /var/lib/postgresql/data
```

Docker seeds an empty named volume from the image on first mount. The projects
volume receives the built-in `radar-project`; the extensions volume receives the
catalogs and jars from the hub image. Projects are then imported from Git; no
project folder is mounted from the host.

Do not mount generated files from the repository into these paths. Existing
volumes are preserved across upgrades, including future user-uploaded
extensions. Built-in extension updates require an explicit migration or a fresh
volume.
