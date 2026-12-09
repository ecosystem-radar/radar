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

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.yaml:snakeyaml:2.4") }
}

plugins {
    `java-library`
}

group = "com.ecosystems"
version = "0.0.1-SNAPSHOT"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories { mavenCentral() }

dependencies {
    // The wrapper owns the step contracts, facility support and runner.
    compileOnly(project(":radar"))
    implementation(platform("org.springframework.boot:spring-boot-dependencies:3.5.0"))
    implementation("org.springframework:spring-context")
    implementation("com.fasterxml.jackson.core:jackson-databind")
    implementation("org.yaml:snakeyaml")
    implementation("org.postgresql:postgresql")
    implementation("org.apache.kafka:kafka-clients")
    implementation("redis.clients:jedis")
    implementation("org.mongodb:mongodb-driver-sync:5.3.1")
    compileOnly("org.projectlombok:lombok:1.18.38")
    annotationProcessor("org.projectlombok:lombok:1.18.38")
}

data class LibrarySpec(
    val name: String,
    val version: String,
    val dependencies: List<String>,
)

val librarySpecs = listOf(
    LibrarySpec("kafka", "3.9.1", listOf("org.apache.kafka:kafka-clients:3.9.1", "com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("redis", "5.2.0", listOf("redis.clients:jedis:5.2.0", "com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("mongodb", "5.4.0", listOf("org.mongodb:mongodb-driver-sync:5.4.0", "com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("graphql", "1.0.0", listOf("com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("http", "1.0.0", listOf("com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("json", "1.0.0", listOf("com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("chromium", "1.0.0", listOf("com.fasterxml.jackson.core:jackson-databind:2.19.0")),
    LibrarySpec("xml", "1.0.0", emptyList()),
)

val librarySourceSets = librarySpecs.associate { spec ->
    val configuration = configurations.create("${spec.name}LibraryDeps") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }
    spec.dependencies.forEach { dependencies.add(configuration.name, it) }
    dependencies.add(configuration.name, "org.springframework:spring-context:6.2.7")
    val sourceSet = sourceSets.create("${spec.name}Library") {
        java.srcDir("src/${spec.name}-library/java")
    }
    dependencies.add(sourceSet.compileOnlyConfigurationName, "org.projectlombok:lombok:1.18.38")
    dependencies.add(sourceSet.annotationProcessorConfigurationName, "org.projectlombok:lombok:1.18.38")
    sourceSet.compileClasspath += configurations.compileClasspath.get()
    sourceSet.compileClasspath += configuration
    sourceSet.runtimeClasspath += configuration
    spec.name to sourceSet
}

librarySourceSets.values.forEach { library ->
    sourceSets.main {
        compileClasspath += library.output
        runtimeClasspath += library.output
    }
}

tasks.named<Jar>("jar") {
    from(librarySourceSets.values.map { it.output })
}

tasks.withType<org.gradle.api.tasks.compile.JavaCompile> {
    options.compilerArgs.add("-parameters")
}

// Package every facility library with its declared Maven dependencies.
val packageLibraries by tasks.registering {
    group = "distribution"
    description = "Package facility libraries as radar-hub library jars."
    dependsOn(librarySourceSets.values.map { it.classesTaskName })

    doLast {
        val output = rootProject.file("radar-hub/extensions/libraries")
        librarySpecs.forEach { spec ->
            val sourceSet = librarySourceSets.getValue(spec.name)
            val target = output.resolve(spec.name).resolve("${spec.name}-v_${spec.version.replace('.', '_')}.jar")
            target.parentFile.mkdirs()
            JarOutputStream(Files.newOutputStream(target.toPath())).use { stream ->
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
                sourceSet.output.classesDirs.files.forEach { root ->
                    if (!root.isDirectory) return@forEach
                    Files.walk(root.toPath()).use { paths ->
                        paths.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes(root.toPath().relativize(file).toString(), Files.readAllBytes(file))
                        }
                    }
                }
                val configuration = configurations["${spec.name}LibraryDeps"]
                configuration.resolve().forEach { dependency ->
                    JarFile(dependency).use { library ->
                        library.entries().asSequence()
                            .filter { !it.isDirectory && !it.name.startsWith("META-INF/")
                                    && !it.name.startsWith("org/springframework/") }
                            .forEach { entry -> addBytes(entry.name, library.getInputStream(entry).readAllBytes()) }
                    }
                }
            }
        }
        println("Packaged ${librarySpecs.size} facility libraries into radar-hub/extensions/libraries")
    }
}

tasks.register("buildLibraryCatalog") {
    group = "distribution"
    description = "Write the radar-hub library catalog."
    doLast {
        val root = rootProject.file("radar-core-steps/src/main/resources/libraries").toPath()
        val yaml = org.yaml.snakeyaml.Yaml()
        val entries = mutableListOf<String>()
        librarySpecs.forEach { spec ->
            val relative = "${spec.name}/version_${spec.version.replace('.', '_')}"
            @Suppress("UNCHECKED_CAST")
            val data = yaml.load<Map<String, Any?>>(Files.readString(root.resolve(relative).resolve("definition.yaml"))) ?: emptyMap()
            val deps = (data["dependencies"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val description = (data["description"] ?: "").toString().replace("\"", "\\\"")
            entries += "    {\"name\":\"${spec.name}\",\"version\":\"${spec.version}\",\"file\":\"${spec.name}/${spec.name}-v_${spec.version.replace('.', '_')}.jar\",\"description\":\"$description\",\"dependencies\":[$deps]}"
        }
        rootProject.file("radar-hub/extensions/libraries/catalog.json").writeText("{\n  \"libraries\": [\n" + entries.joinToString(",\n") + "\n  ]\n}\n")
        println("Wrote ${entries.size} libraries to radar-hub/extensions/libraries/catalog.json")
    }
}

// Build the step catalog consumed by radar-hub.
tasks.register("buildStepCatalog") {
    group = "distribution"
    description = "Write the radar-hub step catalog from scanstep definitions."
    doLast {
        val root = rootProject.file("radar-core-steps/src/main/resources/scansteps").toPath()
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
                val templates = (data["stepDefinition"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                @Suppress("UNCHECKED_CAST")
                val parameters = (data["parameters"] as? List<*>)?.mapNotNull { item ->
                    val param = item as? Map<*, *> ?: return@mapNotNull null
                    val paramName = (param["name"] ?: "").toString().replace("\"", "\\\"")
                    val description = (param["description"] ?: "").toString().replace("\"", "\\\"")
                    val required = param["required"] == true
                    """{"name":"$paramName","description":"$description","required":$required}"""
                }?.joinToString(",") ?: ""
                entries += """    {"name":"$name","type":"${text("type")}","group":"$group","package":"${text("package")}","version":"${text("version")}","description":"${text("description")}","stepDefinition":[$templates],"parameters":[$parameters],"path":"scansteps/$relative","source":"scansteps/$relative","file":"steps/$group/$name-v_$version.jar","dependencies":[$deps]}"""
            }
        }
        rootProject.file("radar-hub/extensions/steps/catalog.json").writeText("""{
  "steps": [
${entries.joinToString(",\n")}
  ]
}
""")
        println("Wrote ${entries.size} steps to radar-hub/extensions/steps/catalog.json")
    }
}

// Package every step as a radar-hub extension jar, including the Maven
// dependencies declared in its definition.yaml.
tasks.register("packageStepExtensions") {
    group = "distribution"
    description = "Package scan steps as radar-hub extension jars with declared dependencies."
    dependsOn(tasks.named("classes"))

    doLast {
        val root = rootProject.file("radar-core-steps/src/main/resources/scansteps").toPath()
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
                    val classRoot = if (Files.isDirectory(versionedClassRoot)) versionedClassRoot else stepClassRoot.resolve(stepDir.parent)
                    if (!Files.isDirectory(classRoot)) throw GradleException("step classes not found: $classRoot")
                    Files.walk(classRoot).use { stepClasses ->
                        stepClasses.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes(classes.relativize(file).toString(), Files.readAllBytes(file))
                        }
                    }

                    val facilityName = when (group) {
                        "graphql" -> "graphql"
                        "http" -> "http"
                        "chromium" -> "chromium"
                        "json" -> "json"
                        "kafka" -> "kafka"
                        "mongodb" -> "mongodb"
                        "redis" -> "redis"
                        "xml" -> "xml"
                        else -> null
                    }
                    if (facilityName != null && librarySourceSets.containsKey(facilityName)) {
                        val libraryRoot = librarySourceSets.getValue(facilityName).output.classesDirs.files
                            .map { it.toPath() }.firstOrNull { Files.isDirectory(it) }
                        val facilityRoot = libraryRoot?.resolve("com/ecosystems/radar/library")?.resolve(facilityName)
                        if (facilityRoot != null && Files.isDirectory(facilityRoot)) {
                            val root = facilityRoot
                            Files.walk(root).use { libraryClasses ->
                                libraryClasses.filter { Files.isRegularFile(it) }.forEach { file ->
                                    addBytes("com/ecosystems/radar/library/$facilityName/" + root.relativize(file), Files.readAllBytes(file))
                                }
                            }
                        }
                    }

                    val resourceRoot = resources.resolve("scansteps").resolve(stepDir)
                    if (!Files.isDirectory(resourceRoot)) throw GradleException("step resources not found: $resourceRoot")
                    Files.walk(resourceRoot).use { stepResources ->
                        stepResources.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes("scansteps/" + stepDir + "/" + resourceRoot.relativize(file), Files.readAllBytes(file))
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
