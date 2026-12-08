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

import json
import os
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

CONFIG_DIR = Path(os.getenv("HTTP_CONFIG_DIR", "/config"))
CALL_DIR = CONFIG_DIR / "calls"


def load_calls():
    calls = []
    for path in sorted(CALL_DIR.glob("*.json")):
        call = json.loads(path.read_text())
        if "request" not in call or "response" not in call:
            raise SystemExit(f"call {path} must contain request and response")
        calls.append(call)
    return calls


CALLS = load_calls()


def matches(expected, actual):
    return all(actual.get(key) == value for key, value in (expected or {}).items())


def headers_match(expected, actual):
    for name, value in (expected or {}).items():
        if actual.get(name) != value:
            return False
    return True


def find_call(method, path, query, body, headers):
    for call in CALLS:
        request = call["request"]
        if request.get("method", "GET").upper() != method:
            continue
        if request.get("path", "") != path:
            continue
        if not matches(request.get("query"), query):
            continue
        if not headers_match(request.get("headers"), headers):
            continue
        expected_body = request.get("body")
        if expected_body is not None and expected_body != body:
            continue
        return call
    return None


class Handler(BaseHTTPRequestHandler):
    def _json(self, status, payload, headers=None):
        self._send(status, json.dumps(payload), headers, "application/json")

    def _send(self, status, payload, headers=None, default_content_type="text/plain; charset=utf-8"):
        if payload is None:
            body = b""
        elif isinstance(payload, bytes):
            body = payload
        elif isinstance(payload, str):
            body = payload.encode("utf-8")
        else:
            body = json.dumps(payload).encode("utf-8")
            default_content_type = "application/json"
        self.send_response(status)
        sent = {name.lower() for name in (headers or {})}
        if "content-type" not in sent:
            self.send_header("Content-Type", default_content_type)
        for name, value in (headers or {}).items():
            self.send_header(name, value)
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        if body:
            self.wfile.write(body)

    def _handle(self, method):
        parsed = urlparse(self.path)
        if parsed.path == "/health":
            self._json(200, {"status": "UP"})
            return
        length = int(self.headers.get("Content-Length", "0"))
        raw = self.rfile.read(length) if length else b""
        body = None
        if raw:
            try:
                body = json.loads(raw)
            except json.JSONDecodeError:
                self._json(400, {"error": "invalid JSON body"})
                return
        query = {key: values[0] for key, values in parse_qs(parsed.query).items()}
        call = find_call(method, parsed.path, query, body, self.headers)
        if call is None:
            self._json(404, {"error": "no fixture matched", "method": method, "path": parsed.path})
            return
        response = call["response"]
        status = int(response.get("status", 200))
        headers = response.get("headers") or {}
        payload = response.get("body")
        if status == 204 or payload is None:
            self._send(status, None, headers)
            return
        self._send(status, payload, headers)

    def do_GET(self):
        self._handle("GET")

    def do_POST(self):
        self._handle("POST")

    def do_PUT(self):
        self._handle("PUT")

    def do_DELETE(self):
        self._handle("DELETE")

    def log_message(self, fmt, *args):
        print("[http-rest-server] " + (fmt % args), flush=True)


if __name__ == "__main__":
    print("[http-rest-server] listening on :80", flush=True)
    ThreadingHTTPServer(("0.0.0.0", int(os.getenv("PORT", "80"))), Handler).serve_forever()
