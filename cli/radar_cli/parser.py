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
from radar_cli.commands import branch, ci, ecosystem, feature, install, plan, project, runner, step
from radar_cli.version import __version__


def add_variables(command):
    command.add_argument("--var", action="append", default=[], metavar="NAME=VALUE",
                        help="run variable (repeatable)")


def add_context(command, branch=True, email=True):
    command.add_argument("--project", help="project id or name (default RADAR_PROJECT_ID)")
    if branch:
        command.add_argument("--branch", help="branch name or id (default main)")
    if email:
        command.add_argument("--email", help="account email when resolving a project by name")


def build_parser():
    parser = argparse.ArgumentParser(prog="radar", description="radar control-room CLI")
    parser.add_argument("--version", action="version", version=f"%(prog)s {__version__}")
    groups = parser.add_subparsers(dest="group", required=True)

    ecosystems = groups.add_parser("ecosystem", help="ecosystems and their grounds")
    ecosystem_commands = ecosystems.add_subparsers(dest="command", required=True)
    eco_ls = ecosystem_commands.add_parser("ls", help="list ecosystems")
    add_context(eco_ls)
    eco_ls.set_defaults(func=ecosystem.ls)

    gitlab_init = groups.add_parser("gitlab-init", help="create radar-config.yaml and a GitLab starter project")
    gitlab_init.add_argument("path", nargs="?", default=".")
    gitlab_init.add_argument("--name")
    gitlab_init.add_argument("--email")
    gitlab_init.add_argument("--branch")
    gitlab_init.set_defaults(func=project.gitlab_init)

    runner_parser = groups.add_parser("runner", help="runner management")
    runner_commands = runner_parser.add_subparsers(dest="command", required=True)
    autostart = runner_commands.add_parser("autostart", help="manage macOS login autostart")
    autostart.add_argument("action", nargs="?", choices=("enable", "disable", "status"), default="status")
    autostart.add_argument("--dir", help="installation root, default ~/radar")
    autostart.set_defaults(func=runner.autostart)

    projects = groups.add_parser("project", help="projects")
    project_commands = projects.add_subparsers(dest="command", required=True)
    ls = project_commands.add_parser("ls", help="list projects")
    ls.add_argument("--email")
    ls.set_defaults(func=project.ls)
    features = groups.add_parser("feature", help="feature files")
    feature_commands = features.add_subparsers(dest="command", required=True)
    feature_ls = feature_commands.add_parser("ls", help="list features")
    add_context(feature_ls)
    feature_ls.set_defaults(func=feature.ls)
    run = feature_commands.add_parser("run", help="run one feature")
    run.add_argument("feature")
    run.add_argument("--ecosystem", help="ecosystem name or id; defaults to the plan's ecosystem")
    add_variables(run)
    add_context(run)
    run.set_defaults(func=feature.run)

    steps = groups.add_parser("step", help="scan steps")
    step_commands = steps.add_subparsers(dest="command", required=True)
    step_commands.add_parser("ls", help="list scan steps").set_defaults(func=step.ls)

    plans = groups.add_parser("plan", help="feature plans")
    plan_commands = plans.add_subparsers(dest="command", required=True)
    plan_ls = plan_commands.add_parser("ls", help="list plans")
    add_context(plan_ls)
    plan_ls.set_defaults(func=plan.ls)
    start = plan_commands.add_parser("start", help="start a plan asynchronously")
    start.add_argument("plan")
    add_variables(start)
    add_context(start)
    start.set_defaults(func=plan.start)
    status = plan_commands.add_parser("status", help="plan run progress")
    status.add_argument("run_id")
    status.set_defaults(func=plan.status)
    run = plan_commands.add_parser("run", help="run a plan synchronously")
    run.add_argument("plan")
    add_variables(run)
    add_context(run)
    run.set_defaults(func=plan.run)

    branches = groups.add_parser("branch", help="project branches")
    branch_commands = branches.add_subparsers(dest="command", required=True)
    branch_ls = branch_commands.add_parser("ls", help="list branches")
    add_context(branch_ls, branch=False)
    branch_ls.set_defaults(func=branch.ls)
    branch_create = branch_commands.add_parser("create", help="create a local branch")
    branch_create.add_argument("name")
    add_context(branch_create, branch=False)
    branch_create.set_defaults(func=branch.create)
    branch_delete = branch_commands.add_parser("delete", help="delete a branch")
    branch_delete.add_argument("name")
    add_context(branch_delete, branch=False)
    branch_delete.set_defaults(func=branch.delete)
    branch_merge = branch_commands.add_parser("merge", help="merge a local branch into a main branch")
    branch_merge.add_argument("name")
    branch_merge.add_argument("--target", help="main branch to merge into (default: project main)")
    add_context(branch_merge, branch=False)
    branch_merge.set_defaults(func=branch.merge)

    ci_parser = groups.add_parser("ci", help="CI commit-branch runs")
    ci_commands = ci_parser.add_subparsers(dest="command", required=True)
    ci_run = ci_commands.add_parser("run", help="refresh mains, run a plan on a commit branch and clean up")
    ci_run.add_argument("plan")
    ci_run.add_argument("--commit", help="commit SHA (default CI_COMMIT_SHA or git HEAD)")
    ci_run.add_argument("--merge-request", help="relative GitLab merge request path")
    add_variables(ci_run)
    add_context(ci_run)
    ci_run.set_defaults(func=ci.run)

    settings = groups.add_parser("config", help="show endpoints and folders")
    settings.set_defaults(func=config_command.show)

    install_parser = groups.add_parser("install", help="detect platform and install runner/central")
    install_parser.add_argument("components", nargs="*", choices=("runner", "central", "all"))
    install_parser.add_argument("--version", help="release version, default: this CLI version")
    install_parser.add_argument("--dir", help="installation root for central and macOS runner")
    install_parser.add_argument("--dry-run", action="store_true", help="show actions without changing the system")
    install_parser.add_argument("--check", action="store_true", help="show detected platform only")
    install_parser.add_argument("--force", action="store_true", help="replace a non-empty installation directory")
    install_parser.set_defaults(func=install.run)
    return parser
