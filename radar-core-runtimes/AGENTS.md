# radar-core-runtimes

Test runtime images used by runner features.

```text
<runtime>/version_<version>/
  Dockerfile
  description.yaml
  README.md
```

`description.yaml` declares `image`, `port`, `healthPath` and `executePath`.
Build every runtime image with:

```bash
./gradlew :radar-core-runtimes:buildRuntimeImages
```

The runtime contract is `GET /health` and `POST /execute` with a zip body.
Features reference a runtime as `runtime: <name>@<version>`; custom runtimes can
be added from the control room **Runtimes** tab.
