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

"""radar feature ..."""

import urllib.parse

from radar_cli import config
from radar_cli.http import CLIENT, url
from radar_cli.output import table


def ls(_args):
    rows = [[item.get("feature", "")] for item in CLIENT.get(url(config.TESTS_URL, "/api/feature/features"))]
    if not rows:
        print("No features found.")
        return
    table(["FEATURE"], rows)


def run(args):
    target = url(config.TESTS_URL, "/api/feature/run?feature=" + urllib.parse.quote(args.rfreature))
    result = CLIENT.request("POST", target, timeout=1800)
    print(f"Feature: {result.get('feature', args.rfreature)}")
    print(f"Status:  {result.get('status', 'unknown')} ({result.get('durationMs', 0)} ms)")
    scenarios = result.get("scenarios") or []
    if scenarios:
        print()
        table(["SCENARIO", "STATUS", "DURATION"],
              [[item.get("name", ""), item.get("status", ""), f"{item.get('durationMs', 0)} ms"]
               for item in scenarios])
