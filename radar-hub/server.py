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

"""Read-only extension hub: static files and sources stored inside jars.

One service replaces the former nginx + sidecar pair. It serves the extension
catalog and jars directly and reads source entries from those jars for the UI.
"""

from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlsplit
import json
import os
import re
import zipfile

ROOT = Path(os.environ.get("HUB_ROOT", "/extensions")).resolve()
ROOT_STRING = str(ROOT)
CATALOG = ROOT / "units" / "catalog.json"
SOURCE_PATH = re.compile(r"^/extensions/units/([^/]+)/([^/]+)/source$")
STEP_SOURCE_PATH = re.compile(r"^/extensions/steps/([^/]+)/([^/]+)/source$")


def catalog_units():
    with open(CATALOG, encoding="utf-8") as handle:
        return json.load(handle).get("units", [])


def step_catalog():
    with open(ROOT / "steps" / "catalog.json", encoding="utf-8") as handle:
        return json.load(handle).get("steps", [])


def find_step(group, name):
    for entry in step_catalog():
        if entry.get("group") == group and entry.get("name") == name:
            return entry
    return None


def find_unit(unit_type, version):
    for entry in catalog_units():
        if entry.get("type") == unit_type and entry.get("version") == version:
            return entry
    return None


def read_source(entry):
    source = entry.get("source")
    if not source:
        raise KeyError("unit has no source")
    jar = ROOT / "units" / entry.get("file", "")
    with zipfile.ZipFile(jar) as archive:
        return archive.read(source).decode("utf-8")


class Handler(SimpleHTTPRequestHandler):
    extensions_map = {
        **SimpleHTTPRequestHandler.extensions_map,
        ".jar": "application/java-archive",
        ".json": "application/json",
    }

    def translate_path(self, path):
        parsed = urlsplit(path).path
        if not parsed.startswith("/extensions/"):
            return str(ROOT / "__not_found__")
        relative = unquote(parsed[len("/extensions/"):])
        destination = (ROOT / relative).resolve()
        if destination != ROOT and ROOT not in destination.parents:
            return str(ROOT / "__not_found__")
        return str(destination)

    def do_GET(self):
        path = urlsplit(self.path).path
        if path == "/health":
            self.respond(200, {"status": "UP"})
            return
        match = SOURCE_PATH.match(path)
        if match:
            self.unit_source(match.group(1), match.group(2))
            return
        step_match = STEP_SOURCE_PATH.match(path)
        if step_match:
            self.step_source(step_match.group(1), step_match.group(2))
            return
        if path.startswith("/extensions/"):
            super().do_GET()
            return
        self.respond(404, {"error": "not found"})

    def unit_source(self, unit_type, version):
        entry = find_unit(unit_type, version)
        if entry is None:
            self.respond(404, {"error": "unit not found"})
            return
        try:
            self.respond(200, {
                "name": entry.get("name"),
                "type": unit_type,
                "version": version,
                "source": entry.get("source"),
                "content": read_source(entry),
            })
        except Exception as error:
            self.respond(500, {"error": str(error)})

    def step_source(self, group, name):
        entry = find_step(group, name)
        if entry is None:
            self.respond(404, {"error": "step not found"})
            return
        try:
            file = entry.get("file", "")
            if file.startswith("steps/"):
                file = file[len("steps/"):]
            jar = ROOT / "steps" / file
            with zipfile.ZipFile(jar) as archive:
                source = str(entry.get("source") or "").rstrip("/")
                try:
                    content = archive.read(source).decode("utf-8")
                except KeyError:
                    content = archive.read(f"{source}/definition.yaml").decode("utf-8")
            self.respond(200, {
                "name": entry.get("name"),
                "group": group,
                "source": entry.get("source"),
                "content": content,
            })
        except Exception as error:
            self.respond(500, {"error": str(error)})

    def respond(self, status, body):
        payload = json.dumps(body).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json; charset=utf-8")
        self.send_header("Content-Length", str(len(payload)))
        self.end_headers()
        self.wfile.write(payload)

    def log_message(self, format, *args):
        return


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("HUB_PORT", "8080"))), Handler).serve_forever()
