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

"""Minimal JSON HTTP client with the radar_user cookie."""

import json
import urllib.error
import urllib.request

from radar_cli import config
from radar_cli.errors import RadarError


def url(base: str, path: str) -> str:
    return base.rstrip("/") + path


class Client:
    def __init__(self):
        self.cookie = None

    def request(self, method, target, body=None, timeout=60):
        data = None
        headers = {"Accept": "application/json"}
        if body is not None:
            data = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        if self.cookie:
            headers["Cookie"] = f"radar_user={self.cookie}"
        request = urllib.request.Request(target, data=data, method=method, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=timeout) as response:
                self._cookie(response)
                raw = response.read().decode()
        except urllib.error.HTTPError as error:
            detail = error.read().decode()[:300]
            raise RadarError(f"{method} {target} failed (HTTP {error.code}): {detail}") from error
        except urllib.error.URLError as error:
            raise RadarError(f"Cannot reach {target}: {error.reason}") from error
        return json.loads(raw) if raw.strip() else {}

    def get(self, target):
        return self.request("GET", target)

    def post(self, target, body=None):
        return self.request("POST", target, body)

    def delete(self, target):
        return self.request("DELETE", target)

    def login(self, email):
        self.post(url(config.CORE_URL, "/api/auth/login"), {"email": email})
        if not self.cookie:
            raise RadarError("login did not return a radar_user cookie")

    def _cookie(self, response):
        for header in response.headers.get_all("Set-Cookie") or []:
            for part in header.split(";"):
                if part.strip().startswith("radar_user="):
                    self.cookie = part.strip()[len("radar_user="):]



CLIENT = Client()
