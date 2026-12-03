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

"""radar step ..."""

from radar_cli import config
from radar_cli.http import CLIENT, url
from radar_cli.output import table, words


def ls(_args):
    rows = [[item.get("group", ""), item.get("name", ""), words(item.get("description", ""))]
            for item in CLIENT.get(url(config.TESTS_URL, "/api/scansteps/steps"))]
    if not rows:
        print("No scan steps found.")
        return
    table(["GROUP", "STEP", "DESCRIPTION"], rows)
