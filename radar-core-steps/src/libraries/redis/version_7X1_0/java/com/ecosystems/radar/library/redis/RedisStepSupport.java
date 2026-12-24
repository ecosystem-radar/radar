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

package com.ecosystems.radar.library.redis;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import redis.clients.jedis.Jedis;

/** Shared helpers for the redis steps: parameter checks, resource files and connections. */
@Service
@RequiredArgsConstructor
public class RedisStepSupport {

    private static final int DEFAULT_PORT = 6379;

    private final TestStepResourcesRepository resources;

    public String require(ScanContext context, String name) {
        String value = context.parameters().get(name);
        if (value == null || value.isBlank()) {
            throw new TestFailureException("missing step parameter: " + name);
        }
        return value;
    }

    public int integer(ScanContext context, String name) {
        try {
            return Integer.parseInt(require(context, name).trim());
        } catch (NumberFormatException error) {
            throw new TestFailureException("step parameter " + name + " must be an integer", error);
        }
    }

    public String file(String path) {
        return resources.readFile(path);
    }

    public Jedis connect(String connection) {
        Map<String, Object> config = resources.variables(connection);
        Object host = config.get("host");
        if (host == null || String.valueOf(host).isBlank()) {
            throw new TestFailureException("redis connection " + connection + " has no host");
        }
        int port = DEFAULT_PORT;
        Object portValue = config.get("port");
        if (portValue != null) {
            try {
                port = Integer.parseInt(String.valueOf(portValue));
            } catch (NumberFormatException error) {
                throw new TestFailureException("redis connection " + connection + " has invalid port: " + portValue, error);
            }
        }
        TestFailureException last = null;
        for (int attempt = 1; attempt <= 5; attempt++) {
            Jedis jedis = new Jedis(String.valueOf(host), port);
            try {
                Object password = config.get("password");
                if (password != null && !String.valueOf(password).isBlank()) {
                    jedis.auth(String.valueOf(password));
                }
                jedis.ping();
                return jedis;
            } catch (RuntimeException error) {
                try {
                    jedis.close();
                } catch (RuntimeException ignored) {
                    // best effort
                }
                last = new TestFailureException(
                        "redis connection " + connection + " failed: " + error.getMessage(), error);
                if (attempt == 5) {
                    throw last;
                }
                try {
                    Thread.sleep(300);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new TestFailureException("interrupted while connecting to redis", interrupted);
                }
            }
        }
        throw last;
    }
}
