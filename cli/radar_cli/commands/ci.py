# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar ci ..."""

import os
import subprocess
import time
import urllib.parse

from radar_cli import config, context
from radar_cli.commands import plan as plan_command
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url
from radar_cli.variables import parse as parse_variables


def _git(*arguments):
    try:
        return subprocess.check_output(["git", *arguments], stderr=subprocess.DEVNULL, text=True).strip()
    except (OSError, subprocess.CalledProcessError):
        return ""


def _commit(args):
    return (getattr(args, "commit", None) or os.getenv("CI_COMMIT_SHA") or _git("rev-parse", "HEAD")).strip()


def _branch(args):
    return (getattr(args, "branch", None) or os.getenv("CI_COMMIT_REF_NAME") or _git("rev-parse", "--abbrev-ref", "HEAD")).strip()


def _merge_request(args):
    explicit = getattr(args, "merge_request", None)
    if explicit:
        return explicit
    iid = os.getenv("CI_MERGE_REQUEST_IID")
    project_path = os.getenv("CI_PROJECT_PATH")
    if iid and project_path:
        return f"/{project_path.strip('/')}/-/merge_requests/{iid}"
    return None


def run(args):
    _project, plan_id = context.resolve_entity(
        args.plan, getattr(args, "project", None), getattr(args, "project_config", None), "plan")
    commit = _commit(args)
    branch = _branch(args)
    if not commit:
        raise RadarError("commit is required; pass --commit or run inside GitLab CI")
    if not branch:
        raise RadarError("source branch is required; pass --branch or run inside GitLab CI")

    CLIENT.post(url(config.CORE_URL, "/api/ci/refresh-main-branches"), {"planId": plan_id})
    variables = parse_variables(getattr(args, "var", None))
    started = CLIENT.post(url(config.CORE_URL, "/api/ci/commit-branches"), {
        "planId": plan_id,
        "commitId": commit,
        "sourceBranch": branch,
        "mergeRequest": _merge_request(args),
        "variables": variables,
    })
    branch_id = (started.get("branch") or {}).get("id")
    run_id = (started.get("run") or {}).get("id")
    if not branch_id or not run_id:
        raise RadarError("CI run did not return a branch id and run id")
    print(f"Run id:  {run_id}")
    print(f"Branch:  {(started.get('branch') or {}).get('name', branch_id)}")

    deadline = time.monotonic() + config.ci_poll_timeout_seconds()
    history = started.get("run") or {}
    while time.monotonic() < deadline:
        history = CLIENT.get(url(config.TESTS_URL, f"/api/feature/plan/history/{urllib.parse.quote(str(run_id))}"))
        if history.get("status") not in ("QUEUED", "RUNNING", "STOPPING"):
            break
        time.sleep(2)
    else:
        raise RadarError(f"CI run {run_id} timed out after {config.ci_poll_timeout_seconds()} seconds")
    status = history.get("status", "unknown")
    plan_command.print_state(history)

    if status != "PASSED":
        raise RadarError(f"CI run {run_id} finished with {status}")
