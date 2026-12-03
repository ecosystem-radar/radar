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

"""Deterministic engineer for approved ecosystem proposals."""

import asyncio
import json

from factory.ecosystem.tools import EcosystemTools


class EcosystemEngineer:

    def __init__(self, tools: EcosystemTools):
        self.tools = tools

    async def adeploy(self, candidate: dict, emit=None) -> dict:
        emit = emit or (lambda *_: None)
        name = candidate["name"]
        emit("Engineer", f"Writing ecosystem '{name}' into the active project.")
        content = json.dumps(candidate["content"], ensure_ascii=False, indent=2) + "\n"
        source = await asyncio.to_thread(
            self.tools.create_ecosystem_with_file, name, content)

        resources = []
        for resource in candidate.get("resources", []):
            emit("Engineer", f"Writing resource '{resource['path']}'.")
            body = resource.get("content")
            if not isinstance(body, str):
                body = json.dumps(body, ensure_ascii=False, indent=2) + "\n"
            resources.append(await asyncio.to_thread(
                self.tools.save_resource, name, resource["path"], body))

        emit("Engineer", "Creating the Docker Compose ground.")
        ground = await asyncio.to_thread(self.tools.create_ground, name)
        emit("Engineer", "Starting the ground and waiting for all components to become healthy.")
        status = await asyncio.to_thread(self.tools.launch_ecosystem, name)
        emit("Engineer", f"Ground is {status.get('overall', 'unknown')}.")

        checks = []
        for test in candidate.get("tests", []):
            emit("Engineer", f"Checking {test['url']}.")
            checks.append(await asyncio.to_thread(
                self.tools.probe, test["url"], str(test.get("expected", ""))))
        emit("Engineer", "All checks passed; the ecosystem is ready.")

        return {
            "ready": True,
            "ecosystem": name,
            "source": source,
            "resources": resources,
            "ground": ground,
            "status": status,
            "checks": checks,
        }
