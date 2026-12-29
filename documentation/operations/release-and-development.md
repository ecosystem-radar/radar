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

**By default the switch deletes the Docker volumes** `radar_dbdata`,
`radar_projects` and `radar_extensions`. Use `--keep-data` to preserve them.
Runtime logs are written to `.run/`.

Both the source runner and the installed release keep runtime data — including
generated grounds — under the standard runner home, `~/.radar/runner/`.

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

