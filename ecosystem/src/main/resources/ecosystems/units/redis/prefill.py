#!/usr/bin/env python3
# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
#     http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
"""Load a prefill resource into a running Redis instance.

A .txt file holds redis-cli commands, one per line.
A .json file holds an object of key -> value pairs.
"""

import json
import shlex
import sys

import redis


def load(path: str, port: int) -> None:
    client = redis.Redis(host="127.0.0.1", port=port)
    text = open(path, encoding="utf-8").read()
    if path.endswith(".json"):
        data = json.loads(text)
        if not isinstance(data, dict):
            raise SystemExit("redis json prefill must be an object of key/value pairs")
        for key, value in data.items():
            if isinstance(value, str):
                client.set(key, value)
            else:
                client.set(key, json.dumps(value))
        return
    for line in text.splitlines():
        line = line.strip()
        if not line or line.startswith("#"):
            continue
        client.execute_command(*shlex.split(line))


if __name__ == "__main__":
    load(sys.argv[1], int(sys.argv[2]))
