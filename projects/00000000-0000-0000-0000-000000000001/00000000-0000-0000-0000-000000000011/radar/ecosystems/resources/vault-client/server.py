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

"""Tiny Vault-backed settings service used by the Radar self-test ground."""

import json
import os
import urllib.error
import urllib.request
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

PORT = int(os.getenv("PORT", "8080"))
VAULT_ADDR = os.getenv("VAULT_ADDR", "http://vault:8200").rstrip("/")
VAULT_TOKEN = os.getenv("VAULT_TOKEN", "radar-root")
VAULT_MOUNT = os.getenv("VAULT_MOUNT", "secret").strip("/")
SECRET_PATH = os.getenv("VAULT_SECRET_PATH", "app/service/config").strip("/")


def vault_url() -> str:
    return f"{VAULT_ADDR}/v1/{VAULT_MOUNT}/data/{SECRET_PATH}"


def vault_get() -> dict:
    request = urllib.request.Request(vault_url(), headers={"X-Vault-Token": VAULT_TOKEN})
    with urllib.request.urlopen(request, timeout=10) as response:
        payload = json.loads(response.read().decode("utf-8") or "{}")
    data = payload.get("data", {}).get("data", {})
    if not isinstance(data, dict):
        raise ValueError("Vault secret is not a JSON object")
    return data


def vault_put(data: dict) -> None:
    body = json.dumps({"data": data}).encode("utf-8")
    request = urllib.request.Request(
        vault_url(),
        data=body,
        method="POST",
        headers={"X-Vault-Token": VAULT_TOKEN, "Content-Type": "application/json"},
    )
    with urllib.request.urlopen(request, timeout=10) as response:
        response.read()


class Handler(BaseHTTPRequestHandler):
    def do_GET(self):
        if self.path == "/health":
            self.send_json(200, {"status": "ok"})
            return
        if self.path != "/settings":
            self.send_json(404, {"error": "not found"})
            return
        try:
            self.send_json(200, vault_get())
        except urllib.error.HTTPError as error:
            if error.code == 404:
                self.send_json(404, {"error": "settings not found"})
            else:
                self.send_json(502, {"error": f"Vault returned HTTP {error.code}"})
        except Exception as error:
            self.send_json(502, {"error": str(error)})

    def do_POST(self):
        if self.path != "/settings":
            self.send_json(404, {"error": "not found"})
            return
        try:
            length = int(self.headers.get("Content-Length", "0"))
            data = json.loads(self.rfile.read(length).decode("utf-8"))
            if not isinstance(data, dict):
                self.send_json(400, {"error": "settings must be a JSON object"})
                return
            vault_put(data)
            self.send_json(200, {"status": "updated"})
        except Exception as error:
            self.send_json(502, {"error": str(error)})

    def send_json(self, status: int, payload: dict):
        body = json.dumps(payload).encode("utf-8")
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def log_message(self, format, *args):
        return


if __name__ == "__main__":
    ThreadingHTTPServer(("0.0.0.0", PORT), Handler).serve_forever()
