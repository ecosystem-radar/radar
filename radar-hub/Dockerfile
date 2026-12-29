# syntax=docker/dockerfile:1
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

# Build from the repository root: extension jars and catalogs are generated from
# source and baked into the final hub image; they are never committed.
FROM gradle:8.14-jdk21 AS build
USER root
WORKDIR /src
COPY settings.gradle.kts ./
COPY radar-projects/build.gradle.kts radar-projects/build.gradle.kts
COPY ecosystem/build.gradle.kts ecosystem/build.gradle.kts
COPY ecosystem-core-units/build.gradle.kts ecosystem-core-units/build.gradle.kts
COPY radar/build.gradle.kts radar/build.gradle.kts
COPY radar-core-steps/build.gradle.kts radar-core-steps/build.gradle.kts
COPY radar-core-runtimes/build.gradle.kts radar-core-runtimes/build.gradle.kts
COPY radar-projects/src radar-projects/src
COPY ecosystem/src ecosystem/src
COPY ecosystem-core-units/src ecosystem-core-units/src
COPY radar/src radar/src
COPY radar-core-steps/src radar-core-steps/src
COPY radar-core-runtimes radar-core-runtimes
# Maven Central occasionally rate-limits concurrent Gradle builds (HTTP 429).
RUN --mount=type=cache,target=/root/.gradle,sharing=locked set -eux; \
    for attempt in 1 2 3 4; do \
        if gradle --no-daemon --console=plain \
            :ecosystem-core-units:packageUnitExtensions \
            :radar-core-steps:buildStepCatalog \
            :radar-core-steps:packageStepExtensions \
            :radar-core-steps:packageLibraries \
            :radar-core-steps:buildLibraryCatalog \
            :radar-core-runtimes:buildRuntimeCatalog; then \
            break; \
        fi; \
        if [ "$attempt" = "4" ]; then \
            exit 1; \
        fi; \
        sleep $((attempt * 30)); \
    done

# One dependency-free service serves extension files and reads sources from jars.
FROM python:3.12-alpine
WORKDIR /app
COPY radar-hub/server.py /app/server.py
COPY radar-hub/entrypoint.sh /app/entrypoint.sh
RUN chmod +x /app/entrypoint.sh
COPY --from=build /src/radar-hub/extensions /builtin-extensions
ENV HUB_ROOT=/extensions \
    HUB_BUILTIN_ROOT=/builtin-extensions \
    HUB_PORT=80 \
    PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1
EXPOSE 80
ENTRYPOINT ["/app/entrypoint.sh"]
