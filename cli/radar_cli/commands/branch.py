# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""radar branch ..."""

from radar_cli import config, context
from radar_cli.http import CLIENT, url
from radar_cli.output import table


def _project(args):
    return context.resolve_project(getattr(args, "project", None), getattr(args, "email", None))


def _branches(project_id):
    return CLIENT.get(url(config.CORE_URL, f"/api/projects/{project_id}/branches"))


def ls(args):
    project = _project(args)
    rows = [[item.get("id", ""), item.get("name", ""), "yes" if item.get("main") else ""]
            for item in _branches(project)]
    if not rows:
        print("No branches found.")
        return
    table(["ID", "BRANCH", "MAIN"], rows)


def create(args):
    project = _project(args)
    created = CLIENT.post(url(config.CORE_URL, f"/api/projects/{project}/branches"),
                          {"name": args.name.strip(), "main": bool(getattr(args, "main", False))})
    print(f"Branch created: {created.get('name', args.name)}")
    print(f"ID:             {created.get('id', '')}")


def delete(args):
    project = _project(args)
    branch = context.resolve_branch(project, args.name)
    CLIENT.delete(url(config.CORE_URL, f"/api/projects/{project}/branches/{branch}"))
    print(f"Branch deleted: {args.name}")


def merge(args):
    project = _project(args)
    branch = context.resolve_branch(project, args.name)
    target = getattr(args, "target", None)
    target_id = context.resolve_branch(project, target) if target else None
    query = f"?targetBranchId={target_id}" if target_id else ""
    result = CLIENT.post(url(config.CORE_URL, f"/api/projects/{project}/branches/{branch}/merge{query}"))
    print(f"Merged {args.name} into {result.get('name', 'main')}")
