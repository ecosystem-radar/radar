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

# MongoDB test resources

These files are referenced by MongoDB steps through feature aliases.

## Connection

`mongodb-connection.yaml` selects the unit started by `radar-mongodb.json`:

```yaml
host: mongodb
port: 27017
database: radar
```

- `host` is the unit name;
- `port` defaults to `27017`;
- `database` defaults to `radar`.

## Documents and filters

`customer.json` is an example document inserted by `mongodb-insert`:

```json
{"customer": "Jessica", "amount": 42, "active": true}
```

Filters may be inline JSON in a step or a JSON resource. A reusable example:

```json
{"customer": "Jessica"}
```

`update.json` is a MongoDB update document for `mongodb-update`:

```json
{"$set": {"amount": 99, "active": false}}
```

The MongoDB connection and JSON resources can be reused by every MongoDB step;
only the resource path is passed in the feature step.
