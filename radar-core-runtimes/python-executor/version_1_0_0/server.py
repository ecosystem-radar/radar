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

import io
import json
import os
import subprocess
import sys
import tempfile
import zipfile
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

MAX_ZIP_BYTES = 10 * 1024 * 1024


def extract_zip(payload: bytes, root: Path) -> None:
    with zipfile.ZipFile(io.BytesIO(payload)) as archive:
        for info in archive.infolist():
            name = info.filename.replace("\\", "/")
            if name.startswith("/") or ".." in Path(name).parts:
                raise ValueError("invalid archive entry: " + name)
            target = (root / name).resolve()
            if not str(target).startswith(str(root.resolve()) + os.sep):
                raise ValueError("archive entry escapes work directory: " + name)
            if info.is_dir():
                target.mkdir(parents=True, exist_ok=True)
                continue
            target.parent.mkdir(parents=True, exist_ok=True)
            with archive.open(info) as source, open(target, "wb") as destination:
                destination.write(source.read())


class Handler(BaseHTTPRequestHandler):
    def send_json(self, status: int, payload: dict) -> None:
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        if urlparse(self.path).path == "/health":
            self.send_json(200, {"status": "UP"})
        else:
            self.send_json(404, {"error": "not found"})

    def do_POST(self):
        if urlparse(self.path).path != "/execute":
            self.send_json(404, {"error": "not found"})
            return
        length = int(self.headers.get("Content-Length", "0"))
        if length <= 0 or length > MAX_ZIP_BYTES:
            self.send_json(400, {"error": "invalid zip size"})
            return
        query = parse_qs(urlparse(self.path).query)
        entrypoint = (query.get("entrypoint") or [""])[0]
        timeout = int((query.get("timeoutSeconds") or ["60"])[0])
        try:
            args = json.loads((query.get("args") or ["[]"])[0])
        except Exception as error:
            self.send_json(400, {"error": "invalid args: " + str(error)})
            return
        if not entrypoint or entrypoint.startswith("/") or ".." in Path(entrypoint).parts:
            self.send_json(400, {"error": "invalid entrypoint"})
            return
        payload = self.rfile.read(length)
        try:
            with tempfile.TemporaryDirectory(prefix="radar-runtime-", dir="/tmp") as directory:
                root = Path(directory)
                extract_zip(payload, root)
                script = (root / entrypoint).resolve()
                if not str(script).startswith(str(root.resolve()) + os.sep) or not script.is_file():
                    raise ValueError("entrypoint not found: " + entrypoint)
                try:
                    completed = subprocess.run(
                        [sys.executable, str(script)] + [str(arg) for arg in args],
                        cwd=root, capture_output=True, text=True, timeout=timeout, check=False)
                    stdout, stderr, code = completed.stdout, completed.stderr, completed.returncode
                except subprocess.TimeoutExpired:
                    stdout, stderr, code = "", "python script timed out", 124
                try:
                    result = json.loads(stdout)
                except Exception:
                    result = None
                self.send_json(200, {"exitCode": code, "stdout": stdout,
                                     "stderr": stderr, "result": result})
        except Exception as error:
            self.send_json(400, {"error": str(error)})


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "8000"))), Handler).serve_forever()
