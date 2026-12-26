# Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
# Licensed under the Apache License, Version 2.0

"""Run variable parsing shared by CLI run commands."""

import re

from radar_cli.errors import RadarError

_VARIABLE_NAME = re.compile(r"^[A-Za-z_][A-Za-z0-9_]*$")


def parse(values):
    variables = {}
    for value in values or []:
        if "=" not in value:
            raise RadarError(f"variable must use NAME=VALUE syntax: {value}")
        name, content = value.split("=", 1)
        name = name.strip()
        if not _VARIABLE_NAME.match(name):
            raise RadarError(f"invalid variable name: {name}")
        variables[name] = content
    return variables
