# Extension hub

The extension registry is available at **http://localhost:8098**. It publishes the unit jars and
catalogs under `/extensions`:

```text
/extensions/units/catalog.json
/extensions/units/docker/kafka-docker-v_3_9_0.jar
/extensions/steps/catalog.json
/extensions/steps/kafka/kafka-produce-v_1_0_0.jar
```

Rebuild the unit extensions and both catalogs with:

```bash
./radar-hub/scripts/build.sh
```

radar ships with **`radar-project`, its own self-testing project**. It uses the same building blocks as
any user project, so you can browse its ecosystems, features and plans, start a ground, run the
scenarios and copy it as an example.

