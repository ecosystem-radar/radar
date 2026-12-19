#!/usr/bin/env bash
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

set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
cd "$ROOT"
# Generated extensions are not tracked; rebuild them from a clean output tree.
rm -rf radar-hub/extensions
./gradlew :ecosystem-core-units:packageUnitExtensions :radar-core-steps:buildStepCatalog :radar-core-steps:packageStepExtensions :radar-core-steps:packageLibraries :radar-core-steps:buildLibraryCatalog :radar-core-runtimes:buildRuntimeCatalog
