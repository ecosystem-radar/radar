<!--
  Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>

  Licensed under the Apache License, Version 2.0 (the "License");
  you may not use this file except in compliance with the License.
  You may obtain a copy of the License at

      http://www.apache.org/licenses/LICENSE-2.0

  Unless required by applicable law or agreed to in writing, software
  distributed under the License is distributed on an "AS IS" BASIS,
  WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
  See the License for the specific language governing permissions and
  limitations under the License.
-->

# ai — AGENTS.md

FastAPI agent server for creating and editing ecosystems. It is the only AI
runtime in the stack: no Celery, no Redis, no Elasticsearch, no RAG.

## Runtime

- Docker image: `python:3.11-slim` (`radar_ai`); compose service
  `radar_agent_server`, internal port 8096, proxied by nginx as `/agent-api/`.
- Code is mounted at runtime; image rebuild is only needed for `requirements.txt`.
- No `config.toml`: the LLM provider comes with every request.

## Server

`agent_server.py` exposes:

```text
GET  /health
POST /sessions              {request, projectId, ecosystem, provider}
GET  /sessions/{id}/events  server-sent events (comments, done, error)
```

A session runs the LangGraph workflow in the background and streams custom node
events. Sessions live in memory (`SESSIONS`); the transcript and provider
settings live in radar-central.

`POST /sessions` also accepts `threadId` (the chat session id). The workflow is
compiled with a `PostgresSaver` checkpointer and that id is the LangGraph
`thread_id`, so the graph state is saved per conversation and a follow-up
message continues the same thread. `POSTGRES_URL` points at `radar_db`; the
checkpoint tables are created at runtime.

## Workflow

`factory/ecosystem/graph.py` — `EcosystemState` with nodes:

```text
context -> creator -> verifier --approved--> engineer -> END
                  ^      |
                  +------+  (retry, max 3)
```

- **context** loads the stored JSON of the ecosystem being edited (explicit
  `ecosystem` from the console, or a name mentioned in the request).
- **creator** drafts or edits the ecosystem JSON (`creator/prompt.md`).
- **verifier** checks it and returns `{approved, score, feedback}` (`verifier/prompt.md`).
- **engineer** writes the source and resources through the ecosystem REST API,
  creates and starts the ground, probes the URLs (`engineer/prompt.md`).

## Provider

radar-central stores the per-user provider in `openapi_tokens` and sends it as:

```json
{"type": "openai", "base_url": "...", "api_key": "...", "model": "...", "temperature": 0}
```

`integrations/config.py` only validates/normalizes it; `integrations/llm/openai_chat.py`
builds the `ChatOpenAI` model.

## Module layout

```text
agent_server.py
integrations/
  config.py              provider normalization
  llm/openai_chat.py     ChatOpenAI factory
  postgres/checkpoint.py PostgresSaver for the workflow thread
factory/ecosystem/
  graph.py               LangGraph workflow + context loading
  tools.py               ecosystem REST + execution orchestrator tools
  creator/               agent.py + prompt.md
  verifier/              agent.py + prompt.md
  engineer/              agent.py + prompt.md
mcpserver/
  server.py              MCP server exposing the factory as tools
Dockerfile               python:3.11-slim + requirements
requirements.txt         fastapi, uvicorn, httpx, langchain, langgraph, mcp, psycopg
```

## MCP server

`mcpserver/server.py` exposes the factory over the Model Context Protocol (stdio)
so an external agent can use it directly. Tools:

```text
create_ecosystem(request, thread_id="")
edit_ecosystem(ecosystem, request, thread_id="")
list_ecosystems()
read_ecosystem(ecosystem)
ground_status(ecosystem)
start_ground(ecosystem)
stop_ground(ecosystem)
```

The compose service `radar_mcp_server` runs it over streamable HTTP:

```text
http://localhost:8097/mcp
```

The LLM provider is taken from the first available `openapi_tokens` row (saved
in the AI console Settings → Tokens), so a client passes no token, no user and no
provider settings. When no row exists the tool raises `No LLM provider
configured; save the provider URL and token in Settings -> Tokens`. Only the
infrastructure URLs come from the environment: `POSTGRES_URL`,
`ECOSYSTEM_API_URL`, `ORCHESTRATOR_API_URL`, `RADAR_PROJECT_ID`.

For clients that spawn the process themselves, run it over stdio:

```bash
python -m mcpserver.server --stdio
```

## Build

```bash
docker build -t radar_ai:local ai
```

## Gotchas

- Image Python is 3.11 while `pyproject.toml` declares 3.12.
- No Python test suite; use the SSE stream and logs.
- `mcp` is pinned to 1.x: mcp 2.x pulls `starlette` 1.x, which conflicts with
  the FastAPI version used by the agent server.
- The ecosystem REST API and execution orchestrator URLs come from `ECOSYSTEM_API_URL`
  and `ORCHESTRATOR_API_URL`.
- The checkpointer is created lazily on the first run and cached per process;
  if `radar_db` is down the run fails.
