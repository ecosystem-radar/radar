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

FROM gradle:8.14-jdk21 AS build
USER root
WORKDIR /home/gradle/src
COPY settings.gradle.kts ./
COPY radar-projects/build.gradle.kts radar-projects/build.gradle.kts
COPY radar-central/build.gradle.kts radar-central/
COPY ecosystem/build.gradle.kts ecosystem/
COPY radar/build.gradle.kts radar/
COPY execution-orchestrator/build.gradle.kts execution-orchestrator/
COPY radar-runner/build.gradle.kts radar-runner/
# Maven Central occasionally rate-limits concurrent Gradle builds (HTTP 429).
# Retry dependency resolution with a short backoff before giving up.
RUN set -eux; \
    for attempt in 1 2 3 4; do \
        if gradle --no-daemon :execution-orchestrator:dependencies > /tmp/gradle-deps.log 2>&1; then \
            break; \
        fi; \
        cat /tmp/gradle-deps.log; \
        if [ "$attempt" = "4" ]; then \
            exit 1; \
        fi; \
        sleep $((attempt * 30)); \
    done
COPY execution-orchestrator/src execution-orchestrator/src
RUN set -eux; \
    for attempt in 1 2 3 4; do \
        if gradle --no-daemon :execution-orchestrator:bootJar > /tmp/gradle-build.log 2>&1; then \
            break; \
        fi; \
        cat /tmp/gradle-build.log; \
        if [ "$attempt" = "4" ]; then \
            exit 1; \
        fi; \
        sleep $((attempt * 30)); \
    done

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /home/gradle/src/execution-orchestrator/build/libs/*-SNAPSHOT.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
