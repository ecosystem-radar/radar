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
import java.nio.file.StandardCopyOption
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream

buildscript {
    repositories { mavenCentral() }
    dependencies { classpath("org.yaml:snakeyaml:2.4") }
}

plugins {
    java
    id("io.spring.dependency-management") version "1.1.7"
}

group = "com.ecosystems"
version = "0.0.1-SNAPSHOT"

java {
    toolchain { languageVersion = JavaLanguageVersion.of(21) }
}

repositories { mavenCentral() }

dependencies {
    implementation(project(":ecosystem"))
    implementation("org.springframework:spring-context:6.2.7")
    implementation("com.fasterxml.jackson.core:jackson-databind:2.19.0")
    implementation("org.yaml:snakeyaml:2.4")
    compileOnly("org.projectlombok:lombok:1.18.38")
    annotationProcessor("org.projectlombok:lombok:1.18.38")
}

data class UnitExtension(
    val name: String,
    val type: String,
    val version: String,
    val javaPackage: String,
    val resourceDirectory: String,
    val serviceClass: String,
)

val unitExtensions = listOf(
    UnitExtension("chromium-browser", "chromium-browser", "1.0.0X1.0",
        "com.ecosystems.units.unit.chromiumbrowser.version_1_0_0X1_0", "chromium-browser",
        "com.ecosystems.units.unit.chromiumbrowser.version_1_0_0X1_0.service.ChromiumBrowserUnitService"),
    UnitExtension("docker-service", "docker-service", "1.0.0X1.0",
        "com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0", "docker-service",
        "com.ecosystems.units.unit.dockerservice.version_1_0_0X1_0.service.DockerServiceUnitService"),
    UnitExtension("grpc-server", "grpc-server", "1.0.0X1.0",
        "com.ecosystems.units.unit.grpcserver.version_1_0_0X1_0", "grpc-server",
        "com.ecosystems.units.unit.grpcserver.version_1_0_0X1_0.service.GrpcServerUnitService"),
    UnitExtension("ftp-server", "ftp-server", "1.0.54X1.0",
        "com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0", "ftp-server",
        "com.ecosystems.units.unit.ftpserver.version_1_0_54X1_0.service.FtpServerUnitService"),
    UnitExtension("s3-server", "s3-server", "4.59X1.0",
        "com.ecosystems.units.unit.s3server.version_4_59X1_0", "s3-server",
        "com.ecosystems.units.unit.s3server.version_4_59X1_0.service.S3ServerUnitService"),
    UnitExtension("http-rest-server", "http-rest-server", "1.0.0X1.0",
        "com.ecosystems.units.unit.httprestserver.version_1_0_0X1_0", "http-rest-server",
        "com.ecosystems.units.unit.httprestserver.version_1_0_0X1_0.service.HttpRestServerUnitService"),
    UnitExtension("kafka", "kafka", "3.9.0X1.0",
        "com.ecosystems.units.unit.kafka.version_3_9_0X1_0", "kafka",
        "com.ecosystems.units.unit.kafka.version_3_9_0X1_0.service.KafkaUnitService"),
    UnitExtension("mailpit", "mailpit", "1.35.1X1.0",
        "com.ecosystems.units.unit.mailpit.version_1_35_1X1_0", "mailpit",
        "com.ecosystems.units.unit.mailpit.version_1_35_1X1_0.service.MailpitUnitService"),
    UnitExtension("mongodb", "mongodb", "7X1.0",
        "com.ecosystems.units.unit.mongodb.version_7X1_0", "mongodb",
        "com.ecosystems.units.unit.mongodb.version_7X1_0.service.MongoUnitService"),
    UnitExtension("mysql", "mysql-database", "8.4X1.0",
        "com.ecosystems.units.unit.mysql.version_8_4X1_0", "mysql",
        "com.ecosystems.units.unit.mysql.version_8_4X1_0.service.MysqlUnitService"),
    UnitExtension("postgresql-database", "postgresql-database", "17X1.0",
        "com.ecosystems.units.unit.postgresqldatabase.version_17X1_0", "postgresql-database",
        "com.ecosystems.units.unit.postgresqldatabase.version_17X1_0.service.PostgresUnitService"),
    UnitExtension("redis", "redis", "7X1.0",
        "com.ecosystems.units.unit.redis.version_7X1_0", "redis",
        "com.ecosystems.units.unit.redis.version_7X1_0.service.RedisUnitService"),
    UnitExtension("vault", "vault", "1.21.4X1.0",
        "com.ecosystems.units.unit.vault.version_1_21_4X1_0", "vault",
        "com.ecosystems.units.unit.vault.version_1_21_4X1_0.service.VaultUnitService"),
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

                val classRoot = classes.resolve(unit.javaPackage.replace('.', '/'))
                if (!Files.isDirectory(classRoot)) throw GradleException("unit classes not found: $classRoot")
                Files.walk(classRoot).use { paths ->
                    paths.filter { Files.isRegularFile(it) }.forEach { path ->
                        add(path, classes.relativize(path).toString())
                    }
                }

                val resourceRoot = resources.resolve("ecosystems/units/${unit.resourceDirectory}/version_${unit.version.replace('.', '_')}")
                if (!Files.isDirectory(resourceRoot)) throw GradleException("unit resources not found: $resourceRoot")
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
            val resourceDir = "version_${unit.version.replace('.', '_')}"
            val description = resources.resolve("ecosystems/units/${unit.resourceDirectory}/$resourceDir/description.yaml")
            @Suppress("UNCHECKED_CAST")
            val unitData = org.yaml.snakeyaml.Yaml().load<Map<String, Any?>>(Files.readString(description)) ?: emptyMap()
            val tags = (unitData["tags"] as? List<*>)?.joinToString(",") { "\"" + it.toString().replace("\"", "\\\"") + "\"" } ?: ""
            val hash = MessageDigest.getInstance("SHA-256")
                    .digest(Files.readAllBytes(jar.toPath()))
                    .joinToString("") { "%02x".format(it) }
            catalogEntries += """    {"groundType":"docker","name":"${unit.name}","type":"${unit.type}","version":"${unit.version}","file":"docker/${jar.name}","service":"${unit.serviceClass}","source":"ecosystems/units/${unit.resourceDirectory}/${resourceDir}/description.yaml","tags":[$tags],"hash":"$hash"}"""
        }

        rootProject.file("radar-hub/extensions/units/catalog.json").writeText("""{
  "units": [
${catalogEntries.joinToString(",\n")}
  ]
}
""")
        println("Packaged ${unitExtensions.size} ecosystem unit extensions into radar-hub/extensions/units/docker")
    }
}
