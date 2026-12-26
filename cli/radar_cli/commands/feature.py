# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar feature ..."""

import time
import urllib.parse

from radar_cli import config, context
from radar_cli.errors import RadarError
from radar_cli.http import CLIENT, url
from radar_cli.output import table
from radar_cli.variables import parse as parse_variables


def ls(args):
    project = context.resolve_project(getattr(args, "project", None), getattr(args, "project_config", None))
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/catalog" + "?" + context.query({"branchId": branch}))
    rows = [[item.get("featureId", "")] for item in CLIENT.get(target)]
    if not rows:
        print("No features found.")
        return
    table(["FEATURE"], rows)


def run(args):
    project, feature_id = context.resolve_entity(
        args.feature, getattr(args, "project", None), getattr(args, "project_config", None), "feature")
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    ecosystem_id = getattr(args, "ecosystem", None)
    if ecosystem_id:
        ecosystem_id = context.ecosystem_id(ecosystem_id, project)
    else:
        plans = CLIENT.get(url(config.TESTS_URL, "/api/feature/plan/plans?" + context.query({"branchId": branch})))
        for plan in plans:
            for item in plan.get("features") or []:
                if item.get("featureId") == feature_id:
                    ecosystem_id = item.get("ecosystemId")
                    break
            if ecosystem_id:
                break
    if not ecosystem_id:
        raise RadarError(
            "feature is not referenced by a plan in this branch; pass --ecosystem <name-or-id>")
    started = CLIENT.post(url(config.TESTS_URL, "/api/feature/plan/start-feature?" + context.query({
        "featureId": feature_id, "ecosystemId": ecosystem_id, "branchId": branch})),
        parse_variables(getattr(args, "var", None)))
    run_id = started.get("id")
    if not run_id:
        raise RadarError("feature run did not return a run id")
    deadline = time.monotonic() + 1800
    state = started
    while time.monotonic() < deadline:
        history = CLIENT.get(url(config.TESTS_URL, f"/api/feature/plan/history/{urllib.parse.quote(str(run_id))}"))
        if history.get("status") not in ("QUEUED", "RUNNING", "STOPPING"):
            break
        time.sleep(2)
    else:
        raise RadarError(f"feature run {run_id} timed out")
    state = history.get("state") or {}
    item = next((value for value in (state.get("features") or []) if value.get("featureId") == feature_id),
                None)
    if item is None:
        item = next((value for value in (state.get("featureStatuses") or [])
                     if value.get("featureId") == feature_id), None)
    result = item.get("featureResult") if item else None
    print(f"Feature: {feature_id}")
    status = (result or {}).get("status") or (item or {}).get("status") or history.get("status", "unknown")
    duration = (result or {}).get("durationMs") or (item or {}).get("durationMs") or history.get("durationMs", 0)
    print(f"Status:  {status} ({duration} ms)")
    if (item or {}).get("error"):
        print(f"Error:   {item['error']}")
    scenarios = (result or {}).get("scenarios") or []
    if scenarios:
        print()
        table(["SCENARIO", "STATUS", "DURATION"],
              [[scenario.get("name", ""), scenario.get("status", ""),
                f"{scenario.get('durationMs', 0)} ms"] for scenario in scenarios])
