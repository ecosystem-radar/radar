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

"""Extension hub: read-only catalogs plus a custom-extension CRUD API.

The hub merges two extension repositories from its volume:
`/extensions/builtin` (owned and refreshed by the image) and
`/extensions/custom` (managed through the API below). Custom entries replace
built-in entries with the same extension identity.
"""

from http.server import SimpleHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import unquote, urlsplit
import base64
import binascii
import hashlib
import io
import json
import os
import re
import threading
import zipfile

ROOT = Path(os.environ.get("HUB_ROOT", "/extensions")).resolve()
BUILTIN = ROOT / "builtin"
CUSTOM = ROOT / "custom"
REPOSITORIES = (CUSTOM, BUILTIN)
KINDS = ("units", "steps", "libraries", "runtimes")
IDENTITY_FIELDS = {
    "units": ("type", "version"),
    "steps": ("group", "name", "version"),
    "libraries": ("name", "version"),
    "runtimes": ("name", "version"),
}
FILES = {"units": True, "steps": True, "libraries": True, "runtimes": False}
SOURCE_PATH = re.compile(r"^/extensions/units/([^/]+)/([^/]+)/source$")
STEP_SOURCE_PATH = re.compile(r"^/extensions/steps/([^/]+)/([^/]+)/source$")
TOKEN = re.compile(r"^[A-Za-z0-9][A-Za-z0-9._-]*$")
MAX_BODY = 128 * 1024 * 1024
WRITE_LOCK = threading.Lock()


class ApiError(Exception):
    def __init__(self, status, message):
        super().__init__(message)
        self.status = status
        self.message = message


def catalog_path(repository, kind):
    return repository / kind / "catalog.json"


def read_catalog(repository, kind):
    path = catalog_path(repository, kind)
    if not path.is_file():
        return []
    with open(path, encoding="utf-8") as handle:
        value = json.load(handle).get(kind, [])
    if not isinstance(value, list):
        raise ValueError(f"{path} must contain a list under {kind}")
    return value


def entries(repository, kind):
    return read_catalog(repository, kind)


def write_catalog(kind, entries_to_write):
    path = catalog_path(CUSTOM, kind)
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_name(path.name + ".tmp")
    temporary.write_text(json.dumps({kind: entries_to_write}, indent=2) + "\n", encoding="utf-8")
    os.replace(temporary, path)


def identity(kind, entry):
    if kind == "units":
        return (entry.get("type"), entry.get("version"))
    if kind == "steps":
        return (entry.get("group"), entry.get("name"), entry.get("version"))
    return (entry.get("name"), entry.get("version"))


def merged_entries(kind):
    merged = {}
    for repository in (BUILTIN, CUSTOM):
        for entry in entries(repository, kind):
            merged[identity(kind, entry)] = entry
    return list(merged.values())


def find_unit(unit_type, version):
    for entry in merged_entries("units"):
        if entry.get("type") == unit_type and entry.get("version") == version:
            return entry
    return None


def find_step(group, name):
    for entry in merged_entries("steps"):
        if entry.get("group") == group and entry.get("name") == name:
            return entry
    return None


def relative_jar_path(kind, entry):
    value = entry.get("file", "")
    if kind == "steps" and value.startswith("steps/"):
        value = value[len("steps/"):]
    return value


def find_jar(kind, entry):
    relative = relative_jar_path(kind, entry)
    if not relative:
        raise KeyError("extension has no jar file")
    for repository in REPOSITORIES:
        path = (repository / kind / relative).resolve()
        base = (repository / kind).resolve()
        if (path == base or base in path.parents) and path.is_file():
            return path
    raise FileNotFoundError(f"{kind} extension jar not found: {relative}")


def find_static(relative):
    for repository in REPOSITORIES:
        base = repository.resolve()
        destination = (base / relative).resolve()
        if (destination == base or base in destination.parents) and destination.exists():
            return destination
    return None


def read_source(entry):
    source = entry.get("source")
    if not source:
        raise KeyError("unit has no source")
    with zipfile.ZipFile(find_jar("units", entry)) as archive:
        return archive.read(source).decode("utf-8")


def readme_path(entry):
    source = str(entry.get("source") or "").rstrip("/")
    if source.endswith(".yaml") or source.endswith(".yml"):
        parent = source.rsplit("/", 1)[0] if "/" in source else ""
        return f"{parent}/README.md" if parent else "README.md"
    return f"{source}/README.md" if source else "README.md"


