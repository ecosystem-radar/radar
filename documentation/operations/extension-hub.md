# Extension hub

The extension registry is available at **http://localhost:8098**. It publishes the unit jars and
catalogs under `/extensions`:

```text
/extensions/units/catalog.json
/extensions/units/docker/kafka-docker-v_3_9_0X1_0.jar
/extensions/steps/catalog.json
/extensions/steps/kafka/kafka-produce-v_3_9_0X1_0.jar
```

Extension versions use the contract in
[extension_versioning.md](../standard/extension_versioning.md):
`<product-version>X<adapter-version>`, for example `3.9.0X1.0`.

Extension jars and catalogs are build outputs and are not committed. The `radar_hub`
Docker image builds them from source during its Gradle builder stage. At runtime the
hub serves `/extensions` from the `radar_extensions` named volume, which has two layers:

```text
/extensions/builtin   standard units, libraries, steps and runtimes from the image
/extensions/custom    user-managed extensions, never replaced by the image
```

The image keeps a pristine built-in copy and refreshes `builtin` when the image's
extension content changes. The hub merges the `builtin` and `custom` catalogs and
serves both through the same `/extensions/...` URLs; a custom extension replaces a
built-in extension with the same identity. Custom units, steps, libraries and
runtimes can be added, updated and deleted through the hub's custom extension API;
see `radar-hub/README.md#custom-extension-api`. To regenerate the build outputs
locally for inspection:

```bash
./radar-hub/scripts/build.sh
```

radar ships with **`radar-project`, its own self-testing project**. It uses the same building blocks as
any user project, so you can browse its ecosystems, features and plans, start a ground, run the
scenarios and copy it as an example. Every unit and runtime must be covered by a self-test feature
included in `radar-full-regression.yaml`; the mapping is maintained in
[extension_versioning.md](../standard/extension_versioning.md).

