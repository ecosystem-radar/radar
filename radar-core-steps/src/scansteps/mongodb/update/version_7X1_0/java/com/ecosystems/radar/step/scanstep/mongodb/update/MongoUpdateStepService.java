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

package com.ecosystems.radar.step.scanstep.mongodb.update;

import com.ecosystems.radar.feature.model.StepExecutionResultData;
import com.ecosystems.radar.library.mongodb.MongoAttachments;
import com.ecosystems.radar.library.mongodb.MongoStepSupport;
import com.ecosystems.radar.feature.exception.TestFailureException;
import com.ecosystems.radar.step.model.ScanContext;
import com.ecosystems.radar.step.repository.StepDefinitionYamlRepository;
import com.ecosystems.radar.step.scanstep.mongodb.model.AbstractMongoStep;
import com.ecosystems.radar.step.service.StepDefinitionYamlValuesService;
import org.springframework.stereotype.Service;

@Service
public class MongoUpdateStepService extends AbstractMongoStep {

    private final MongoStepSupport support;

    public MongoUpdateStepService(StepDefinitionYamlRepository repository,
                                  StepDefinitionYamlValuesService values,
                                  MongoStepSupport support) {
        super(repository, values, "mongodb/update/version_7X1_0");
        this.support = support;
    }

    @Override
    public StepExecutionResultData execute(ScanContext context) {
        String collection = support.require(context, "collection");
        String connection = support.require(context, "connection");
        var filter = support.json(support.require(context, "filter"));
        var update = support.json(support.require(context, "update"));
        try (var mongo = support.connect(connection)) {
            var result = mongo.database().getCollection(collection).updateMany(filter, update);
            if (result.getMatchedCount() == 0) {
                return StepExecutionResultData.failure("mongodb update in " + collection
                        + " matched no documents",
                        MongoAttachments.state("collection", collection, "filter", filter.toString(),
                                "update", update.toString(), "matchedCount", result.getMatchedCount()));
            }
        } catch (TestFailureException error) {
            throw error;
        } catch (RuntimeException error) {
            throw new TestFailureException("mongodb update failed: " + error.getMessage(), error);
        }
        return StepExecutionResultData.success();
    }
}
