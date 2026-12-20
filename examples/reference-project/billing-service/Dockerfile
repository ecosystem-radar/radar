# Build the Spring Boot application with Maven, then copy only the runnable jar
# into a small Java runtime image. The same image is used by Radar's ground.
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace

# Resolve dependencies in a separate layer so source changes do not redownload them.
COPY pom.xml .
RUN mvn -q -DskipTests dependency:go-offline

COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
# Radar mounts the project's application.yaml into this directory at runtime.
RUN mkdir -p /app/config
COPY --from=build /workspace/target/*.jar app.jar

# The service talks to Kafka, PostgreSQL and notifications-service on the
# Docker network created by Radar. Its HTTP port is used for future REST calls.
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
