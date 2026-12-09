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
    val directory: File,
    val dependencies: List<String>,
    val sourceSetName: String,
)

fun safeName(value: String) = value.replace(Regex("[^A-Za-z0-9]+"), "_")

val yamlLoader = org.yaml.snakeyaml.Yaml()
val libraryRoot = file("src/libraries")
val librarySpecs = libraryRoot.listFiles()
    ?.filter { it.isDirectory }
    ?.flatMap { library ->
        library.listFiles()
            ?.filter { it.isDirectory && it.name.startsWith("version_") }
            ?.map { versionDir ->
                val definition = versionDir.resolve("resources/definition.yaml")
                @Suppress("UNCHECKED_CAST")
                val data = yamlLoader.load<Map<String, Any?>>(definition.readText()) ?: emptyMap()
                val name = (data["name"] ?: library.name).toString()
                val version = (data["version"] ?: versionDir.name.removePrefix("version_").replace('_', '.')).toString()
                @Suppress("UNCHECKED_CAST")
                val dependencies = (data["dependencies"] as? List<*>)?.map { it.toString() } ?: emptyList()
                LibrarySpec(name, version, versionDir, dependencies,
                        "library_${safeName(name)}_${safeName(version)}")
            }
            ?: emptyList()
    }
    ?.sortedWith(compareBy({ it.name }, { it.version }))
    ?: emptyList()

val librarySourceSets = librarySpecs.associateWith { spec ->
    val sourceSet = sourceSets.create(spec.sourceSetName) {
        java.srcDir(spec.directory.resolve("java"))
        resources.srcDir(spec.directory.resolve("resources"))
        resources.exclude("definition.yaml", "README.md")
    }
    val configuration = configurations.create("${spec.sourceSetName}Deps") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }
    spec.dependencies.forEach { dependencies.add(configuration.name, it) }
    dependencies.add(configuration.name, "org.springframework:spring-context:6.2.7")
    dependencies.add(sourceSet.compileOnlyConfigurationName, "org.projectlombok:lombok:1.18.38")
    dependencies.add(sourceSet.annotationProcessorConfigurationName, "org.projectlombok:lombok:1.18.38")
    sourceSet.compileClasspath += configurations.compileClasspath.get()
    sourceSet.compileClasspath += configuration
    sourceSet.runtimeClasspath += configuration
    sourceSet
}

// Compile steps against one default version per library; packaging picks the
// version declared by each step definition.
val defaultLibraries = librarySpecs
    .groupBy { it.name }
    .mapValues { (_, versions) -> versions.maxByOrNull { it.version }!! }
val defaultLibrarySourceSets = defaultLibraries.mapValues { (_, spec) -> librarySourceSets.getValue(spec) }

defaultLibrarySourceSets.values.forEach { library ->
    sourceSets.main {
        compileClasspath += library.output
        runtimeClasspath += library.output
    }
}

tasks.named<Jar>("jar") {
    from(defaultLibrarySourceSets.values.map { it.output })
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
            val sourceSet = librarySourceSets.getValue(spec)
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
                val configuration = configurations["${spec.sourceSetName}Deps"]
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
        val root = rootProject.file("radar-core-steps/src/libraries").toPath()
        val yaml = org.yaml.snakeyaml.Yaml()
        val entries = mutableListOf<String>()
        librarySpecs.forEach { spec ->
            val relative = "${spec.name}/version_${spec.version.replace('.', '_')}/resources"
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
                val libraries = (data["libraries"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                val templates = (data["stepDefinition"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                @Suppress("UNCHECKED_CAST")
                val parameters = (data["parameters"] as? List<*>)?.mapNotNull { item ->
                    val param = item as? Map<*, *> ?: return@mapNotNull null
                    val paramName = (param["name"] ?: "").toString().replace("\"", "\\\"")
                    val description = (param["description"] ?: "").toString().replace("\"", "\\\"")
                    val required = param["required"] == true
                    """{"name":"$paramName","description":"$description","required":$required}"""
                }?.joinToString(",") ?: ""
                entries += """    {"name":"$name","type":"${text("type")}","group":"$group","package":"${text("package")}","version":"${text("version")}","description":"${text("description")}","stepDefinition":[$templates],"parameters":[$parameters],"path":"scansteps/$relative","source":"scansteps/$relative","file":"steps/$group/$name-v_$version.jar","dependencies":[$deps],"libraries":[$libraries]}"""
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
    dependsOn(librarySourceSets.values.map { it.classesTaskName })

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

                    @Suppress("UNCHECKED_CAST")
                    val selectedLibraries = (data["libraries"] as? List<*>)?.map { it.toString() } ?: emptyList()
                    val selectedSpec = selectedLibraries.firstNotNullOfOrNull { coordinate ->
                        val (libraryName, libraryVersion) = coordinate.split(":", limit = 2).let {
                            it[0] to it.getOrElse(1) { "" }
                        }
                        librarySpecs.find { it.name == libraryName && it.version == libraryVersion }
                    } ?: defaultLibraries[group]
                    if (selectedSpec != null) {
                        val libraryRoot = librarySourceSets.getValue(selectedSpec).output.classesDirs.files
                            .map { it.toPath() }.firstOrNull { Files.isDirectory(it) }
                        val facilityRoot = libraryRoot?.resolve("com/ecosystems/radar/library")?.resolve(selectedSpec.name)
                        if (facilityRoot != null && Files.isDirectory(facilityRoot)) {
                            val root = facilityRoot
                            Files.walk(root).use { libraryClasses ->
                                libraryClasses.filter { Files.isRegularFile(it) }.forEach { file ->
                                    addBytes("com/ecosystems/radar/library/${selectedSpec.name}/" + root.relativize(file), Files.readAllBytes(file))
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

                    val metadata = """{"name":"$name","type":"${data["type"]}","group":"$group","package":"${data["package"]}","version":"$version","dependencies":[${declared.joinToString(",") { "\"" + it.toString() + "\"" }}],"libraries":[${selectedLibraries.joinToString(",") { "\"" + it + "\"" }}]}"""
                    addBytes("META-INF/step.json", metadata.toByteArray(Charsets.UTF_8), true)
                }
            }
        }
        println("Packaged scan step extensions into radar-hub/extensions/steps")
    }
}
