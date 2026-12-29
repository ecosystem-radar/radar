#!/bin/sh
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

set -eu

ROOT="${HUB_ROOT:-/extensions}"
BUILTIN="${HUB_BUILTIN_ROOT:-/builtin-extensions}"
STANDARD="$ROOT/builtin"
CUSTOM="$ROOT/custom"
MARKER="$ROOT/.radar-builtin-sha256"

hash_tree() {
    find "$1" -type f | sort | xargs sha256sum | sha256sum | cut -d' ' -f1
}

mkdir -p "$ROOT" "$CUSTOM"

BUILTIN_HASH="$(hash_tree "$BUILTIN")"
CURRENT_HASH=""
if [ -f "$MARKER" ]; then
    CURRENT_HASH="$(cat "$MARKER")"
fi

if [ ! -d "$STANDARD" ] || [ "$BUILTIN_HASH" != "$CURRENT_HASH" ]; then
    echo "extensions: syncing standard extensions from the image"
    rm -rf "$STANDARD"
    mkdir -p "$STANDARD"
    cp -a "$BUILTIN"/. "$STANDARD"/
    printf '%s\n' "$BUILTIN_HASH" > "$MARKER"
fi

# The first volume layout kept standard extensions at the volume root. They are
# image-owned, so remove those legacy directories; the custom layer is separate.
for legacy in units steps libraries runtimes; do
    rm -rf "$ROOT/$legacy"
done

exec python /app/server.py
