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

"""LLM ecosystem verifier."""

import json
import re
from pathlib import Path

from langchain_core.messages import HumanMessage, SystemMessage

PROMPT_PATH = Path(__file__).with_name("prompt.md")


class EcosystemVerifier:

    def __init__(self, llm):
        self.llm = llm
        self.system_prompt = PROMPT_PATH.read_text(encoding="utf-8")

    async def averify(self, request: str, candidate: dict,
                      current: dict | None = None, emit=None) -> dict:
        emit = emit or (lambda *_: None)
        emit("Verifier", f"Verifying ecosystem '{candidate.get('name', 'unknown')}'.")
        response = await self.llm.ainvoke([
            SystemMessage(content=self.system_prompt),
            HumanMessage(content=self._human(request, candidate, current)),
        ])
        verdict = self._parse(response.content)
        approved = verdict.get("approved")
        if not isinstance(approved, bool):
            raise ValueError("verifier did not return a boolean approved field")
        try:
            score = float(verdict.get("score", 0))
        except (TypeError, ValueError):
            score = 0.0
        feedback = str(verdict.get("feedback") or "")
        emit("Verifier", ("Approved" if approved else "Rejected")
             + f" with score {score:.2f}. {feedback}")
        return {"approved": approved, "score": score, "feedback": feedback}

    @staticmethod
    def _human(request: str, candidate: dict, current: dict | None) -> str:
        human = (
            f"User request:\n{request}\n\n"
            f"Proposed ecosystem:\n{json.dumps(candidate, ensure_ascii=False, indent=2)}"
        )
        if current:
            human += (
                "\n\nThis is an edit of an existing ecosystem. Units and resources carried "
                "over unchanged from the current definition are expected; do not reject them "
                "as unrelated."
            )
        return human

    @staticmethod
    def _parse(content) -> dict:
        text = content if isinstance(content, str) else str(content)
        fenced = re.search(r"```(?:json)?\s*(.*?)```", text.strip(), re.S)
        if fenced:
            text = fenced.group(1).strip()
        start = text.find("{")
        end = text.rfind("}")
        if start < 0 or end < start:
            raise ValueError("verifier did not return JSON")
        return json.loads(text[start:end + 1])
