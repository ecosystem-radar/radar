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

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.yaml:snakeyaml:2.4") }
}

plugins {
    java
    id("org.springframework.boot") version "3.5.0"
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.example"
version = "0.0.1-SNAPSHOT"

java {
    toolchain {
        languageVersion = JavaLanguageVersion.of(21)
    }
}

repositories {
    mavenCentral()
}

dependencies {
    implementation("org.springframework.boot:spring-boot-starter-web")
    compileOnly("org.projectlombok:lombok")
    annotationProcessor("org.projectlombok:lombok")
    implementation("org.mapstruct:mapstruct:1.6.3")
    annotationProcessor("org.mapstruct:mapstruct-processor:1.6.3")
    annotationProcessor("org.projectlombok:lombok-mapstruct-binding:0.2.0")
    implementation("org.postgresql:postgresql")
    implementation("org.apache.kafka:kafka-clients")
    implementation("org.yaml:snakeyaml")
    implementation("redis.clients:jedis")
    implementation("org.mongodb:mongodb-driver-sync:5.3.1")

}

tasks.withType<Test> {
}

// Build the step catalog consumed by radar-hub.
tasks.register("buildStepCatalog") {
    group = "distribution"
    description = "Write the radar-hub step catalog from scanstep definitions."
    doLast {
        val root = rootProject.file("radar/src/main/resources/scansteps").toPath()
        val yaml = org.yaml.snakeyaml.Yaml()
        val entries = mutableListOf<String>()
        Files.walk(root).use { paths ->
            paths.filter { it.fileName.toString() == "definition.yaml" }.sorted().forEach { path ->
                @Suppress("UNCHECKED_CAST")
                val data = yaml.load<Map<String, Any?>>(Files.readString(path)) ?: emptyMap()
                fun text(key: String) = (data[key] ?: "").toString().replace("\\", "\\\\").replace("\"", "\\\"")
                val relative = root.relativize(path).toString().replace('\\', '/')
                entries += """    {"name":"${text("name")}","type":"${text("type")}","group":"${text("group")}","package":"${text("package")}","version":"${text("version")}","description":"${text("description")}","path":"scansteps/$relative"}"""
            }
        }
        val catalog = """{
  "steps": [
${entries.joinToString(",\n")}
  ]
}
"""
        rootProject.file("radar-hub/extensions/steps/catalog.json").writeText(catalog)
        println("Wrote ${entries.size} steps to radar-hub/extensions/steps/catalog.json")
    }
}
