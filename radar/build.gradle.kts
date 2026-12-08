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
import java.util.jar.JarEntry
import java.util.jar.JarFile
import java.util.jar.JarOutputStream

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
                val group = text("group")
                val name = text("name")
                val version = text("version").replace('.', '_')
                val deps = (data["dependencies"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                entries += """    {"name":"$name","type":"${text("type")}","group":"$group","package":"${text("package")}","version":"${text("version")}","description":"${text("description")}","path":"scansteps/$relative","file":"steps/$group/$name-v_$version.jar","dependencies":[$deps]}"""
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


// Package every step as a radar-hub extension jar, including the Maven dependencies
// declared in its definition.yaml.
tasks.register("packageStepExtensions") {
    group = "distribution"
    description = "Package scan steps as radar-hub extension jars with declared dependencies."
    dependsOn(tasks.named("classes"))

    doLast {
        val root = rootProject.file("radar/src/main/resources/scansteps").toPath()
        val classes = layout.buildDirectory.dir("classes/java/main").get().asFile.toPath()
        val resources = layout.buildDirectory.dir("resources/main").get().asFile.toPath()
        val output = rootProject.file("radar-hub/extensions/steps")
        val yaml = org.yaml.snakeyaml.Yaml()
        val dependencyCache = mutableMapOf<String, List<java.io.File>>()

        fun safe(value: String) = value.replace(Regex("[^A-Za-z0-9._-]+"), "-")

        Files.walk(root).use { paths ->
            paths.filter { it.fileName.toString() == "definition.yaml" }.sorted().forEach { path ->
                @Suppress("UNCHECKED_CAST")
                val data = yaml.load<Map<String, Any?>>(Files.readString(path)) ?: emptyMap()
                val relative = root.relativize(path)
                val stepDir = relative.parent
                val name = data["name"].toString()
                val group = data["group"].toString()
                val version = data["version"].toString()
                val jarFile = output.resolve(safe(group)).resolve("${safe(name)}-v_${version.replace('.', '_')}.jar")
                jarFile.parentFile.mkdirs()

                JarOutputStream(Files.newOutputStream(jarFile.toPath())).use { stream ->
                    val added = mutableSetOf<String>()
                    fun addBytes(entryName: String, bytes: ByteArray, allowMeta: Boolean = false) {
                        val normalized = entryName.replace('\\', '/')
                        if ((!allowMeta && normalized.startsWith("META-INF/")) || normalized == "module-info.class"
                                || normalized.endsWith("/module-info.class") || !added.add(normalized)) return
                        val entry = JarEntry(normalized)
                        entry.time = 0
                        stream.putNextEntry(entry)
                        stream.write(bytes)
                        stream.closeEntry()
                    }

                    @Suppress("UNCHECKED_CAST")
                    val declared = data["dependencies"] as? List<*> ?: emptyList<Any>()
                    declared.forEach { coordinate ->
                        val files = dependencyCache.getOrPut(coordinate.toString()) {
                            val detached = project.configurations.detachedConfiguration(
                                project.dependencies.create(coordinate.toString()))
                            detached.resolve().toList()
                        }
                        files.forEach { dependency ->
                            JarFile(dependency).use { library ->
                                library.entries().asSequence()
                                    .filter { !it.isDirectory }
                                    .forEach { entry -> addBytes(entry.name, library.getInputStream(entry).readAllBytes(), true) }
                            }
                        }
                    }

                    val stepClassRoot = classes.resolve("com/ecosystems/radar/scansteps/scanstep")
                    val versionedClassRoot = stepClassRoot.resolve(stepDir)
                    val classRoot = if (Files.isDirectory(versionedClassRoot)) {
                        versionedClassRoot
                    } else {
                        stepClassRoot.resolve(stepDir.parent)
                    }
                    if (!Files.isDirectory(classRoot)) {
                        throw GradleException("step classes not found: $classRoot")
                    }
                    Files.walk(classRoot).use { stepClasses ->
                        stepClasses.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes(classes.relativize(file).toString(), Files.readAllBytes(file))
                        }
                    }

                    val resourceRoot = resources.resolve("scansteps").resolve(stepDir)
                    if (!Files.isDirectory(resourceRoot)) {
                        throw GradleException("step resources not found: $resourceRoot")
                    }
                    Files.walk(resourceRoot).use { stepResources ->
                        stepResources.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes(resourceRoot.relativize(file).toString(), Files.readAllBytes(file))
                        }
                    }

                    val metadata = """{"name":"$name","type":"${data["type"]}","group":"$group","package":"${data["package"]}","version":"$version","dependencies":[${declared.joinToString(",") { "\"" + it.toString() + "\"" }}]}"""
                    addBytes("META-INF/step.json", metadata.toByteArray(Charsets.UTF_8), true)
                }
            }
        }
        println("Packaged scan step extensions into radar-hub/extensions/steps")
    }
}
