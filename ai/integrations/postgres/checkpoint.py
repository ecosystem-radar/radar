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

"""Async LangGraph checkpointer for the ecosystem workflow."""

import asyncio

from langgraph.checkpoint.postgres.aio import AsyncPostgresSaver
from psycopg import AsyncConnection
from psycopg.rows import dict_row

CHECKPOINT_SETUP_LOCK = 724_202_611

_saver: AsyncPostgresSaver | None = None
_lock = asyncio.Lock()


async def create_checkpointer(postgres_url: str) -> AsyncPostgresSaver:
    conn = await AsyncConnection.connect(
        postgres_url,
        autocommit=True,
        prepare_threshold=0,
        row_factory=dict_row,
    )
    saver = AsyncPostgresSaver(conn)

    # Serialize schema setup across processes starting simultaneously.
    async with conn.cursor() as cur:
        await cur.execute("SELECT pg_advisory_lock(%s)", (CHECKPOINT_SETUP_LOCK,))
    try:
        await saver.setup()
    finally:
        async with conn.cursor() as cur:
            await cur.execute("SELECT pg_advisory_unlock(%s)", (CHECKPOINT_SETUP_LOCK,))
    return saver


async def shared_checkpointer(postgres_url: str) -> AsyncPostgresSaver:
    """One checkpointer (and one async connection) per process and URL."""
    global _saver
    if _saver is None:
        async with _lock:
            if _saver is None:
                _saver = await create_checkpointer(postgres_url)
    return _saver
