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

"""Normalize the per-user LLM provider settings."""


def load_provider(provider: dict | None = None) -> dict:
    """Validate the provider (type, URL, token, model, temperature) sent by radar-central."""
    if not provider:
        raise ValueError("provider settings are required; set them in Settings -> Tokens")
    provider_type = (provider.get("type") or "openai").strip()
    if provider_type != "openai":
        raise ValueError(f"unsupported provider type: {provider_type!r}")
    settings = {
        "type": provider_type,
        "base_url": str(provider.get("base_url") or "").strip(),
        "api_key": str(provider.get("api_key") or "").strip(),
        "model": str(provider.get("model") or "").strip(),
        "temperature": float(provider.get("temperature") or 0),
    }
    for key in ("base_url", "api_key", "model"):
        if not settings[key]:
            raise ValueError(f"missing {key!r} in provider settings")
    return settings
