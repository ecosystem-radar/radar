# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar ecosystem ..."""

from radar_cli import context
from radar_cli import config
from radar_cli.http import CLIENT, url
from radar_cli.output import table


def ecosystems(args):
    project = context.resolve_project(getattr(args, "project", None), getattr(args, "project_config", None))
    branch = context.resolve_branch(project, getattr(args, "branch", None))
    target = url(config.ECOSYSTEM_URL, "/api/ecosystems?" + context.query({"branchId": branch}))
    return CLIENT.get(target)


def ls(args):
    rows = []
    for ecosystem in sorted(ecosystems(args), key=lambda item: (item.get("ecosystemId", ""), item.get("name", ""))):
        name = ecosystem.get("name", "")
        tags = ecosystem.get("tags") or {}
        units = sum(tags.values()) if isinstance(tags, dict) else 0
        rows.append([name, ecosystem.get("ecosystemId", ""), units])
    if not rows:
        print("No ecosystems found.")
        return
    table(["ECOSYSTEM", "ID", "UNITS"], rows)
