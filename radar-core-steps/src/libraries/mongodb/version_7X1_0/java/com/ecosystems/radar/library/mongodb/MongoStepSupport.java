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

package com.ecosystems.radar.library.mongodb;

import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.TestStepResourcesRepository;
import com.mongodb.client.MongoClient;
import com.mongodb.client.MongoClients;
import com.mongodb.client.MongoDatabase;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class MongoStepSupport {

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

    public Document json(String value) {
        try {
            return Document.parse(resources.readFile(value));
        } catch (TestFailureException notAFile) {
            try {
                return Document.parse(value);
            } catch (RuntimeException error) {
                throw new TestFailureException("invalid MongoDB JSON: " + error.getMessage(), error);
            }
        }
    }

    public MongoConnection connect(String connection) {
        Map<String, Object> config = resources.variables(connection);
        Object host = config.get("host");
        if (host == null || String.valueOf(host).isBlank()) {
            throw new TestFailureException("mongodb connection " + connection + " has no host");
        }
        int port = 27017;
        Object portValue = config.get("port");
        if (portValue != null) {
            try {
                port = Integer.parseInt(String.valueOf(portValue));
            } catch (NumberFormatException error) {
                throw new TestFailureException("mongodb connection " + connection
                        + " has invalid port: " + portValue, error);
            }
        }
        String database = config.get("database") == null || String.valueOf(config.get("database")).isBlank()
                ? "radar" : String.valueOf(config.get("database"));
        String uri = "mongodb://" + host + ":" + port;
        TestFailureException last = null;
        for (int attempt = 1; attempt <= 5; attempt++) {
            MongoClient client = null;
            try {
                client = MongoClients.create(uri);
                MongoDatabase db = client.getDatabase(database);
                db.runCommand(new Document("ping", 1));
                return new MongoConnection(client, db);
            } catch (RuntimeException error) {
                if (client != null) {
                    try { client.close(); } catch (RuntimeException ignored) { }
                }
                last = new TestFailureException("mongodb connection " + connection + " failed: "
                        + error.getMessage(), error);
                if (attempt == 5) throw last;
                try {
                    Thread.sleep(300);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new TestFailureException("interrupted while connecting to mongodb", interrupted);
                }
            }
        }
        throw last;
    }

    public record MongoConnection(MongoClient client, MongoDatabase database) implements AutoCloseable {
        @Override
        public void close() {
            client.close();
        }
    }
}
