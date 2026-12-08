/*
 * Copyright 2026 Rikard Berg <rikardbergemail@gmail.com>
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

import java.nio.file.Files
import java.nio.file.Path
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream

plugins {
    java
    id("org.springframework.boot") version "3.5.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.ecosystems"
version = "0.0.1-SNAPSHOT"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories { mavenCentral() }

val unitRuntime by configurations.creating {
    isCanBeConsumed = false
    isCanBeResolved = true
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("org.yaml:snakeyaml")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")
    annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")

    // Unit extension runtime: no Spring. These are unpacked into every unit jar.
    unitRuntime("com.fasterxml.jackson.core:jackson-databind:2.19.0")
    unitRuntime("org.yaml:snakeyaml:2.4")
}

tasks.test { enabled = false }

tasks.withType<org.gradle.api.tasks.compile.JavaCompile> {
    options.compilerArgs.add("-parameters")
}

tasks.jar {
    enabled = true
}

// Package every ecosystem unit into a self-contained extension jar for radar-hub.
data class UnitExtension(
    val name: String,
    val type: String,
    val version: String,
    val javaPackage: String,
    val resourceDirectory: String,
    val serviceClass: String,
)

val unitExtensions = listOf(
    UnitExtension("chromium-browser", "chromium-browser", "1.0.0",
        "com.ecosystems.units.unit.chromiumbrowser.version_1_0_0",
        "chromium-browser", "com.ecosystems.units.unit.chromiumbrowser.version_1_0_0.service.ChromiumBrowserUnitService"),
    UnitExtension("docker-service", "docker-service", "1.0.0",
        "com.ecosystems.units.unit.dockerservice.version_1_0_0",
        "docker-service", "com.ecosystems.units.unit.dockerservice.version_1_0_0.service.DockerServiceUnitService"),
    UnitExtension("graphql-server", "graphql-server", "1.0.0",
        "com.ecosystems.units.unit.graphqlserver.version_1_0_0",
        "graphql-server", "com.ecosystems.units.unit.graphqlserver.version_1_0_0.service.GraphqlServerUnitService"),
    UnitExtension("http-rest-server", "http-rest-server", "1.0.0",
        "com.ecosystems.units.unit.httprestserver.version_1_0_0",
        "http-rest-server", "com.ecosystems.units.unit.httprestserver.version_1_0_0.service.HttpRestServerUnitService"),
    UnitExtension("kafka", "kafka", "3.9.0",
        "com.ecosystems.units.unit.kafka.version_3_9_0",
        "kafka", "com.ecosystems.units.unit.kafka.version_3_9_0.service.KafkaUnitService"),
    UnitExtension("mongodb", "mongodb", "7",
        "com.ecosystems.units.unit.mongodb.version_7",
        "mongodb", "com.ecosystems.units.unit.mongodb.version_7.service.MongoUnitService"),
    UnitExtension("postgresql-database", "postgresql-database", "17",
        "com.ecosystems.units.unit.postgresqldatabase.version_17",
        "postgresql-database", "com.ecosystems.units.unit.postgresqldatabase.version_17.service.PostgresUnitService"),
    UnitExtension("redis", "redis", "7",
        "com.ecosystems.units.unit.redis.version_7",
        "redis", "com.ecosystems.units.unit.redis.version_7.service.RedisUnitService"),
    UnitExtension("runtime-graphql-federation-router", "runtime-graphql-federation-router", "1.30.1",
        "com.ecosystems.units.unit.router.version_1_30_1",
        "runtime-graphql-federation-router", "com.ecosystems.units.unit.router.version_1_30_1.service.RouterUnitService"),
)

val packageUnitExtensions by tasks.registering {
    group = "distribution"
    description = "Package ecosystem units as radar-hub extension jars and write the unit catalog."
    dependsOn(tasks.named("classes"))

    doLast {
        val classes = layout.buildDirectory.dir("classes/java/main").get().asFile.toPath()
        val resources = layout.buildDirectory.dir("resources/main").get().asFile.toPath()
        val output = rootProject.file("radar-hub/extensions/units/docker")
        output.mkdirs()
        val catalogEntries = mutableListOf<String>()

        fun versionSuffix(version: String) = "v_" + version.replace('.', '_')

        unitExtensions.forEach { unit ->
            val jar = output.resolve("${unit.name}-docker-${versionSuffix(unit.version)}.jar")
            JarOutputStream(Files.newOutputStream(jar.toPath())).use { stream ->
                val added = mutableSetOf<String>()
                fun addBytes(entryName: String, bytes: ByteArray) {
                    val normalized = entryName.replace('\\', '/')
                    if (normalized.startsWith("META-INF/") || normalized == "module-info.class"
                            || normalized.endsWith("/module-info.class") || !added.add(normalized)) return
                    val entry = JarEntry(normalized)
                    entry.time = 0
                    stream.putNextEntry(entry)
                    stream.write(bytes)
                    stream.closeEntry()
                }
                fun add(path: Path, entryName: String) {
                    addBytes(entryName, Files.readAllBytes(path))
                }

                // Runtime libraries required by unit classes, without Spring.
                unitRuntime.resolve().forEach { dependency ->
                    JarFile(dependency).use { library ->
                        library.entries().asSequence()
                            .filter { !it.isDirectory && !it.name.startsWith("META-INF/") }
                            .forEach { entry -> addBytes(entry.name, library.getInputStream(entry).readAllBytes()) }
                    }
                }

                val classRoot = classes.resolve(unit.javaPackage.replace('.', '/'))
                if (!Files.isDirectory(classRoot)) {
                    throw GradleException("unit classes not found: $classRoot")
                }
                Files.walk(classRoot).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { path ->
                        add(path, classes.relativize(path).toString())
                    }
                }

                val resourceRoot = resources.resolve("ecosystems/units/${unit.resourceDirectory}/version_${unit.version.replace('.', '_')}")
                if (!Files.isDirectory(resourceRoot)) {
                    throw GradleException("unit resources not found: $resourceRoot")
                }
                Files.walk(resourceRoot).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { path ->
                        add(path, "ecosystems/units/${unit.resourceDirectory}/version_${unit.version.replace('.', '_')}/" + resourceRoot.relativize(path))
                    }
                }

                val metadata = """{"groundType":"docker","name":"${unit.name}","type":"${unit.type}","version":"${unit.version}","service":"${unit.serviceClass}"}"""
                val entry = JarEntry("META-INF/unit.json")
                entry.time = 0
                stream.putNextEntry(entry)
                stream.write(metadata.toByteArray(Charsets.UTF_8))
                stream.closeEntry()
            }
            catalogEntries += """    {"groundType":"docker","name":"${unit.name}","type":"${unit.type}","version":"${unit.version}","file":"docker/${jar.name}","service":"${unit.serviceClass}"}"""
        }

        val catalog = """{
  "units": [
${catalogEntries.joinToString(",\n")}
  ]
}
"""
        rootProject.file("radar-hub/extensions/units/catalog.json").writeText(catalog)
        println("Packaged ${unitExtensions.size} ecosystem unit extensions into radar-hub/extensions/units/docker")
    }
}
