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

"""MCP (Model Context Protocol) server for the radar factory.

An MCP client (Claude Desktop, an IDE agent, another agent runtime) calls these
tools directly. The LLM provider is taken from the first available row of the
`openapi_tokens` table (saved through the AI console settings), so a client
never passes a token and no provider environment variables are needed.

The server runs over streamable HTTP on 0.0.0.0:8097 at `/mcp` by default:

    python -m mcpserver.server

Use stdio when the client spawns the process itself:

    python -m mcpserver.server --stdio

Infrastructure comes from the environment: `POSTGRES_URL`, `ECOSYSTEM_API_URL`,
`ORCHESTRATOR_API_URL`, `RADAR_PROJECT_ID`.
"""

import argparse
import asyncio
import os
import uuid

import psycopg
from mcp.server.fastmcp import FastMCP
from psycopg.rows import dict_row

from factory.ecosystem.graph import run_graph
from factory.ecosystem.tools import EcosystemTools
from integrations.config import load_provider

PROJECT_ID = os.getenv("RADAR_PROJECT_ID", "00000000-0000-0000-0000-000000000001")
POSTGRES_URL = os.getenv(
    "POSTGRES_URL", "postgresql://radar:radar@localhost:5434/radar")
MCP_PORT = 8097

mcp = FastMCP("radar-factory", host="0.0.0.0", port=MCP_PORT)


def _provider() -> dict:
    """Take the first available provider row; no user or token input needed."""
    query = (
        "SELECT token, base_url, provider_type, model, temperature "
        "FROM openapi_tokens ORDER BY updated_at DESC LIMIT 1"
    )
    try:
        with psycopg.connect(POSTGRES_URL, row_factory=dict_row) as conn:
            with conn.cursor() as cur:
                cur.execute(query)
                row = cur.fetchone()
    except psycopg.errors.UndefinedTable as exc:
        raise RuntimeError(
            "No provider settings table; save the LLM token in the AI console first") from exc
    if row is None:
        raise RuntimeError(
            "No LLM provider configured; save the provider URL and token in Settings -> Tokens")
    return load_provider({
        "type": row["provider_type"],
        "base_url": row["base_url"],
        "api_key": row["token"],
        "model": row["model"],
        "temperature": row["temperature"],
    })


def _tools() -> EcosystemTools:
    return EcosystemTools(project_id=PROJECT_ID)


async def _run(request: str, ecosystem: str, thread_id: str) -> dict:
    events: list[dict] = []
    provider = await asyncio.to_thread(_provider)
    report = await run_graph(
        request, PROJECT_ID, ecosystem, provider,
        thread_id or str(uuid.uuid4()), events.append)
    report["events"] = events
    return report


@mcp.tool()
async def create_ecosystem(request: str, thread_id: str = "") -> dict:
    """Design, verify and deploy a new ecosystem from a natural-language request.

    Returns the engineer report: ecosystem name, source, ground status and checks.
    """
    return await _run(request, "", thread_id)


@mcp.tool()
async def edit_ecosystem(ecosystem: str, request: str, thread_id: str = "") -> dict:
    """Change an existing ecosystem (add/remove units, resources or tests) and redeploy it."""
    return await _run(request, ecosystem, thread_id)


@mcp.tool()
async def list_ecosystems() -> list[str]:
    """List the ecosystems of the active project."""
    tools = _tools()
    try:
        return await asyncio.to_thread(tools.list_ecosystems)
    finally:
        tools.close()


@mcp.tool()
async def read_ecosystem(ecosystem: str) -> str:
    """Return the stored JSON source of one ecosystem."""
    tools = _tools()
    try:
        source = await asyncio.to_thread(tools.read_ecosystem, ecosystem)
        return (source or {}).get("content", "")
    finally:
        tools.close()


@mcp.tool()
async def ground_status(ecosystem: str) -> dict:
    """Return the execution-orchestrator status of the ecosystem ground."""
    tools = _tools()
    try:
        return await asyncio.to_thread(tools.ground_status, ecosystem)
    finally:
        tools.close()


@mcp.tool()
async def start_ground(ecosystem: str) -> dict:
    """Create and start the ground, waiting until it reports UP."""
    tools = _tools()
    try:
        return await asyncio.to_thread(tools.launch_ecosystem, ecosystem)
    finally:
        tools.close()


@mcp.tool()
async def stop_ground(ecosystem: str) -> dict:
    """Stop the ecosystem ground."""
    tools = _tools()
    try:
        return await asyncio.to_thread(tools.stop_ground, ecosystem)
    finally:
        tools.close()


def main() -> None:
    parser = argparse.ArgumentParser(description="radar factory MCP server")
    parser.add_argument("--stdio", action="store_true",
                        help="serve over stdio instead of streamable HTTP")
    args = parser.parse_args()
    mcp.run(transport="stdio" if args.stdio else "streamable-http")


if __name__ == "__main__":
    main()
