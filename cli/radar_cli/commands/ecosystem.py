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

"""radar ecosystem ..."""

from radar_cli import config
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url
import urllib.parse
from radar_cli.output import table


def ecosystems():
    return CLIENT.get(url(config.ECOSYSTEM_URL, "/api/ecosystems"))


def ecosystem_id(value: str) -> str:
    if "/" in value:
        return value
    for item in ecosystems():
        if item.get("name") == value:
            return str(item.get("ecosystemId") or value)
    return value


def generated_grounds():
    try:
        return {item.get("name") for item in CLIENT.get(url(config.ECOSYSTEM_URL, "/api/grounds"))}
    except RadarError:
        return set()


def ls(_args):
    ground_names = generated_grounds()
    rows = []
    for ecosystem in sorted(ecosystems(), key=lambda item: (item.get("ecosystemId", ""), item.get("name", ""))):
        name = ecosystem.get("name", "")
        tags = ecosystem.get("tags") or {}
        units = sum(tags.values()) if isinstance(tags, dict) else 0
        state = "-"
        if name in ground_names:
            try:
                state = CLIENT.get(url(config.ORCHESTRATOR_URL, "/api/grounds/status?ecosystemId=" + urllib.parse.quote(ecosystem_id(name)))).get("overall") or "UNKNOWN"
            except RadarError:
                state = "UNKNOWN"
        rows.append([name, ecosystem.get("ecosystemId", ""), units, state])
    if not rows:
        print("No ecosystems found.")
        return
    table(["ECOSYSTEM", "ID", "UNITS", "GROUND"], rows)


def status(args):
    status_body = CLIENT.get(url(config.ORCHESTRATOR_URL, "/api/grounds/status?ecosystemId=" + urllib.parse.quote(ecosystem_id(args.name))))
    print(f"Ground:   {args.name}")
    for key in ("overall", "startedAt", "elapsed", "message"):
        value = status_body.get(key)
        if value:
            print(f"{key + ':':<10}{value}")
    components = status_body.get("components") or []
    if not components:
        print("\nNo components reported.")
        return
    print()
    table(["COMPONENT", "KIND", "HEALTH", "STATUS"],
          [[item.get("name", ""), item.get("kind", ""), item.get("health", ""), item.get("status", "")]
           for item in components])


def start(args):
    CLIENT.post(url(config.ECOSYSTEM_URL, f"/api/ecosystems/{args.name}/createGround"))
    started = CLIENT.post(url(config.ORCHESTRATOR_URL, "/api/grounds/start?async=true&ecosystemId=" + urllib.parse.quote(ecosystem_id(args.name))))
    print(f"Ground '{args.name}' start requested.")
    print(f"State: {started.get('overall', 'unknown')}")
    print(f"Follow it with: radar ecosystem status {args.name}")


def stop(args):
    stopped = CLIENT.post(url(config.ORCHESTRATOR_URL, "/api/grounds/stop?ecosystemId=" + urllib.parse.quote(ecosystem_id(args.name))))
    print(f"Ground '{args.name}' stop requested.")
    print(f"State: {stopped.get('overall', 'unknown')}")
