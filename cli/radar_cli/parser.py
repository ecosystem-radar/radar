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

"""argparse wiring for every command group."""

import argparse

from radar_cli.commands import config as config_command
from radar_cli.commands import ecosystem, feature, install, plan, project, step
from radar_cli.version import __version__


def build_parser():
    parser = argparse.ArgumentParser(prog="radar", description="radar control-room CLI")
    parser.add_argument("--version", action="version", version=f"%(prog)s {__version__}")
    groups = parser.add_subparsers(dest="group", required=True)

    ecosystems = groups.add_parser("ecosystem", help="ecosystems and their grounds")
    ecosystem_commands = ecosystems.add_subparsers(dest="command", required=True)
    ecosystem_commands.add_parser("ls", help="list ecosystems").set_defaults(func=ecosystem.ls)
    status = ecosystem_commands.add_parser("status", help="component status of a ground")
    status.add_argument("name")
    status.set_defaults(func=ecosystem.status)
    start = ecosystem_commands.add_parser("start", help="create and start a ground")
    start.add_argument("name")
    start.set_defaults(func=ecosystem.start)
    stop = ecosystem_commands.add_parser("stop", help="stop a ground")
    stop.add_argument("name")
    stop.set_defaults(func=ecosystem.stop)

    attach = groups.add_parser("attach", help="attach a project from radar-config.yaml")
    attach.add_argument("path", nargs="?", default=".")
    attach.add_argument("--email")
    attach.add_argument("--url")
    attach.add_argument("--token")
    attach.add_argument("--branch")
    attach.add_argument("--radar-path")
    attach.set_defaults(func=project.attach_from_config)

    gitlab_init = groups.add_parser("gitlab-init", help="create radar-config.yaml and a GitLab starter project")
    gitlab_init.add_argument("path", nargs="?", default=".")
    gitlab_init.add_argument("--name")
    gitlab_init.add_argument("--email")
    gitlab_init.add_argument("--branch")
    gitlab_init.add_argument("--radar-path")
    gitlab_init.set_defaults(func=project.gitlab_init)

    projects = groups.add_parser("project", help="local projects")
    project_commands = projects.add_subparsers(dest="command", required=True)
    ls = project_commands.add_parser("ls", help="list projects")
    ls.add_argument("--email")
    ls.set_defaults(func=project.ls)
    attach = project_commands.add_parser("attach", help="mount and attach a local project")
    attach.add_argument("path")
    attach.add_argument("--name")
    attach.add_argument("--email")
    attach.set_defaults(func=project.attach)
    detach = project_commands.add_parser("detach", help="detach a local project")
    detach.add_argument("name")
    detach.add_argument("--email")
    detach.set_defaults(func=project.detach)

    features = groups.add_parser("feature", help="feature files")
    feature_commands = features.add_subparsers(dest="command", required=True)
    feature_commands.add_parser("ls", help="list features").set_defaults(func=feature.ls)
    run = feature_commands.add_parser("run", help="run one feature")
    run.add_argument("feature")
    run.set_defaults(func=feature.run)

    steps = groups.add_parser("step", help="scan steps")
    step_commands = steps.add_subparsers(dest="command", required=True)
    step_commands.add_parser("ls", help="list scan steps").set_defaults(func=step.ls)

    plans = groups.add_parser("plan", help="feature plans")
    plan_commands = plans.add_subparsers(dest="command", required=True)
    plan_commands.add_parser("ls", help="list plans").set_defaults(func=plan.ls)
    start = plan_commands.add_parser("start", help="start a plan asynchronously")
    start.add_argument("plan")
    start.set_defaults(func=plan.start)
    status = plan_commands.add_parser("status", help="plan run progress")
    status.add_argument("run_id")
    status.set_defaults(func=plan.status)
    run = plan_commands.add_parser("run", help="run a plan synchronously")
    run.add_argument("plan")
    run.set_defaults(func=plan.run)

    settings = groups.add_parser("config", help="show endpoints and folders")
    settings.set_defaults(func=config_command.show)

    install_parser = groups.add_parser("install", help="detect platform and install runner/central")
    install_parser.add_argument("components", nargs="*", choices=("runner", "central", "all"))
    install_parser.add_argument("--version", help="release version, default: this CLI version")
    install_parser.add_argument("--dir", help="source directory for central/macOS runner")
    install_parser.add_argument("--dry-run", action="store_true", help="show actions without changing the system")
    install_parser.add_argument("--check", action="store_true", help="show detected platform only")
    install_parser.add_argument("--force", action="store_true", help="replace a non-empty source directory")
    install_parser.set_defaults(func=install.run)
    return parser
