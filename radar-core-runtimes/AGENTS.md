# radar-core-runtimes

Test runtime images used by runner features.

```text
<runtime>/version_<version>/
  Dockerfile
  description.yaml
  README.md
```

`description.yaml` declares `image`, `port`, `healthPath`, `executePath` and a
version following `documentation/standard/extension_versioning.md`, for example
`3.12.16X1.0`; the Docker image tag remains the upstream-compatible tag.
Build every runtime image with:

```bash
./gradlew :radar-core-runtimes:buildRuntimeImages
```

The runtime contract is `GET /health` and `POST /execute` with a zip body.
Features reference a runtime as `runtime: <name>@<version>`; custom runtimes can
be added from the control room **Runtimes** tab. The generated runtime catalog
under `radar-hub/extensions/runtimes` is not committed; the `radar-hub` image
builds it from the runtime descriptions.
