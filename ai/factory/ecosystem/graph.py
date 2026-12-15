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

"""LangGraph workflow for the live ecosystem engineering session."""

import asyncio
import json
import os
from typing import TypedDict

from langgraph.config import get_stream_writer
from langgraph.graph import END, START, StateGraph

from factory.ecosystem.creator import EcosystemCreator
from factory.ecosystem.engineer import EcosystemEngineer
from factory.ecosystem.verifier import EcosystemVerifier
from factory.ecosystem.tools import EcosystemTools
from integrations.config import load_provider
from integrations.llm.openai_chat import create_chat_model
from integrations.postgres.checkpoint import shared_checkpointer

POSTGRES_URL = os.getenv(
    "POSTGRES_URL", "postgresql://radar:radar@localhost:5434/radar")


class EcosystemState(TypedDict, total=False):
    request: str
    ecosystem: str
    current: dict
    candidate: dict
    verdict: dict
    feedback: str
    attempts: int
    report: dict
    error: str


def _emit(agent: str, message: str) -> None:
    writer = get_stream_writer()
    writer({"type": "comment", "agent": agent, "message": message})


def resolve_target(tools: EcosystemTools, request: str, ecosystem: str) -> tuple[str, dict | None]:
    """Pick the ecosystem to edit and load its stored definition."""
    name = (ecosystem or "").strip()
    if not name:
        lowered = request.lower()
        named = [item for item in tools.list_ecosystems() if item and item.lower() in lowered]
        name = max(named, key=len) if named else ""
    if not name:
        return "", None
    source = tools.read_ecosystem(name)
    if not source:
        return "", None
    try:
        content = json.loads(source.get("content") or "")
    except (TypeError, ValueError):
        return "", None
    return name, content if isinstance(content, dict) else None


def build_graph(project_id: str = "00000000-0000-0000-0000-000000000001",
                provider: dict | None = None,
                tools: EcosystemTools | None = None,
                checkpointer=None):
    provider = load_provider(provider)
    creator = EcosystemCreator(create_chat_model(provider))
    verifier = EcosystemVerifier(create_chat_model(provider))
    tools = tools or EcosystemTools(project_id=project_id)
    engineer = EcosystemEngineer(tools)

    async def context_node(state: EcosystemState) -> dict:
        name, content = await asyncio.to_thread(
            resolve_target, tools, state["request"], state.get("ecosystem") or "")
        if name and content is not None:
            _emit("Creator", f"Loading the current definition of '{name}' to apply the change.")
        return {"ecosystem": name, "current": content}

    async def creator_node(state: EcosystemState) -> dict:
        attempt = state.get("attempts", 0) + 1
        _emit("Creator", f"Starting design attempt {attempt}.")
        candidate = await creator.acreate(
            state["request"], state.get("feedback"),
            state.get("current"), state.get("ecosystem") or None, _emit)
        return {"candidate": candidate, "attempts": attempt}

    async def verifier_node(state: EcosystemState) -> dict:
        verdict = await verifier.averify(
            state["request"], state["candidate"], state.get("current"), _emit)
        return {"verdict": verdict, "feedback": verdict["feedback"]}

    async def engineer_node(state: EcosystemState) -> dict:
        report = await engineer.adeploy(state["candidate"], _emit)
        report["verifier"] = state["verdict"]
        return {"report": report}

    async def failed_node(state: EcosystemState) -> dict:
        return {"error": "ecosystem proposal was not approved after 3 attempts"}

    def route(state: EcosystemState) -> str:
        if state.get("verdict", {}).get("approved"):
            return "engineer"
        if state.get("attempts", 0) >= 3:
            return "failed"
        return "creator"

    graph = StateGraph(EcosystemState)
    graph.add_node("context", context_node)
    graph.add_node("creator", creator_node)
    graph.add_node("verifier", verifier_node)
    graph.add_node("engineer", engineer_node)
    graph.add_node("failed", failed_node)
    graph.add_edge(START, "context")
    graph.add_edge("context", "creator")
    graph.add_edge("creator", "verifier")
    graph.add_conditional_edges("verifier", route, {
        "engineer": "engineer",
        "creator": "creator",
        "failed": "failed",
    })
    graph.add_edge("engineer", END)
    graph.add_edge("failed", END)
    return graph.compile(checkpointer=checkpointer)


async def run_graph(request: str, project_id: str, ecosystem: str,
                    provider: dict, thread_id: str, on_event) -> dict:
    tools = EcosystemTools(project_id=project_id)
    try:
        checkpointer = await shared_checkpointer(POSTGRES_URL)
        compiled = build_graph(project_id, provider, tools, checkpointer)
        # Reset the per-run channels so a saved thread never leaks an old report,
        # verdict or failure into this run.
        state = {
            "request": request,
            "ecosystem": ecosystem or "",
            "attempts": 0,
            "candidate": None,
            "verdict": None,
            "feedback": None,
            "report": None,
            "error": None,
        }
        final = {}
        config = {
            "configurable": {"thread_id": thread_id},
            "recursion_limit": 20,
        }
        async for mode, chunk in compiled.astream(
                state, stream_mode=["custom", "values"], config=config):
            if mode == "custom" and isinstance(chunk, dict):
                on_event(chunk)
            elif mode == "values":
                final = chunk
        if final.get("error"):
            raise RuntimeError(final["error"])
        if not final.get("report"):
            raise RuntimeError("ecosystem workflow finished without a report")
        return final["report"]
    finally:
        tools.close()
