# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar plan ..."""

from radar_cli import config, context
from radar_cli.http import CLIENT, url
from radar_cli.output import table


def ls(args):
    project = context.resolve_project(getattr(args, "project", None), getattr(args, "email", None))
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
        args.plan, getattr(args, "project", None), getattr(args, "email", None), "plan")
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/plan/start?" + context.query({
        "planId": plan_id, "branchId": branch}))
    state = CLIENT.post(target)
    print("Plan run started.")
    print(f"Run id:  {state.get('id', '')}")
    print(f"Plan:    {state.get('planId', '')}")
    print(f"Branch:  {state.get('branchId', '')}")
    print(f"Status:  {state.get('status', '')}")
    print(f"\nFollow it with: radar plan status {state.get('id', '')}")


def status(args):
    state = CLIENT.get(url(config.TESTS_URL, f"/api/feature/plan/runs/{args.run_id}"))
    print(f"Plan:    {state.get('planId', '')}")
    print(f"Branch:  {state.get('branchId', '')}")
    print(f"Status:  {state.get('status', '')}")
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


def run(args):
    project, plan_id = context.resolve_entity(
        args.plan, getattr(args, "project", None), getattr(args, "email", None), "plan")
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.TESTS_URL, "/api/feature/plan/run?" + context.query({
        "planId": plan_id, "branchId": branch}))
    result = CLIENT.request("POST", target, timeout=3600)
    print(f"Plan:    {result.get('name', args.plan)}")
    print(f"Branch:  {branch}")
    print(f"Status:  {result.get('status', '')} ({result.get('durationMs', 0)} ms)")
    features = result.get("features") or []
    if features:
        print()
        table(["FEATURE", "ECOSYSTEM", "STATUS", "DURATION"],
              [[item.get("featureId", ""), item.get("ecosystemId", ""), item.get("status", ""),
                f"{item.get('durationMs', 0)} ms"] for item in features])
