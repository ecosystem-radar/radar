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

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.yaml:snakeyaml:2.4") }
}

plugins { base }

val runtimeRoot = file(".")

tasks.register("buildRuntimeCatalog") {
    group = "distribution"
    description = "Write the radar-hub runtime catalog from runtime descriptions."
    doLast {
        val yaml = org.yaml.snakeyaml.Yaml()
        val entries = mutableListOf<String>()
        Files.walk(runtimeRoot.toPath()).use { paths ->
            paths.filter { it.fileName.toString() == "description.yaml" }.sorted().forEach { path ->
                @Suppress("UNCHECKED_CAST")
                val data = yaml.load<Map<String, Any?>>(Files.readString(path)) ?: emptyMap()
                fun text(key: String) = (data[key] ?: "").toString().replace("\"", "\\\"")
                val tags = (data["tags"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
                entries += """    {"name":"${text("name")}","version":"${text("version")}","image":"${text("image")}","port":${data["port"] ?: 8000},"healthPath":"${text("healthPath")}","executePath":"${text("executePath")}","description":"${text("description")}","tags":[$tags]}"""
            }
        }
        rootProject.file("radar-hub/extensions/runtimes").mkdirs()
        rootProject.file("radar-hub/extensions/runtimes/catalog.json").writeText("""{
  "runtimes": [
${entries.joinToString(",\n")}
  ]
}
""")
        println("Wrote ${entries.size} runtimes to radar-hub/extensions/runtimes/catalog.json")
    }
}

tasks.register("buildRuntimeImages") {
    group = "distribution"
    description = "Build all runtime images from their Dockerfiles."
    doLast {
        val yaml = org.yaml.snakeyaml.Yaml()
        Files.walk(runtimeRoot.toPath()).use { paths ->
            paths.filter { it.fileName.toString() == "description.yaml" }.sorted().forEach { path ->
                @Suppress("UNCHECKED_CAST")
                val data = yaml.load<Map<String, Any?>>(Files.readString(path)) ?: emptyMap()
                val image = data["image"]?.toString() ?: throw GradleException("runtime image is missing")
                val directory = path.parent
                val result = providers.exec {
                    commandLine("docker", "build", "-t", image, directory.toString())
                }.result.get()
                if (result.exitValue != 0) throw GradleException("cannot build runtime image $image")
            }
        }
    }
}
