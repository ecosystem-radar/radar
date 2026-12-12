# macOS runner archives

Builds two self-contained archives from the radar runner fat jar:

```text
radar-runner-<version>-macos-arm64.tar.gz
radar-runner-<version>-macos-x86_64.tar.gz
```

Each archive contains:

```text
jre/Contents/Home/   Temurin 21 JRE
radar-runner.jar
radar-runner
radar-runner.env
```

The release workflow calls this after `:radar-runner:bootJar` has produced the
jar.

## Local build

```bash
./gradlew :radar-runner:bootJar
RADAR_VERSION=0.0.7 ./release/macos/build.sh
```

The script downloads pinned Temurin 21.0.13.1+2 macOS JRE archives and verifies
their SHA-256 checksums before packaging.
