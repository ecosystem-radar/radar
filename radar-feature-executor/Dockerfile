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
COPY radar/build.gradle.kts radar/build.gradle.kts
COPY radar-core-steps/build.gradle.kts radar-core-steps/build.gradle.kts
COPY radar-feature-executor/build.gradle.kts radar-feature-executor/build.gradle.kts
COPY ecosystem/build.gradle.kts ecosystem/build.gradle.kts
COPY ecosystem-core-units/build.gradle.kts ecosystem-core-units/build.gradle.kts
COPY radar-central/build.gradle.kts radar-central/build.gradle.kts
COPY execution-orchestrator/build.gradle.kts execution-orchestrator/build.gradle.kts
COPY radar-runner/build.gradle.kts radar-runner/build.gradle.kts
RUN gradle --no-daemon :radar-feature-executor:dependencies > /dev/null
COPY radar-projects/src radar-projects/src
COPY radar/src radar/src
COPY radar-core-steps/src radar-core-steps/src
COPY radar-feature-executor/src radar-feature-executor/src
RUN gradle --no-daemon :radar-feature-executor:bootJar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
COPY --from=build /home/gradle/src/radar-feature-executor/build/libs/*-SNAPSHOT.jar /app/app.jar
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
