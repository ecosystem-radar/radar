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

"""REST tools used by the ecosystem engineer."""

import os
import time
from urllib.parse import quote

import httpx

DEFAULT_ECOSYSTEM_API = "http://radar-central:8080"
DEFAULT_ORCHESTRATOR_API = "http://radar-execution-orchestrator:8080"


class EcosystemTools:

    def __init__(
        self,
        ecosystem_api: str | None = None,
        orchestrator_api: str | None = None,
        project_id: str | None = None,
    ):
        self.ecosystem_api = (ecosystem_api or os.getenv(
            "ECOSYSTEM_API_URL", DEFAULT_ECOSYSTEM_API)).rstrip("/")
        self.orchestrator_api = (orchestrator_api or os.getenv(
            "ORCHESTRATOR_API_URL", DEFAULT_ORCHESTRATOR_API)).rstrip("/")
        self.project_id = project_id or os.getenv("RADAR_PROJECT_ID", "00000000-0000-0000-0000-000000000001")
        self.client = httpx.Client(timeout=30.0)

    def close(self) -> None:
        self.client.close()

    def ecosystem_id(self, name: str) -> str:
        return f"/{self.project_id}/ecosystems/{name}/{name}.json"

    def create_ecosystem_with_file(self, name: str, content: str) -> dict:
        """Write the ecosystem JSON through the ecosystem REST API."""
        body = {"ecosystemId": self.ecosystem_id(name), "content": content}
        response = self.client.post(f"{self.ecosystem_api}/api/ecosystems/source", json=body)
        if response.status_code >= 400:
            # Update an existing source instead of failing the whole run.
            response = self.client.put(f"{self.ecosystem_api}/api/ecosystems/source", json=body)
        if response.status_code >= 400:
            raise RuntimeError(
                f"save ecosystem failed: HTTP {response.status_code}: {response.text[:500]}")
        return response.json()

    def read_ecosystem(self, ecosystem: str) -> dict | None:
        """Return the stored source of an ecosystem, or None when it does not exist."""
        response = self.client.get(
            f"{self.ecosystem_api}/api/ecosystems/source?ecosystemId={quote(self.ecosystem_id(ecosystem))}")
        if response.status_code >= 400:
            # The ecosystem service reports a missing ecosystem as an error, not 404.
            return None
        return response.json()

    def list_ecosystems(self) -> list[str]:
        try:
            response = self.client.get(f"{self.ecosystem_api}/api/ecosystems")
            response.raise_for_status()
        except Exception:
            return []
        return [str(item.get("name")) for item in response.json() if item.get("name")]

    def save_resource(self, ecosystem: str, path: str, content: str) -> dict:
        response = self.client.post(
            f"{self.ecosystem_api}/api/ecosystems/resources",
            json={"ecosystemId": self.ecosystem_id(ecosystem), "path": path, "content": content},
        )
        response.raise_for_status()
        return response.json()

    def create_ground(self, ecosystem: str) -> dict:
        response = self.client.post(
            f"{self.ecosystem_api}/api/ecosystems/{ecosystem}/createGround")
        response.raise_for_status()
        return response.json()

    def ground_status(self, ecosystem: str) -> dict:
        response = self.client.get(
            f"{self.orchestrator_api}/api/grounds/status?ecosystemId={quote(self.ecosystem_id(ecosystem))}")
        response.raise_for_status()
        return response.json()

    def stop_ground(self, ecosystem: str) -> dict:
        response = self.client.post(
            f"{self.orchestrator_api}/api/grounds/stop?ecosystemId={quote(self.ecosystem_id(ecosystem))}")
        response.raise_for_status()
        return response.json() if response.content else {}

    def launch_ecosystem(self, ecosystem: str) -> dict:
        response = self.client.post(
            f"{self.orchestrator_api}/api/grounds/start",
            params={"async": "true", "ecosystemId": self.ecosystem_id(ecosystem)},
        )
        response.raise_for_status()
        return self.wait_until_up(ecosystem)

    def wait_until_up(self, ecosystem: str, timeout: float = 180.0) -> dict:
        deadline = time.monotonic() + timeout
        last = {}
        while time.monotonic() < deadline:
            response = self.client.get(
                f"{self.orchestrator_api}/api/grounds/status?ecosystemId={quote(self.ecosystem_id(ecosystem))}")
            if response.status_code < 500:
                last = response.json()
                if last.get("overall") == "UP":
                    return last
                if last.get("overall") == "FAILED":
                    raise RuntimeError(
                        f"ground {ecosystem} failed: {last.get('message') or 'unknown error'}")
            time.sleep(2)
        raise RuntimeError(
            f"ground {ecosystem} did not become UP; last status: {last}")

    def probe(self, url: str, expected: str) -> dict:
        candidates = [url]
        if "localhost" in url:
            candidates.append(url.replace("localhost", "host.docker.internal"))
        if "127.0.0.1" in url:
            candidates.append(url.replace("127.0.0.1", "host.docker.internal"))
        candidates.append(url.replace("host.docker.internal", "172.17.0.1"))
        last_error = None
        for candidate in dict.fromkeys(candidates):
            try:
                response = self.client.get(candidate)
                if expected in response.text:
                    return {
                        "url": candidate,
                        "status": response.status_code,
                        "matched": expected,
                    }
                last_error = f"GET {candidate} returned {response.status_code}: {response.text[:200]}"
            except Exception as exc:
                last_error = f"GET {candidate} failed: {exc}"
        raise RuntimeError(last_error or f"no probe URL for {url}")
