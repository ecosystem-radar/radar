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

"""LLM ecosystem creator."""

import json
import re
from pathlib import Path
from urllib.parse import urlparse

from langchain_core.messages import HumanMessage, SystemMessage

PROMPT_PATH = Path(__file__).with_name("prompt.md")


class EcosystemCreator:

    def __init__(self, llm):
        self.llm = llm
        self.system_prompt = PROMPT_PATH.read_text(encoding="utf-8")

    async def acreate(self, request: str, feedback: str | None = None,
                      current: dict | None = None, current_name: str | None = None,
                      emit=None) -> dict:
        emit = emit or (lambda *_: None)
        emit("Creator", "Reading the unit catalogue and the request.")
        response = await self.llm.ainvoke([
            SystemMessage(content=self.system_prompt),
            HumanMessage(content=self._human(request, feedback, current, current_name)),
        ])
        return self._candidate(response, current_name, emit)

    @staticmethod
    def _human(request: str, feedback: str | None, current: dict | None,
               current_name: str | None) -> str:
        if isinstance(current, dict) and current:
            name = current_name or str(current.get("name") or "")
            human = (
                f"Edit the existing ecosystem '{name}'.\n"
                f"Requested change:\n{request}\n\n"
                f"Current ecosystem JSON:\n```json\n"
                f"{json.dumps(current, ensure_ascii=False, indent=2)}\n```\n"
                "Return the full updated ecosystem JSON with the same name. Keep every "
                "unit and resource the requested change does not touch."
            )
        else:
            human = f"Create this ecosystem:\n{request}"
        if feedback:
            human += f"\n\nThe verifier rejected the previous proposal:\n{feedback}\nFix it."
        return human

    @classmethod
    def _candidate(cls, response, current_name: str | None, emit) -> dict:
        candidate = cls._validate(cls._parse(response.content), current_name)
        verb = "Updated" if current_name else "Drafted"
        emit("Creator", f"{verb} ecosystem '{candidate['name']}' with "
                        f"{len(candidate.get('resources', []))} resource(s).")
        return candidate

    @staticmethod
    def _parse(content) -> dict:
        text = content if isinstance(content, str) else str(content)
        text = text.strip()
        fenced = re.search(r"```(?:json)?\s*(.*?)```", text, re.S)
        if fenced:
            text = fenced.group(1).strip()
        start = text.find("{")
        end = text.rfind("}")
        if start < 0 or end < start:
            raise ValueError("ecosystem creator did not return JSON")
        return json.loads(text[start:end + 1])

    @staticmethod
    def _validate(candidate: dict, fallback_name: str | None = None) -> dict:
        if not isinstance(candidate, dict):
            raise ValueError("ecosystem creator output must be an object")
        name = str(candidate.get("name") or "").strip()
        if fallback_name and not re.match(r"^[A-Za-z0-9][A-Za-z0-9_-]*$", name):
            name = fallback_name
        if not re.match(r"^[A-Za-z0-9][A-Za-z0-9_-]*$", name):
            raise ValueError("ecosystem name is invalid")
        if name == "radar-project":
            raise ValueError("radar-project is reserved")
        content = candidate.get("content")
        if not isinstance(content, dict):
            raise ValueError("ecosystem content must be a JSON object")
        content["name"] = name
        resources = candidate.get("resources") or []
        if not isinstance(resources, list):
            raise ValueError("resources must be an array")
        for resource in resources:
            if not isinstance(resource, dict) or not resource.get("path"):
                raise ValueError("every resource needs a path")
        tests = candidate.get("tests") or []
        if not isinstance(tests, list):
            raise ValueError("tests must be an array")
        for test in tests:
            if not isinstance(test, dict) or not test.get("url"):
                raise ValueError("every test needs a url")
            host = urlparse(str(test["url"])).hostname or ""
            if host and "." not in host and host != "localhost":
                raise ValueError(
                    "tests must use a host-reachable URL, not a ground unit name: " + host)
        return {
            "name": name,
            "content": content,
            "resources": resources,
            "tests": tests,
        }
