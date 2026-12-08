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
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path
from urllib.parse import parse_qs, urlparse

CONFIG_DIR = Path(os.getenv("GRAPHQL_CONFIG_DIR", "/config"))
SCHEMA = (CONFIG_DIR / "schema.graphql").read_text()
QUERY_DIR = CONFIG_DIR / "queries"


def normalize(query):
    # Ignore insignificant JSON/GraphQL whitespace when locating a fixture.
    return " ".join((query or "").split())


def operation_name(query):
    match = re.search(r"\b(?:query|mutation|subscription)\s+([A-Za-z_]\w*)", query or "")
    return match.group(1) if match else None


def load_fixtures():
    fixtures = []
    for path in sorted(QUERY_DIR.glob("*.json")):
        fixture = json.loads(path.read_text())
        if "query" not in fixture or "response" not in fixture:
            raise SystemExit(f"fixture {path} must contain query and response")
        fixture["_query"] = normalize(fixture["query"])
        fixture["_operation"] = operation_name(fixture["query"])
        fixtures.append(fixture)
    return fixtures


FIXTURES = load_fixtures()


def find_fixture(query, variables):
    normalized = normalize(query)
    operation = operation_name(query)
    # Router planners may add __typename or reorder selections; match by
    # operation name first, then fall back to normalized query text.
    for fixture in FIXTURES:
        if fixture.get("_operation") and operation:
            expected_operation = fixture["_operation"]
            # Apollo Router suffixes operation names with the subgraph suffix,
            # e.g. GetUser__radar_selftesting_graphql__0.
            if operation != expected_operation and not operation.startswith(expected_operation + "__"):
                continue
        elif fixture["_query"] != normalized:
            continue
        expected = fixture.get("variables") or {}
        if all(variables.get(key) == value for key, value in expected.items()):
            return fixture
    return None


class Handler(BaseHTTPRequestHandler):
    def _json(self, status, payload):
        body = json.dumps(payload).encode()
        self.send_response(status)
        self.send_header("Content-Type", "application/json")
        self.send_header("Content-Length", str(len(body)))
        self.end_headers()
        self.wfile.write(body)

    def do_GET(self):
        parsed = urlparse(self.path)
        if parsed.path == "/health":
            self._json(200, {"status": "UP"})
            return
        if parsed.path == "/schema":
            self.send_response(200)
            self.send_header("Content-Type", "text/plain; charset=utf-8")
            self.end_headers()
            self.wfile.write(SCHEMA.encode())
            return
        self._json(404, {"error": "not found"})

    def do_POST(self):
        parsed = urlparse(self.path)
        if parsed.path == "/health":
            self._json(200, {"status": "UP"})
            return
        if parsed.path != "/graphql":
            self._json(404, {"error": "not found"})
            return
        length = int(self.headers.get("Content-Length", "0"))
        try:
            request = json.loads(self.rfile.read(length) or b"{}")
        except json.JSONDecodeError:
            self._json(400, {"errors": [{"message": "invalid JSON body"}]})
            return
        query = request.get("query", "")
        variables = request.get("variables") or {}
        print(f"[graphql-server] query={normalize(query)[:300]} variables={variables}", flush=True)
        if "_service" in query:
            self._json(200, {"data": {"_service": {"sdl": SCHEMA}}})
            return
        fixture = find_fixture(query, variables)
        if fixture is not None:
            print("[graphql-server] fixture matched", flush=True)
            self._json(200, fixture["response"])
            return
        print("[graphql-server] NO FIXTURE", flush=True)
        self._json(200, {"errors": [{"message": "no fixture matched the GraphQL request"}]})

    def log_message(self, fmt, *args):
        print("[graphql-server] " + (fmt % args), flush=True)


if __name__ == "__main__":
    port = int(os.getenv("PORT", "8080"))
    print(f"[graphql-server] listening on :{port}", flush=True)
    ThreadingHTTPServer(("0.0.0.0", port), Handler).serve_forever()
