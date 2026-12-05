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

"""radar config"""

from radar_cli import config


def show(_args):
    print(f"workspace:        {config.WORKSPACE}")
    print(f"tests-url:        {config.TESTS_URL}")
    print(f"ecosystem-url:    {config.ECOSYSTEM_URL}")
    print(f"orchestrator:     {config.ORCHESTRATOR_URL}")
    print(f"core-url:         {config.CORE_URL}")
    print(f"projects-dir:     {config.PROJECTS_DIR}")
    print(f"attached-dir:     {config.ATTACHED_DIR}")
    print(f"compose-dir:      {config.COMPOSE_DIR}")
    print(f"compose-override: {config.COMPOSE_OVERRIDE}")
