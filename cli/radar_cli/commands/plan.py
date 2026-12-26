# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar plan ..."""

import time

from radar_cli import config, context
from radar_cli.http import CLIENT, url
from radar_cli.output import table
from radar_cli.variables import parse as parse_variables


def ls(args):
    project = context.resolve_project(getattr(args, "project", None), getattr(args, "project_config", None))
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/plan/plans?" + context.query({"branchId": branch}))
    rows = []
    for plan in CLIENT.get(target):
        features = plan.get("features")
        rows.append([plan.get("displayName") or plan.get("name", ""), plan.get("planId", ""),
                     len(features) if isinstance(features, list) else 0])
    if not rows:
        print("No plans found.")
        return
    table(["PLAN", "PATH", "FEATURES"], rows)


def start(args):
    project, plan_id = context.resolve_entity(
        args.plan, getattr(args, "project", None), getattr(args, "project_config", None), "plan")
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/plan/start?" + context.query({
        "planId": plan_id, "branchId": branch}))
    state = CLIENT.post(target, parse_variables(getattr(args, "var", None)))
    print("Plan run started.")
    print(f"Run id:  {state.get('id', '')}")
    print(f"Plan:    {state.get('planId', '')}")
    print(f"Branch:  {state.get('branchId', '')}")
    print(f"Status:  {state.get('status', '')}")
    print(f"\nFollow it with: radar plan status {state.get('id', '')}")


def history(run_id):
    return CLIENT.get(url(config.TESTS_URL, f"/api/feature/plan/history/{run_id}"))


def print_state(history):
    state = history.get("state") or {}
    print(f"Plan:    {history.get('planId', '')}")
    print(f"Branch:  {history.get('branchId', '')}")
    print(f"Status:  {history.get('status', '')} ({history.get('durationMs') or 0} ms)")
    print(f"Progress: {state.get('completedFeatures', 0)}/{state.get('totalFeatures', 0)}")
    if state.get("currentFeatureId"):
        print(f"Current: {state.get('currentFeatureId')} @ {state.get('currentEcosystemId', '')}")
    features = state.get("features") or []
    if features:
        print()
        table(["FEATURE", "ECOSYSTEM", "STATUS", "DURATION"],
              [[item.get("featureId", ""), item.get("ecosystemId", ""), item.get("status", ""),
                f"{item.get('durationMs', 0)} ms"] for item in features])
    if state.get("error"):
        print(f"\nError: {state['error']}")


def status(args):
    print_state(history(args.run_id))


def run(args):
    project, plan_id = context.resolve_entity(
        args.plan, getattr(args, "project", None), getattr(args, "project_config", None), "plan")
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/plan/start?" + context.query({
        "planId": plan_id, "branchId": branch}))
    started = CLIENT.post(target, parse_variables(getattr(args, "var", None)))
    deadline = time.monotonic() + 3600
    while time.monotonic() < deadline:
        current = history(started["id"])
        if current.get("status") not in ("QUEUED", "RUNNING", "STOPPING"):
            print_state(current)
            return
        time.sleep(2)
    raise RuntimeError(f"plan run {started.get('id', '')} timed out")
