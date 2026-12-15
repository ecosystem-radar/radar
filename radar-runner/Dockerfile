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
RUN gradle --no-daemon :radar-runner:dependencies > /dev/null
COPY execution-orchestrator/src execution-orchestrator/src
COPY ecosystem/src ecosystem/src
COPY radar-projects/src radar-projects/src
COPY radar-runner/src radar-runner/src
RUN gradle --no-daemon :radar-runner:bootJar

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache docker-cli docker-cli-compose
WORKDIR /app
COPY --from=build /home/gradle/src/radar-runner/build/libs/*-SNAPSHOT.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
