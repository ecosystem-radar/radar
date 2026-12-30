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
import java.security.MessageDigest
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

data class StepSpec(
    val group: String,
    val name: String,
    val version: String,
    val directory: File,
    val libraries: List<String>,
    val sourceGroup: String,
    val pathName: String,
    val sourceSetName: String,
)

val stepRoot = file("src/scansteps")
val stepSpecs = stepRoot.listFiles()
    ?.filter { it.isDirectory }
    ?.flatMap { group ->
        group.listFiles()?.filter { it.isDirectory }?.flatMap { step ->
            step.listFiles()?.filter { it.isDirectory && it.name.startsWith("version_") }?.map { versionDir ->
                @Suppress("UNCHECKED_CAST")
                val data = yamlLoader.load<Map<String, Any?>>(versionDir.resolve("resources/definition.yaml").readText()) ?: emptyMap()
                @Suppress("UNCHECKED_CAST")
                val libraries = (data["libraries"] as? List<*>)?.map { it.toString() } ?: emptyList()
                val version = (data["version"] ?: versionDir.name.removePrefix("version_").replace('_', '.')).toString()
                StepSpec((data["group"] ?: group.name).toString(), (data["name"] ?: step.name).toString(), version,
                        versionDir, libraries, group.name, step.name,
                        "step_${safeName(group.name)}_${safeName(step.name)}_${safeName(version)}")
            } ?: emptyList()
        } ?: emptyList()
    }
    ?.sortedWith(compareBy({ it.group }, { it.name }, { it.version }))
    ?: emptyList()

