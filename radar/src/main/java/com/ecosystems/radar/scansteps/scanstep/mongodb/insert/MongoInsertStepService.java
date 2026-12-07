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

package com.ecosystems.radar.scansteps.scanstep.mongodb.insert;

import com.ecosystems.radar.facility.mongodb.MongoStepSupport;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.scansteps.scanstep.mongodb.model.AbstractMongoStep;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import org.bson.Document;
import org.springframework.stereotype.Service;

@Service
public class MongoInsertStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoInsertStepService(StepDefinitionYamlRepository repository,
                                  StepDefinitionYamlValuesService values,
                                  MongoStepSupport support) {
        super(repository, values, "mongodb/insert/version_1_0_0");
        this.support = support;
    }

    @Override
    public void execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        Document document = support.json(support.require(context, "document"));
        try (var mongo = support.connect(connection)) {
            mongo.database().getCollection(collection).insertOne(document);
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb insert into " + collection + " failed: " + error.getMessage());
        }
    }
}