def read_readme(kind, entry):
    path = readme_path(entry)
    try:
        with zipfile.ZipFile(find_jar(kind, entry)) as archive:
            return archive.read(path).decode("utf-8")
    except KeyError:
        return ""


def token_value(entry, field):
    value = entry.get(field)
    if not isinstance(value, str) or not TOKEN.fullmatch(value.strip()):
        raise ApiError(400, f"{field} must be a simple identifier")
    return value.strip()


def tags_value(entry):
    if "tags" not in entry:
        return
    value = entry["tags"]
    if not isinstance(value, list):
        raise ApiError(400, "tags must be a list")
    tags = []
    for item in value:
        if not isinstance(item, str):
            raise ApiError(400, "tags must contain only strings")
        tag = item.strip().lower()
        if not re.fullmatch(r"[a-z0-9][a-z0-9._-]*", tag):
            raise ApiError(400, "each tag must be a simple lowercase identifier")
        if tag not in tags:
            tags.append(tag)
    entry["tags"] = tags


def image_value(entry, field):
    value = entry.get(field)
    if not isinstance(value, str) or not value.strip():
        raise ApiError(400, f"{field} is required")
    value = value.strip()
    if not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._/:@-]*", value):
        raise ApiError(400, f"{field} must be a valid image reference")
    return value


def path_value(entry, field):
    value = entry.get(field)
    if not isinstance(value, str) or not value.strip():
        raise ApiError(400, f"{field} is required")
    value = value.strip().replace("\\", "/")
    while value.startswith("/"):
        value = value[1:]
    parts = [part for part in value.split("/") if part]
    if not parts or any(part in (".", "..") for part in parts):
        raise ApiError(400, f"{field} must be a safe relative path")
    return "/".join(parts)


def canonical_file(kind, entry):
    suffix = entry["version"].replace(".", "_")
    if kind == "units":
        ground = token_value(entry, "groundType")
        return f"{ground}/{entry['name']}-{ground}-v_{suffix}.jar"
    if kind == "steps":
        return f"steps/{entry['group']}/{entry['name']}-v_{suffix}.jar"
    if kind == "libraries":
        return f"{entry['name']}/{entry['name']}-v_{suffix}.jar"
    return None


def normalize_entry(kind, raw):
    if not isinstance(raw, dict):
        raise ApiError(400, "entry must be a JSON object")
    entry = dict(raw)
    tags_value(entry)
    if kind == "units":
        identity_fields = ("name", "type", "version")
        for field in identity_fields:
            entry[field] = token_value(entry, field)
        entry["groundType"] = token_value(entry, "groundType") if "groundType" in entry else "docker"
        for field in ("service", "source"):
            entry[field] = path_value(entry, field)
        if not re.fullmatch(r"[A-Za-z_$][A-Za-z0-9_$.]*", entry["service"]):
            raise ApiError(400, "service must be a Java class name")
        entry["file"] = canonical_file(kind, entry)
    elif kind == "steps":
        for field in ("name", "group", "version", "package"):
            entry[field] = token_value(entry, field)
        if not re.fullmatch(r"[A-Za-z_][A-Za-z0-9_.]*", entry["package"]):
            raise ApiError(400, "package must be a Java package name")
        entry["source"] = path_value(entry, "source")
        entry.setdefault("type", "custom")
        entry.setdefault("description", "")
        entry.setdefault("stepDefinition", [])
        entry.setdefault("parameters", [])
        entry.setdefault("dependencies", [])
        entry.setdefault("libraries", [])
        entry.setdefault("path", entry["source"])
        entry["file"] = canonical_file(kind, entry)
        for field in ("stepDefinition", "parameters", "dependencies", "libraries"):
            if not isinstance(entry[field], list):
                raise ApiError(400, f"{field} must be a list")
    elif kind == "libraries":
        for field in ("name", "version"):
            entry[field] = token_value(entry, field)
        entry.setdefault("description", "")
        entry.setdefault("dependencies", [])
        entry["file"] = canonical_file(kind, entry)
        if not isinstance(entry["dependencies"], list):
            raise ApiError(400, "dependencies must be a list")
    elif kind == "runtimes":
        entry["name"] = token_value(entry, "name")
        entry["version"] = token_value(entry, "version")
        entry["image"] = image_value(entry, "image")
        port = entry.setdefault("port", 8000)
        if not isinstance(port, int) or isinstance(port, bool) or port < 1 or port > 65535:
            raise ApiError(400, "port must be an integer between 1 and 65535")
        entry.setdefault("healthPath", "/health")
        entry.setdefault("executePath", "/execute")
        entry.setdefault("description", "")
        entry.pop("file", None)
    else:
        raise ApiError(404, "unknown extension kind")
    return entry


