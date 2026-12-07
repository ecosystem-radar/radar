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

# Build stage: compile the Spring Boot fat jar with Gradle.
# Uses the official Gradle image because the project has no wrapper jar checked in.
FROM gradle:8.14-jdk21 AS build

USER root
WORKDIR /home/gradle/src

# Build files first, so dependencies stay cached when only source code changes.
COPY build.gradle.kts settings.gradle.kts ./
RUN gradle --no-daemon dependencies > /dev/null

COPY src ./src
RUN gradle --no-daemon bootJar

# Runtime stage: JRE only, no build tooling.
FROM eclipse-temurin:21-jre-alpine

RUN apk add --no-cache git

WORKDIR /app

COPY --from=build /home/gradle/src/build/libs/*-SNAPSHOT.jar /app/app.jar

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
