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

# Build from the repository root: radar-central now depends on :ecosystem.
FROM gradle:8.14-jdk21 AS build
USER root
WORKDIR /home/gradle/src
COPY settings.gradle.kts ./
COPY radar-projects/build.gradle.kts radar-projects/build.gradle.kts
COPY ecosystem/build.gradle.kts ecosystem/build.gradle.kts
COPY radar-central/build.gradle.kts radar-central/build.gradle.kts
COPY ecosystem-core-units/build.gradle.kts ecosystem-core-units/build.gradle.kts
COPY radar/build.gradle.kts radar/build.gradle.kts
COPY radar-core-steps/build.gradle.kts radar-core-steps/build.gradle.kts
COPY radar-runner/build.gradle.kts radar-runner/build.gradle.kts
# Maven Central occasionally rate-limits concurrent Gradle builds (HTTP 429).
# Retry dependency resolution with a short backoff before giving up.
RUN --mount=type=cache,target=/root/.gradle,sharing=locked set -eux; \
    (while sleep 20; do echo "Gradle dependencies are still resolving..."; done) & \
    heartbeat=$!; \
    trap 'kill $heartbeat 2>/dev/null || true' EXIT; \
    for attempt in 1 2 3 4; do \
        if gradle --no-daemon --console=plain :radar-central:dependencies > /tmp/gradle-deps.log 2>&1; then \
            break; \
        fi; \
        cat /tmp/gradle-deps.log; \
        if [ "$attempt" = "4" ]; then \
            exit 1; \
        fi; \
        sleep $((attempt * 30)); \
    done
COPY ecosystem/src ecosystem/src
COPY radar-projects/src radar-projects/src
COPY radar/src radar/src
COPY radar-core-steps/src radar-core-steps/src
COPY radar-central/src radar-central/src
COPY projects/00000000-0000-0000-0000-000000000004/00000000-0000-0000-0000-000000000014/radar projects/00000000-0000-0000-0000-000000000004/00000000-0000-0000-0000-000000000014/radar
RUN --mount=type=cache,target=/root/.gradle,sharing=locked set -eux; \
    for attempt in 1 2 3 4; do \
        if gradle --no-daemon --console=plain :radar-central:bootJar > /tmp/gradle-build.log 2>&1; then \
            break; \
        fi; \
        cat /tmp/gradle-build.log; \
        if [ "$attempt" = "4" ]; then \
            exit 1; \
        fi; \
        sleep $((attempt * 30)); \
    done

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache git
WORKDIR /app
COPY --from=build /home/gradle/src/radar-central/build/libs/*-SNAPSHOT.jar /app/app.jar
# Keep the built-in self-testing project available in the published image.
COPY projects/00000000-0000-0000-0000-000000000001 /projects/00000000-0000-0000-0000-000000000001
COPY projects/00000000-0000-0000-0000-000000000004 /projects/00000000-0000-0000-0000-000000000004
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
