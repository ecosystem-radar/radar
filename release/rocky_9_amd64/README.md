# Rocky Linux 9 RPM

Local build:

```bash
RADAR_VERSION=0.0.1 ./release/rocky_9_amd64/build.sh
```

Output:

```text
release/artifacts/radar-runner-0_0_1_rocky_9_amd64.rpm
```

The GitHub Actions release workflow builds this automatically from a `vX.Y.Z`
tag. See `release/README.md`.