def validate_jar(kind, entry, content):
    if not zipfile.is_zipfile(io.BytesIO(content)):
        raise ApiError(400, "jarBase64 is not a valid jar/zip file")
    try:
        with zipfile.ZipFile(io.BytesIO(content)) as archive:
            names = set(archive.namelist())
    except zipfile.BadZipFile as error:
        raise ApiError(400, f"cannot read jar: {error}") from error
    if kind == "units":
        if entry["source"] not in names:
            raise ApiError(400, f"jar does not contain unit source {entry['source']}")
        service = entry["service"].replace(".", "/") + ".class"
        if service not in names:
            raise ApiError(400, f"jar does not contain service class {entry['service']}")
    elif kind == "steps":
        source = entry["source"].rstrip("/")
        if source not in names and f"{source}/definition.yaml" not in names:
            raise ApiError(400, f"jar does not contain step source {entry['source']}")
        if not any(name.endswith(".class") for name in names):
            raise ApiError(400, "step jar does not contain compiled classes")
    elif kind == "libraries":
        if not any(name.endswith(".class") for name in names):
            raise ApiError(400, "library jar does not contain compiled classes")


def storage_path(kind, entry):
    return CUSTOM / kind / relative_jar_path(kind, entry)


def write_bytes(path, content):
    path.parent.mkdir(parents=True, exist_ok=True)
    temporary = path.with_name(path.name + ".tmp")
    temporary.write_bytes(content)
    os.replace(temporary, path)


def jar_from_body(kind, body):
    if not FILES[kind]:
        if body.get("jarBase64") is not None:
            raise ApiError(400, f"{kind} do not accept jarBase64")
        return None
    value = body.get("jarBase64")
    if value is None:
        return None
    if not isinstance(value, str) or not value.strip():
        raise ApiError(400, "jarBase64 must be a non-empty base64 string")
    try:
        return base64.b64decode(value, validate=True)
    except (binascii.Error, ValueError) as error:
        raise ApiError(400, f"invalid jarBase64: {error}") from error


def custom_entries(kind):
    return entries(CUSTOM, kind)


def find_custom_entry(kind, wanted_identity):
    for entry in custom_entries(kind):
        if identity(kind, entry) == wanted_identity:
            return entry
    return None


def identity_from_parts(kind, parts):
    fields = IDENTITY_FIELDS[kind]
    if len(parts) != len(fields):
        raise ApiError(400, f"{kind} identity needs {len(fields)} path segments")
    value = tuple(token_value({field: part}, field) for field, part in zip(fields, parts))
    return value


def custom_parts(path):
    if path == "/extensions/custom":
        return []
    if not path.startswith("/extensions/custom/"):
        return None
    return [unquote(part) for part in path[len("/extensions/custom/"):].split("/") if part]


