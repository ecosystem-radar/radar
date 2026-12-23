# Release and development switching (macOS)

The installed release and the local source stack use the same container names,
ports and Docker volumes, so they cannot run at the same time. Switch between
them with:

```bash
./scripts/radar-mode.sh dev              # clean by default
./scripts/radar-mode.sh dev --keep-data  # preserve volumes
./scripts/radar-mode.sh release
./scripts/radar-mode.sh status
```

`dev` stops the release runner and stack, builds the local Compose stack and
starts the source runner. `release` stops the local stack and starts the
installed release from `~/radar/central`.

**By default the switch deletes the Docker volumes** `radar_dbdata` and
`radar_projects`. Use `--keep-data` to preserve them.
Runtime logs are written to `.run/`.

Generated grounds are also split by mode:

| Mode | Ground directory |
| --- | --- |
| source runner (`./start-runner.sh`) | `docker/ground/` |
| installed macOS release | `~/.radar/runner/ground/` |

### Full clean

```bash
./scripts/radar-mode.sh clean
./scripts/radar-mode.sh clean --with-cli
```

`clean` stops and removes the Radar Compose stacks, Radar Images, all Radar
Docker volumes, the installed release in `~/radar`, the runner configuration
and cache in `~/.radar`, the macOS launch agent and generated ground/log data.
It keeps the repository, Docker itself, `postgres:17` and unrelated images.

`--with-cli` additionally uninstalls `radar-cli` through `pipx`. The command is
intentionally destructive; there is no undo.

