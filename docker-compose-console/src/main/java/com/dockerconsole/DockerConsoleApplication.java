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

package com.dockerconsole;

import com.dockerconsole.config.DockerConsoleProperties;
import com.ecosystems.EcosystemProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

@SpringBootApplication(scanBasePackages = {
        "com.dockerconsole",
        "com.ecosystems.ecosystem.repository",
        "com.ecosystems.ecosystem.service",
        "com.ecosystems.units.unit",
        "com.ecosystems.units.repository"
})
@EnableConfigurationProperties({DockerConsoleProperties.class, EcosystemProperties.class})
public class DockerConsoleApplication {
    public static void main(String[] args) {
        SpringApplication.run(DockerConsoleApplication.class, args);
    }
}