val stepSourceSets = stepSpecs.associateWith { spec ->
    val sourceSet = sourceSets.create(spec.sourceSetName) {
        java.srcDir(spec.directory.resolve("java"))
        resources.srcDir(spec.directory.resolve("resources"))
        resources.exclude("definition.yaml", "README.md")
    }
    sourceSet.compileClasspath += configurations.compileClasspath.get()
    spec.libraries.forEach { coordinate ->
        val (libraryName, libraryVersion) = coordinate.split(":", limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val library = librarySpecs.find { it.name == libraryName && it.version == libraryVersion }
            ?: throw GradleException("unknown library $coordinate for ${spec.group}/${spec.name}")
        val librarySourceSet = librarySourceSets.getValue(library)
        sourceSet.compileClasspath += librarySourceSet.output
        sourceSet.compileClasspath += librarySourceSet.compileClasspath
        sourceSet.runtimeClasspath += librarySourceSet.output
        sourceSet.runtimeClasspath += librarySourceSet.runtimeClasspath
    }
    dependencies.add(sourceSet.compileOnlyConfigurationName, "org.projectlombok:lombok:1.18.38")
    dependencies.add(sourceSet.annotationProcessorConfigurationName, "org.projectlombok:lombok:1.18.38")
    sourceSet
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
                    if ((normalized.startsWith("META-INF/") && !normalized.startsWith("META-INF/services/")) || normalized == "module-info.class"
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
                sourceSet.output.resourcesDir?.let { resources ->
                    if (resources.isDirectory) {
                        Files.walk(resources.toPath()).use { paths ->
                            paths.filter { Files.isRegularFile(it) }.forEach { file ->
                                addBytes("library/${spec.name}/" + resources.toPath().relativize(file), Files.readAllBytes(file))
                            }
                        }
                    }
                }
                val configuration = configurations["${spec.sourceSetName}Deps"]
                configuration.resolve().forEach { dependency ->
                    JarFile(dependency).use { library ->
                        library.entries().asSequence()
                            .filter { !it.isDirectory && (!it.name.startsWith("META-INF/") || it.name.startsWith("META-INF/services/"))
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
    dependsOn(packageLibraries)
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
            val tags = (data["tags"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val licenses = (data["licenses"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val jar = rootProject.file("radar-hub/extensions/libraries/${spec.name}/${spec.name}-v_${spec.version.replace('.', '_')}.jar")
            val hash = MessageDigest.getInstance("SHA-256")
                    .digest(jar.readBytes()).joinToString("") { "%02x".format(it) }
            entries += "    {\"name\":\"${spec.name}\",\"version\":\"${spec.version}\",\"file\":\"${spec.name}/${spec.name}-v_${spec.version.replace('.', '_')}.jar\",\"description\":\"$description\",\"tags\":[$tags],\"licenses\":[$licenses],\"dependencies\":[$deps],\"hash\":\"$hash\"}"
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
        val root = rootProject.file("radar-core-steps/src/scansteps").toPath()
        val yaml = org.yaml.snakeyaml.Yaml()
        val entries = mutableListOf<String>()
        stepSpecs.forEach { spec ->
            val definition = spec.directory.resolve("resources/definition.yaml")
            @Suppress("UNCHECKED_CAST")
            val data = yaml.load<Map<String, Any?>>(Files.readString(definition.toPath())) ?: emptyMap()
            fun text(key: String) = (data[key] ?: "").toString().replace("\\", "\\\\").replace("\"", "\\\"")
            val libraries = (data["libraries"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val deps = (data["dependencies"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val templates = (data["stepDefinition"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val tags = (data["tags"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            @Suppress("UNCHECKED_CAST")
            val parameters = (data["parameters"] as? List<*>)?.mapNotNull { item ->
                val param = item as? Map<*, *> ?: return@mapNotNull null
                val paramName = (param["name"] ?: "").toString().replace("\"", "\\\"")
                val paramType = (param["type"] ?: "String").toString().replace("\"", "\\\"")
                val description = (param["description"] ?: "").toString().replace("\"", "\\\"")
                val required = param["required"] == true
                """{"name":"$paramName","type":"$paramType","description":"$description","required":$required}"""
            }?.joinToString(",") ?: ""
            val jar = rootProject.file("radar-hub/extensions/steps/${spec.group}/${spec.name}-v_${spec.version.replace('.', '_')}.jar")
            val hash = MessageDigest.getInstance("SHA-256")
                    .digest(jar.readBytes()).joinToString("") { "%02x".format(it) }
            entries += """    {"name":"${text("name")}","type":"${text("type")}","group":"${text("group")}","package":"${text("package")}","version":"${text("version")}","description":"${text("description")}","tags":[$tags],"stepDefinition":[$templates],"parameters":[$parameters],"path":"scansteps/${spec.sourceGroup}/${spec.pathName}/${spec.directory.name}","source":"scansteps/${spec.sourceGroup}/${spec.pathName}/${spec.directory.name}","file":"steps/${spec.group}/${spec.name}-v_${spec.version.replace('.', '_')}.jar","dependencies":[$deps],"libraries":[$libraries],"hash":"$hash"}"""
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

// Package every step as a radar-hub extension jar. Step jars contain only the
// step classes and resources; libraries and drivers are loaded separately.
tasks.register("packageStepExtensions") {
    group = "distribution"
    description = "Package scan steps as radar-hub extension jars."
    dependsOn(librarySourceSets.values.map { it.classesTaskName })
    dependsOn(stepSourceSets.values.map { it.classesTaskName })

    doLast {
        val output = rootProject.file("radar-hub/extensions/steps")
        stepSpecs.forEach { spec ->
            val sourceSet = stepSourceSets.getValue(spec)
            val jarFile = output.resolve(spec.group).resolve("${spec.name}-v_${spec.version.replace('.', '_')}.jar")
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
                sourceSet.output.classesDirs.files.forEach { root ->
                    if (!root.isDirectory) return@forEach
                    Files.walk(root.toPath()).use { paths ->
                        paths.filter { Files.isRegularFile(it) }.forEach { file ->
                            addBytes(root.toPath().relativize(file).toString(), Files.readAllBytes(file))
                        }
                    }
                }
                val resourceRoot = spec.directory.resolve("resources").toPath()
                Files.walk(resourceRoot).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { file ->
                        addBytes("scansteps/${spec.sourceGroup}/${spec.pathName}/${spec.directory.name}/"
                                + resourceRoot.relativize(file), Files.readAllBytes(file))
                    }
                }
                @Suppress("UNCHECKED_CAST")
                val data = yamlLoader.load<Map<String, Any?>>(Files.readString(resourceRoot.resolve("definition.yaml"))) ?: emptyMap()
                val tags = (data["tags"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                val metadata = """{"name":"${spec.name}","type":"${data["type"]}","group":"${spec.group}","package":"${data["package"]}","version":"${spec.version}","tags":[$tags],"libraries":[${spec.libraries.joinToString(",") { "\"" + it + "\"" }}]}"""
                addBytes("META-INF/step.json", metadata.toByteArray(Charsets.UTF_8), true)
            }
        }
        println("Packaged ${stepSpecs.size} scan steps into radar-hub/extensions/steps")
    }
}


tasks.named("buildStepCatalog") {
    dependsOn(tasks.named("packageStepExtensions"))
}
