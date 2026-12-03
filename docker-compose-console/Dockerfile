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
COPY core-facade/build.gradle.kts core-facade/
COPY adapter-worker/build.gradle.kts adapter-worker/
COPY ecosystem/build.gradle.kts ecosystem/
COPY radar/build.gradle.kts radar/
COPY docker-compose-console/build.gradle.kts docker-compose-console/
RUN gradle --no-daemon :docker-compose-console:dependencies > /dev/null
COPY ecosystem/src ecosystem/src
COPY docker-compose-console/src docker-compose-console/src
RUN gradle --no-daemon :docker-compose-console:bootJar

FROM eclipse-temurin:21-jre-alpine
RUN apk add --no-cache docker-cli docker-cli-compose
WORKDIR /app
COPY --from=build /home/gradle/src/docker-compose-console/build/libs/*-SNAPSHOT.jar /app/app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
