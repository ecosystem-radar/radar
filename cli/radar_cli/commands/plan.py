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

"""radar plan ..."""

import urllib.parse

from radar_cli import config
from radar_cli.http import CLIENT, url
from radar_cli.output import table


def ls(_args):
    rows = []
    for plan in CLIENT.get(url(config.TESTS_URL, "/api/feature/plan/plans")):
        features = plan.get("features")
        rows.append([plan.get("displayName") or plan.get("name", ""), plan.get("planId", ""),
                     len(features) if isinstance(features, list) else 0])
    if not rows:
        print("No plans found.")
        return
    table(["PLAN", "PATH", "FEATURES"], rows)


def start(args):
    state = CLIENT.post(url(config.TESTS_URL, "/api/feature/plan/start?planId=" + urllib.parse.quote(args.plan)))
    print("Plan run started.")
    print(f"Run id:  {state.get('id', '')}")
    print(f"Plan:    {state.get('planId', '')}")
    print(f"Status:  {state.get('status', '')}")
    print(f"\nFollow it with: radar plan status {state.get('id', '')}")


def status(args):
    state = CLIENT.get(url(config.TESTS_URL, f"/api/feature/plan/runs/{urllib.parse.quote(args.run_id)}"))
    print(f"Plan:    {state.get('planId', '')}")
    print(f"Status:  {state.get('status', '')}")
    print(f"Progress: {state.get('completedFeatures', 0)}/{state.get('totalFeatures', 0)}")
    if state.get("currentFeatureId"):
        print(f"Current: {state.get('currentFeature')} @ {state.get('currentEcosystem', '')}")
    features = state.get("features") or []
    if features:
        print()
        table(["FEATURE", "ECOSYSTEM", "STATUS", "DURATION"],
              [[item.get("featureId", ""), item.get("ecosystemId", ""), item.get("status", ""),
                f"{item.get('durationMs', 0)} ms"] for item in features])
    if state.get("error"):
        print(f"\nError: {state['error']}")


def run(args):
    result = CLIENT.request(
        "POST", url(config.TESTS_URL, "/api/feature/plan/run?planId=" + urllib.parse.quote(args.plan)), timeout=3600)
    print(f"Plan:    {result.get('name', args.plan)}")
    print(f"Status:  {result.get('status', '')} ({result.get('durationMs', 0)} ms)")
    features = result.get("features") or []
    if features:
        print()
        table(["FEATURE", "ECOSYSTEM", "STATUS", "DURATION"],
              [[item.get("featureId", ""), item.get("ecosystemId", ""), item.get("status", ""),
                f"{item.get('durationMs', 0)} ms"] for item in features])
