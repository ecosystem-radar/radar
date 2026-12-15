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

"""FastAPI SSE server for live multi-agent ecosystem sessions."""

import asyncio
import json
import os
import uuid
from datetime import datetime, timezone

import uvicorn
from fastapi import FastAPI, HTTPException
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import StreamingResponse

from factory.ecosystem.graph import run_graph


class LiveSession:

    def __init__(self, request: str, project_id: str, ecosystem: str,
                 provider: dict, thread_id: str = ""):
        self.id = str(uuid.uuid4())
        self.request = request
        self.project_id = project_id
        self.ecosystem = ecosystem
        self.provider = provider
        # The chat session id; the graph checkpoint is saved under it so a
        # returned conversation continues the same thread.
        self.thread_id = thread_id or self.id
        self.events = []
        self.queues = set()
        self.closed = False

    def publish(self, event: dict) -> None:
        event = {**event, "at": datetime.now(timezone.utc).isoformat()}
        self.events.append(event)
        for subscriber in list(self.queues):
            subscriber.put_nowait(event)

    def subscribe(self):
        subscriber = asyncio.Queue()
        self.queues.add(subscriber)
        if self.closed:
            subscriber.put_nowait(None)
        return list(self.events), subscriber

    def unsubscribe(self, subscriber) -> None:
        self.queues.discard(subscriber)

    def close(self) -> None:
        self.closed = True
        for subscriber in list(self.queues):
            subscriber.put_nowait(None)

    async def run(self) -> None:
        try:
            report = await run_graph(
                self.request, self.project_id, self.ecosystem,
                self.provider, self.thread_id, self.publish)
            self.publish({
                "type": "done",
                "agent": "Engineer",
                "message": "Ecosystem is ready.",
                "report": report,
            })
        except Exception as error:
            self.publish({
                "type": "error",
                "agent": "Engineer",
                "message": str(error),
            })
        finally:
            self.close()


SESSIONS = {}
app = FastAPI(title="radar-agent-server")
app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_methods=["*"],
    allow_headers=["*"],
)


@app.get("/health")
async def health() -> dict:
    return {"status": "UP"}


@app.post("/sessions")
async def create_session(body: dict) -> dict:
    request = str(body.get("request") or "").strip()
    project_id = str(body.get("projectId") or "00000000-0000-0000-0000-000000000001").strip()
    ecosystem = str(body.get("ecosystem") or "").strip()
    provider = body.get("provider")
    thread_id = str(body.get("threadId") or "").strip()
    if not request:
        raise HTTPException(status_code=400, detail="'request' must not be empty")
    if not isinstance(provider, dict) or not provider.get("api_key"):
        raise HTTPException(status_code=409, detail="Provider settings are not configured")
    if not provider.get("base_url"):
        raise HTTPException(status_code=409, detail="Provider URL is not configured")
    if not provider.get("model"):
        raise HTTPException(status_code=409, detail="Provider model is not configured")
    session = LiveSession(request, project_id, ecosystem, provider, thread_id)
    SESSIONS[session.id] = session
    asyncio.create_task(session.run(), name=f"ecosystem-{session.id}")
    return {"sessionId": session.id}


@app.get("/sessions/{session_id}/events")
async def events(session_id: str):
    session = SESSIONS.get(session_id)
    if session is None:
        raise HTTPException(status_code=404, detail="session not found")
    snapshot, subscriber = session.subscribe()

    async def stream():
        try:
            for event in snapshot:
                yield f"data: {json.dumps(event, ensure_ascii=False)}\n\n"
            while True:
                try:
                    event = await asyncio.wait_for(subscriber.get(), timeout=15)
                except asyncio.TimeoutError:
                    yield ": keep-alive\n\n"
                    continue
                if event is None:
                    break
                yield f"data: {json.dumps(event, ensure_ascii=False)}\n\n"
        finally:
            session.unsubscribe(subscriber)

    return StreamingResponse(
        stream(),
        media_type="text/event-stream",
        headers={
            "Cache-Control": "no-cache",
            "X-Accel-Buffering": "no",
        },
    )


if __name__ == "__main__":
    port = int(os.getenv("AGENT_SERVER_PORT", "8096"))
    uvicorn.run(app, host="0.0.0.0", port=port, log_level="info")