def identity_response(kind, wanted_identity):
    return {"kind": kind, "identity": dict(zip(IDENTITY_FIELDS[kind], wanted_identity))}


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
        destination = find_static(relative)
        if destination is None:
            return str(ROOT / "__not_found__")
        return str(destination)

    def do_GET(self):
        path = urlsplit(self.path).path
        if path == "/health":
            self.respond(200, {"status": "UP"})
            return
        if path.startswith("/extensions/custom"):
            try:
                self.custom_get(custom_parts(path))
            except ApiError as error:
                self.respond(error.status, {"error": error.message})
            except Exception as error:
                self.respond(500, {"error": str(error)})
            return
        if path.startswith("/extensions/") and path.endswith("/catalog.json"):
            kind = path[len("/extensions/"):-len("/catalog.json")]
            if kind in KINDS:
                try:
                    self.catalog(kind)
                except Exception as error:
                    self.respond(500, {"error": str(error)})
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

    def do_POST(self):
        self.custom_write("POST")
    def do_PUT(self):
        self.custom_write("PUT")
    def do_DELETE(self):
        self.custom_write("DELETE")

    def custom_get(self, parts):
        if parts is None or parts:
            raise ApiError(404, "not found")
        self.respond(200, {kind: custom_entries(kind) for kind in KINDS})

    def custom_write(self, method):
        path = urlsplit(self.path).path
        try:
            parts = custom_parts(path)
            if parts is None:
                raise ApiError(404, "not found")
            if not parts:
                raise ApiError(405, "method not allowed")
            kind = parts[0]
            if kind not in KINDS:
                raise ApiError(404, "unknown extension kind")
            if method == "POST":
                if len(parts) != 1:
                    raise ApiError(405, "POST uses the kind collection URL")
                self.upload(kind, None, True)
            elif method == "PUT":
                if len(parts) < 2:
                    raise ApiError(405, "PUT needs an extension identity")
                self.upload(kind, identity_from_parts(kind, parts[1:]), False)
            else:
                if len(parts) < 2:
                    raise ApiError(405, "DELETE needs an extension identity")
                self.delete(kind, identity_from_parts(kind, parts[1:]))
        except ApiError as error:
            self.respond(error.status, {"error": error.message})
        except Exception as error:
            self.respond(500, {"error": str(error)})

    def upload(self, kind, wanted_identity, create_only):
        body = self.read_json_body()
        entry = normalize_entry(kind, body.get("entry"))
        if wanted_identity is not None:
            if identity(kind, entry) != wanted_identity:
                raise ApiError(400, "entry identity does not match the URL")
        else:
            wanted_identity = identity(kind, entry)
        jar = jar_from_body(kind, body)
        with WRITE_LOCK:
            current = custom_entries(kind)
            existing = next((item for item in current if identity(kind, item) == wanted_identity), None)
            if create_only and existing is not None:
                raise ApiError(409, "custom extension already exists")
            if kind in ("units", "steps", "libraries"):
                if jar is None:
                    if existing is None:
                        raise ApiError(400, "jarBase64 is required for a new extension")
                    old_file = storage_path(kind, existing)
                    if not old_file.is_file():
                        raise ApiError(400, "existing extension jar is missing; provide jarBase64")
                    jar = old_file.read_bytes()
                validate_jar(kind, entry, jar)
                entry["hash"] = hashlib.sha256(jar).hexdigest()
                write_bytes(storage_path(kind, entry), jar)
            elif jar is not None:
                raise ApiError(400, "runtimes do not accept jarBase64")
            created = existing is None
            if created:
                current.append(entry)
            else:
                current = [entry if identity(kind, item) == wanted_identity else item for item in current]
            write_catalog(kind, current)
        self.respond(201 if created else 200,
                     identity_response(kind, wanted_identity) | {"entry": entry, "created": created})

    def delete(self, kind, wanted_identity):
        with WRITE_LOCK:
            current = custom_entries(kind)
            target = next((item for item in current if identity(kind, item) == wanted_identity), None)
            if target is None:
                raise ApiError(404, "custom extension not found")
            remaining = [item for item in current if identity(kind, item) != wanted_identity]
            if kind in ("units", "steps", "libraries"):
                target_file = relative_jar_path(kind, target)
                if not any(relative_jar_path(kind, item) == target_file for item in remaining):
                    path = storage_path(kind, target)
                    if path.is_file():
                        path.unlink()
            write_catalog(kind, remaining)
        self.respond(200, identity_response(kind, wanted_identity) | {"deleted": True})

    def read_json_body(self):
        raw_length = self.headers.get("Content-Length")
        if raw_length is None:
            raise ApiError(411, "Content-Length is required")
        try:
            length = int(raw_length)
        except ValueError as error:
            raise ApiError(400, "invalid Content-Length") from error
        if length <= 0:
            raise ApiError(400, "JSON body is required")
        if length > MAX_BODY:
            raise ApiError(413, "request body is too large")
        try:
            body = json.loads(self.rfile.read(length).decode("utf-8"))
        except (UnicodeDecodeError, json.JSONDecodeError) as error:
            raise ApiError(400, f"invalid JSON body: {error}") from error
        if not isinstance(body, dict):
            raise ApiError(400, "JSON body must be an object")
        return body

    def catalog(self, kind):
        self.respond(200, {kind: merged_entries(kind)})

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
                "readme": read_readme("units", entry),
            })
        except Exception as error:
            self.respond(500, {"error": str(error)})

    def step_source(self, group, name):
        entry = find_step(group, name)
        if entry is None:
            self.respond(404, {"error": "step not found"})
            return
        try:
            source = str(entry.get("source") or "").rstrip("/")
            with zipfile.ZipFile(find_jar("steps", entry)) as archive:
                try:
                    content = archive.read(source).decode("utf-8")
                except KeyError:
                    content = archive.read(f"{source}/definition.yaml").decode("utf-8")
            self.respond(200, {
                "name": entry.get("name"),
                "group": group,
                "source": entry.get("source"),
                "content": content,
                "readme": read_readme("steps", entry),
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
