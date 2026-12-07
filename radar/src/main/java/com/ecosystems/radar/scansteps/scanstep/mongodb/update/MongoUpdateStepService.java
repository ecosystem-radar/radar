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

package com.ecosystems.radar.scansteps.scanstep.mongodb.update;

import com.ecosystems.radar.facility.mongodb.MongoStepSupport;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.scansteps.model.ScanContext;
import com.ecosystems.radar.scansteps.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.scansteps.scanstep.mongodb.model.AbstractMongoStep;
import com.ecosystems.radar.scansteps.service.StepDefinitionYamlValuesService;
import org.springframework.stereotype.Service;

@Service
public class MongoUpdateStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoUpdateStepService(StepDefinitionYamlRepository repository,
                                  StepDefinitionYamlValuesService values,
                                  MongoStepSupport support) {
        super(repository, values, "mongodb/update/version_1_0_0");
        this.support = support;
    }

    @Override
    public void execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        var filter = support.json(support.require(context, "filter"));
        var update = support.json(support.require(context, "update"));
        try (var mongo = support.connect(connection)) {
            var result = mongo.database().getCollection(collection).updateMany(filter, update);
            if (result.getMatchedCount() == 0) {
                throw new TestFailureException("mongodb update in " + collection
                        + " matched no documents");
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb update failed: " + error.getMessage());
        }
    }
}
